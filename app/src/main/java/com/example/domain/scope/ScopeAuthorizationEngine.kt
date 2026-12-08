package com.example.domain.scope

import com.example.domain.model.ResearchProgram
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.util.Locale

enum class TestingTechnique(val isActive: Boolean, val alwaysProhibited: Boolean) {
    PASSIVE_HEADERS(isActive = false, alwaysProhibited = false),
    PASSIVE_TLS(isActive = false, alwaysProhibited = false),
    PASSIVE_CONFIG(isActive = false, alwaysProhibited = false),
    API_AUTH_REVIEW(isActive = true, alwaysProhibited = false),
    ACTIVE_PROBE(isActive = true, alwaysProhibited = false),
    DOS(isActive = true, alwaysProhibited = true),
    DESTRUCTIVE(isActive = true, alwaysProhibited = true),
    CREDENTIAL_STUFFING(isActive = true, alwaysProhibited = true),
    PHISHING(isActive = true, alwaysProhibited = true),
    MALWARE(isActive = true, alwaysProhibited = true),
    PII_EXFILTRATION(isActive = true, alwaysProhibited = true)
}

enum class DenialReason {
    EMERGENCY_STOP_ACTIVE,
    INVALID_URL,
    UNSUPPORTED_SCHEME,
    USERINFO_NOT_ALLOWED,
    SSRF_PRIVATE_OR_LOOPBACK_HOST,
    PROHIBITED_TECHNIQUE,
    NO_IN_SCOPE_RULES,
    EXCLUDED_BY_OUT_OF_SCOPE,
    NOT_IN_SCOPE,
    TECHNIQUE_NOT_PERMITTED,
    HUMAN_APPROVAL_REQUIRED,
    RATE_LIMIT_EXCEEDED
}

data class NormalizedTarget(
    val scheme: String,
    val host: String,
    val port: Int,
    val path: String,
    val normalizedUrl: String
)

sealed interface AuthorizationDecision {
    data class Authorized(
        val target: NormalizedTarget,
        val matchedPattern: String,
        val remainingMinuteQuota: Int
    ) : AuthorizationDecision

    data class Denied(
        val reason: DenialReason,
        val message: String,
        val normalizedUrl: String? = null
    ) : AuthorizationDecision
}

class SlidingWindowRateLimiter(
    private val timeProviderMs: () -> Long = { System.currentTimeMillis() }
) {
    private val timestampsByHost = mutableMapOf<String, ArrayDeque<Long>>()

    @Synchronized
    fun tryAcquire(host: String, maxRequestsPerMinute: Int): Pair<Boolean, Int> {
        val limit = maxRequestsPerMinute.coerceIn(1, 120)
        val now = timeProviderMs()
        val windowStart = now - 60_000L
        val queue = timestampsByHost.getOrPut(host.lowercase(Locale.ROOT)) { ArrayDeque() }
        while (queue.isNotEmpty() && queue.first() < windowStart) {
            queue.removeFirst()
        }
        return if (queue.size < limit) {
            queue.addLast(now)
            true to (limit - queue.size)
        } else {
            false to 0
        }
    }

    @Synchronized
    fun reset() {
        timestampsByHost.clear()
    }
}

class ScopeAuthorizationEngine(
    private val rateLimiter: SlidingWindowRateLimiter = SlidingWindowRateLimiter(),
    private val dnsResolver: (String) -> List<InetAddress> = { host ->
        try {
            InetAddress.getAllByName(host).toList()
        } catch (_: Exception) {
            emptyList()
        }
    }
) {

    fun normalizeUrl(rawUrl: String): Result<NormalizedTarget> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Target URL cannot be blank."))
        }
        val uri = try {
            URI(trimmed)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Malformed URL syntax."))
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
            ?: return Result.failure(IllegalArgumentException("URL must include http:// or https:// scheme."))
        if (scheme != "http" && scheme != "https") {
            return Result.failure(UnsupportedSchemeException("Only http and https schemes are permitted."))
        }
        if (!uri.rawUserInfo.isNullOrEmpty()) {
            return Result.failure(UserInfoRejectedException("URLs with embedded credentials are blocked."))
        }

        val rawHost = uri.host?.trim()?.lowercase(Locale.ROOT)?.trimEnd('.')
        if (rawHost.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("URL must include a valid hostname."))
        }

        val effectivePort = when {
            uri.port != -1 -> uri.port
            scheme == "https" -> 443
            else -> 80
        }
        val cleanPath = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val portSuffix = if ((scheme == "https" && effectivePort == 443) || (scheme == "http" && effectivePort == 80)) {
            ""
        } else {
            ":$effectivePort"
        }
        val querySuffix = uri.rawQuery?.let { "?$it" } ?: ""
        val normalized = "$scheme://$rawHost$portSuffix$cleanPath$querySuffix"

        return Result.success(
            NormalizedTarget(
                scheme = scheme,
                host = rawHost,
                port = effectivePort,
                path = cleanPath,
                normalizedUrl = normalized
            )
        )
    }

    fun isPrivateOrRestrictedHost(host: String, allowSafeLabLocalhost: Boolean = false): Boolean {
        val clean = host.trim().lowercase(Locale.ROOT).trimStart('[').trimEnd(']')
        if (clean.isEmpty()) return true

        val isExplicitLocalhost = clean == "localhost" || clean.endsWith(".localhost")
        if (isExplicitLocalhost && allowSafeLabLocalhost) {
            return false
        }

        if (isExplicitLocalhost ||
            clean.endsWith(".local") ||
            clean.endsWith(".internal") ||
            clean == "metadata.google.internal" ||
            clean == "0.0.0.0" ||
            clean == "::" ||
            clean == "::1"
        ) {
            return true
        }

        // Numeric IPv4 literal check
        parseIpv4Literal(clean)?.let { octets ->
            return isRestrictedIpv4Bytes(octets, allowSafeLabLocalhost)
        }

        // IPv6 literal check
        if (clean.contains(':')) {
            return try {
                val addr = InetAddress.getByName(clean)
                isRestrictedInetAddress(addr, allowSafeLabLocalhost)
            } catch (_: Exception) {
                true
            }
        }

        // Check resolved DNS records when network DNS is available
        val resolved = dnsResolver(clean)
        if (resolved.any { isRestrictedInetAddress(it, allowSafeLabLocalhost) }) {
            return true
        }

        return false
    }

    fun matchesScopePattern(host: String, rawPattern: String): Boolean {
        val cleanHost = host.trim().lowercase(Locale.ROOT).trimEnd('.')
        val pattern = extractHostFromPattern(rawPattern) ?: return false

        // Reject overly broad wildcards such as "*" or "*.com"
        if (pattern == "*" || pattern == "*.*") return false

        return if (pattern.startsWith("*.")) {
            val baseDomain = pattern.removePrefix("*.")
            // Must have at least two labels (e.g., example.com), never bare TLD like *.com
            if (!baseDomain.contains('.')) return false
            // Wildcard *.example.com strictly matches subdomains (api.example.com), never unrelated suffixes (badexample.com)
            cleanHost.endsWith(".$baseDomain") && cleanHost.length > baseDomain.length + 1
        } else {
            cleanHost == pattern
        }
    }

    fun evaluateAuthorization(
        rawTargetUrl: String,
        program: ResearchProgram,
        technique: TestingTechnique,
        isEmergencyStopped: Boolean,
        consumeRateQuota: Boolean = false
    ): AuthorizationDecision {
        if (isEmergencyStopped) {
            return AuthorizationDecision.Denied(
                DenialReason.EMERGENCY_STOP_ACTIVE,
                "Emergency Stop is active. All testing and probing are halted."
            )
        }

        if (technique.alwaysProhibited || technique.name in program.prohibitedTechniques) {
            return AuthorizationDecision.Denied(
                DenialReason.PROHIBITED_TECHNIQUE,
                "Technique ${technique.name} is strictly prohibited by platform safety and program rules."
            )
        }

        val normalizedResult = normalizeUrl(rawTargetUrl)
        val target = normalizedResult.getOrElse { err ->
            val reason = when (err) {
                is UnsupportedSchemeException -> DenialReason.UNSUPPORTED_SCHEME
                is UserInfoRejectedException -> DenialReason.USERINFO_NOT_ALLOWED
                else -> DenialReason.INVALID_URL
            }
            return AuthorizationDecision.Denied(reason, err.message ?: "Invalid target URL.")
        }

        val allowSafeLabLocalhost = program.platformEnum() == com.example.domain.model.ProgramPlatform.SAFE_LAB
        if (isPrivateOrRestrictedHost(target.host, allowSafeLabLocalhost = allowSafeLabLocalhost)) {
            return AuthorizationDecision.Denied(
                DenialReason.SSRF_PRIVATE_OR_LOOPBACK_HOST,
                "Blocked by SSRF guard: ${target.host} resolves to a private, loopback, or metadata address.",
                target.normalizedUrl
            )
        }

        if (program.inScopeDomains.isEmpty()) {
            return AuthorizationDecision.Denied(
                DenialReason.NO_IN_SCOPE_RULES,
                "Program '${program.name}' has no parsed in-scope domains.",
                target.normalizedUrl
            )
        }

        val excludedPattern = program.outOfScopeDomains.firstOrNull { matchesScopePattern(target.host, it) }
        if (excludedPattern != null) {
            return AuthorizationDecision.Denied(
                DenialReason.EXCLUDED_BY_OUT_OF_SCOPE,
                "Host ${target.host} is explicitly excluded by out-of-scope rule '$excludedPattern'.",
                target.normalizedUrl
            )
        }

        val matchedInScope = program.inScopeDomains.firstOrNull { matchesScopePattern(target.host, it) }
            ?: return AuthorizationDecision.Denied(
                DenialReason.NOT_IN_SCOPE,
                "Host ${target.host} does not match any authorized scope rule for '${program.name}'.",
                target.normalizedUrl
            )

        if (technique.name !in program.permittedTechniques && technique.isActive) {
            return AuthorizationDecision.Denied(
                DenialReason.TECHNIQUE_NOT_PERMITTED,
                "Technique ${technique.name} is not in '${program.name}' permitted techniques.",
                target.normalizedUrl
            )
        }

        if (technique.isActive && !program.humanApproved) {
            return AuthorizationDecision.Denied(
                DenialReason.HUMAN_APPROVAL_REQUIRED,
                "Human researcher approval is required before running active technique ${technique.name}.",
                target.normalizedUrl
            )
        }

        val remainingQuota = if (consumeRateQuota) {
            val (allowed, remaining) = rateLimiter.tryAcquire(target.host, program.maxRequestsPerMinute.toInt())
            if (!allowed) {
                return AuthorizationDecision.Denied(
                    DenialReason.RATE_LIMIT_EXCEEDED,
                    "Rate limit (${program.maxRequestsPerMinute} req/min) exceeded for ${target.host}.",
                    target.normalizedUrl
                )
            }
            remaining
        } else {
            program.maxRequestsPerMinute.toInt()
        }

        return AuthorizationDecision.Authorized(
            target = target,
            matchedPattern = matchedInScope,
            remainingMinuteQuota = remainingQuota
        )
    }

    fun validateRedirect(
        originalUrl: String,
        redirectLocation: String,
        program: ResearchProgram,
        technique: TestingTechnique,
        isEmergencyStopped: Boolean
    ): AuthorizationDecision {
        val baseUri = try {
            URI(originalUrl)
        } catch (_: Exception) {
            return AuthorizationDecision.Denied(DenialReason.INVALID_URL, "Invalid origin URL.")
        }
        val resolvedLocation = try {
            baseUri.resolve(redirectLocation.trim()).toString()
        } catch (_: Exception) {
            return AuthorizationDecision.Denied(DenialReason.INVALID_URL, "Invalid redirect target.")
        }
        return evaluateAuthorization(
            rawTargetUrl = resolvedLocation,
            program = program,
            technique = technique,
            isEmergencyStopped = isEmergencyStopped,
            consumeRateQuota = false
        )
    }

    private fun extractHostFromPattern(rawPattern: String): String? {
        val trimmed = rawPattern.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) return null
        val noScheme = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore(':')
            .trimEnd('.')
        return noScheme.takeIf { it.isNotEmpty() }
    }

    private fun parseIpv4Literal(host: String): ByteArray? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val bytes = ByteArray(4)
        for (i in 0 until 4) {
            val num = parts[i].toIntOrNull() ?: return null
            if (num !in 0..255) return null
            bytes[i] = num.toByte()
        }
        return bytes
    }

    private fun isRestrictedInetAddress(addr: InetAddress, allowSafeLabLocalhost: Boolean): Boolean {
        if (allowSafeLabLocalhost && addr.isLoopbackAddress) return false
        return when (addr) {
            is Inet4Address -> isRestrictedIpv4Bytes(addr.address, allowSafeLabLocalhost)
            is Inet6Address -> {
                val firstByte = addr.address[0].toInt() and 0xFF
                val isUniqueLocal = (firstByte and 0xFE) == 0xFC
                addr.isLoopbackAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isAnyLocalAddress ||
                    addr.isMulticastAddress ||
                    isUniqueLocal
            }
            else -> addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress || addr.isAnyLocalAddress
        }
    }

    private fun isRestrictedIpv4Bytes(bytes: ByteArray, allowSafeLabLocalhost: Boolean): Boolean {
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        if (b0 == 127) return !allowSafeLabLocalhost // 127.0.0.0/8 loopback
        if (b0 == 0) return true // 0.0.0.0/8
        if (b0 == 10) return true // 10.0.0.0/8 private
        if (b0 == 172 && b1 in 16..31) return true // 172.16.0.0/12 private
        if (b0 == 192 && b1 == 168) return true // 192.168.0.0/16 private
        if (b0 == 169 && b1 == 254) return true // 169.254.0.0/16 link-local / cloud metadata
        if (b0 == 100 && b1 in 64..127) return true // 100.64.0.0/10 CGNAT
        if (b0 >= 224) return true // multicast & reserved
        return false
    }

    private class UnsupportedSchemeException(message: String) : IllegalArgumentException(message)
    private class UserInfoRejectedException(message: String) : IllegalArgumentException(message)
}
