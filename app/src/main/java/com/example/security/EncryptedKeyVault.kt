package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class SecretKeySlot(val label: String, val hint: String) {
    ANTHROPIC_API_KEY("Anthropic Claude API Key", "sk-ant-..."),
    OPENAI_API_KEY("OpenAI GPT API Key", "sk-..."),
    CUSTOM_AI_ENDPOINT("Custom OpenAI-Compatible Endpoint", "https://..."),
    CUSTOM_AI_API_KEY("Custom AI API Key", "Bearer token"),
    HACKERONE_API_TOKEN("HackerOne Read-Only Token", "username:token"),
    INTIGRITI_API_TOKEN("Intigriti API Token", "Bearer token")
}

interface KeyVault {
    fun saveSecret(slot: SecretKeySlot, value: String)
    fun getSecret(slot: SecretKeySlot): String?
    fun deleteSecret(slot: SecretKeySlot)
    fun isConfigured(slot: SecretKeySlot): Boolean
    fun maskedPreview(slot: SecretKeySlot): String
}

class EncryptedKeyVault(context: Context) : KeyVault {
    private val appContext = context.applicationContext
    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val cache = ConcurrentHashMap<SecretKeySlot, String>()
    private val missingMarker = ConcurrentHashMap.newKeySet<SecretKeySlot>()

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            generator.generateKey()
        } catch (e: Exception) {
            Log.w(TAG, "AndroidKeyStore unavailable in current runtime: ${e.message}")
            null
        }
    }

    override fun saveSecret(slot: SecretKeySlot, value: String) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            deleteSecret(slot)
            return
        }
        val key = getOrCreateKey() ?: return
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        prefs.edit().putString(slot.name, encoded).apply()
        cache[slot] = trimmed
        missingMarker.remove(slot)
    }

    override fun getSecret(slot: SecretKeySlot): String? {
        cache[slot]?.let { return it }
        if (missingMarker.contains(slot)) return null
        val encoded = prefs.getString(slot.name, null)
        if (encoded == null) {
            missingMarker.add(slot)
            return null
        }
        val parts = encoded.split(":", limit = 2)
        if (parts.size != 2) return null
        return try {
            val key = getOrCreateKey() ?: return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val decrypted = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            cache[slot] = decrypted
            decrypted
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt secret for ${slot.name}", e)
            null
        }
    }

    override fun deleteSecret(slot: SecretKeySlot) {
        prefs.edit().remove(slot.name).apply()
        cache.remove(slot)
        missingMarker.add(slot)
    }

    override fun isConfigured(slot: SecretKeySlot): Boolean =
        cache.containsKey(slot) || (!missingMarker.contains(slot) && prefs.contains(slot.name))

    override fun maskedPreview(slot: SecretKeySlot): String {
        if (!isConfigured(slot)) return "Not configured"
        val value = getSecret(slot) ?: return "Not configured"
        return maskSecretValue(value)
    }

    companion object {
        private const val TAG = "EncryptedKeyVault"
        private const val PREFS_NAME = "bountyscope_encrypted_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "bountyscope_vault_aes256"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        fun maskSecretValue(value: String): String {
            val trimmed = value.trim()
            if (trimmed.length <= 8) return "••••••••"
            return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
        }

        fun redactSecrets(text: String): String {
            var redacted = text
            val patterns = listOf(
                Regex("""sk-ant-[A-Za-z0-9\-_]{8,}"""),
                Regex("""sk-(?:proj-)?[A-Za-z0-9\-_]{12,}"""),
                Regex("""AIza[0-9A-Za-z\-_]{20,}"""),
                Regex("""ghp_[0-9A-Za-z]{20,}"""),
                Regex("""(?i)(Bearer\s+)[A-Za-z0-9\-._~+/]+=*""")
            )
            patterns.forEach { regex ->
                redacted = regex.replace(redacted) { match ->
                    if (match.groupValues.size > 1 && match.groupValues[1].isNotEmpty()) {
                        "${match.groupValues[1]}[REDACTED]"
                    } else {
                        "[REDACTED_SECRET]"
                    }
                }
            }
            return redacted
        }
    }
}
