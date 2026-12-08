package com.example.data.remote

import android.util.Log
import com.example.domain.model.ProgramPlatform
import com.example.domain.model.ResearchProgram
import com.example.domain.model.RewardType
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class DiscoveredProgram(
    val id: String,
    val name: String,
    val platform: ProgramPlatform,
    val rewardType: RewardType,
    val policyUrl: String,
    val inScopeDomains: List<String>,
    val outOfScopeDomains: List<String>,
    val assetTypes: List<String>,
    val sourceLabel: String
) {
    fun toResearchProgram(userId: String): ResearchProgram = ResearchProgram(
        userId = userId,
        name = name,
        platform = platform.name,
        rewardType = rewardType.name,
        policyUrl = policyUrl,
        inScopeDomains = inScopeDomains,
        outOfScopeDomains = outOfScopeDomains,
        maxRequestsPerMinute = 20L,
        favorite = true,
        humanApproved = false
    )
}

class PublicBountyFeedClient {
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val moshi by lazy { Moshi.Builder().build() }
    private val listAdapter by lazy {
        moshi.adapter<List<Map<String, Any?>>>(
            Types.newParameterizedType(List::class.java, Map::class.java)
        )
    }

    suspend fun fetchPublicPrograms(platform: ProgramPlatform): Result<List<DiscoveredProgram>> =
        withContext(Dispatchers.IO) {
            if (platform == ProgramPlatform.SAFE_LAB) {
                return@withContext Result.success(builtInSafeLabCatalog())
            }
            val feedUrl = when (platform) {
                ProgramPlatform.HACKERONE ->
                    "https://raw.githubusercontent.com/arkadiyt/bounty-targets-data/main/data/hackerone_data.json"
                ProgramPlatform.BUGCROWD ->
                    "https://raw.githubusercontent.com/arkadiyt/bounty-targets-data/main/data/bugcrowd_data.json"
                ProgramPlatform.INTIGRITI ->
                    "https://raw.githubusercontent.com/arkadiyt/bounty-targets-data/main/data/intigriti_data.json"
                ProgramPlatform.YESWEHACK ->
                    "https://raw.githubusercontent.com/arkadiyt/bounty-targets-data/main/data/yeswehack_data.json"
                ProgramPlatform.DIRECT_VDP ->
                    "https://raw.githubusercontent.com/arkadiyt/bounty-targets-data/main/data/federacy_data.json"
                ProgramPlatform.SAFE_LAB -> ""
            }

            try {
                val request = Request.Builder()
                    .url(feedUrl)
                    .header("Accept", "application/json")
                    .header("User-Agent", "BountyScope-Android/1.0")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Public feed returned HTTP ${response.code}")
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    val parsed = parseFeedJson(body, platform)
                    Result.success(parsed)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Public bounty feed fetch failed for $platform", e)
                Result.failure(e)
            }
        }

    internal fun parseFeedJson(rawJson: String, platform: ProgramPlatform): List<DiscoveredProgram> {
        val array = listAdapter.fromJson(rawJson).orEmpty()
        val results = mutableListOf<DiscoveredProgram>()

        array.take(80).forEachIndexed { i, item ->
            val name = (item["name"] as? String)?.trim().orEmpty()
            if (name.isEmpty()) return@forEachIndexed
            val url = (item["url"] as? String)?.takeIf { it.isNotBlank() } ?: "https://example.com"

            val offersBounties = (item["offers_bounties"] as? Boolean == true) ||
                (item["bounty"] as? Boolean == true) ||
                ((item["max_bounty"] as? Number)?.toDouble() ?: 0.0) > 0.0
            val rewardType = if (offersBounties) RewardType.PAID_BOUNTY else RewardType.VDP_NO_BOUNTY

            @Suppress("UNCHECKED_CAST")
            val targetsObj = item["targets"] as? Map<String, Any?>
            val inScope = mutableListOf<String>()
            val outScope = mutableListOf<String>()
            val assetTypes = linkedSetOf<String>()

            @Suppress("UNCHECKED_CAST")
            val inList = targetsObj?.get("in_scope") as? List<Map<String, Any?>>
            inList?.take(20)?.forEach { t ->
                val identifier = ((t["asset_identifier"] as? String) ?: (t["target"] as? String)).orEmpty().trim()
                val type = ((t["asset_type"] as? String) ?: (t["type"] as? String)).orEmpty().uppercase()
                if (identifier.isNotBlank()) inScope.add(identifier)
                if (type.isNotBlank()) assetTypes.add(type)
            }

            @Suppress("UNCHECKED_CAST")
            val outList = targetsObj?.get("out_of_scope") as? List<Map<String, Any?>>
            outList?.take(20)?.forEach { t ->
                val identifier = ((t["asset_identifier"] as? String) ?: (t["target"] as? String)).orEmpty().trim()
                if (identifier.isNotBlank()) outScope.add(identifier)
            }

            if (inScope.isEmpty()) return@forEachIndexed

            results.add(
                DiscoveredProgram(
                    id = "${platform.name}_${i}_${name.hashCode()}",
                    name = name,
                    platform = platform,
                    rewardType = rewardType,
                    policyUrl = url,
                    inScopeDomains = inScope.distinct(),
                    outOfScopeDomains = outScope.distinct(),
                    assetTypes = assetTypes.toList().ifEmpty { listOf("URL") },
                    sourceLabel = "Public Directory (${platform.displayName})"
                )
            )
        }
        return results
    }

    fun builtInSafeLabCatalog(): List<DiscoveredProgram> = listOf(
        DiscoveredProgram(
            id = "safe_lab_juice_shop",
            name = "OWASP Juice Shop (Local Safe Lab)",
            platform = ProgramPlatform.SAFE_LAB,
            rewardType = RewardType.VDP_NO_BOUNTY,
            policyUrl = "https://owasp.org/www-project-juice-shop/",
            inScopeDomains = listOf("localhost", "demo.owasp-juice.shop"),
            outOfScopeDomains = listOf("admin.internal.local"),
            assetTypes = listOf("URL", "API"),
            sourceLabel = "Local Safe Lab"
        ),
        DiscoveredProgram(
            id = "safe_lab_webgoat",
            name = "OWASP WebGoat (Local Training Lab)",
            platform = ProgramPlatform.SAFE_LAB,
            rewardType = RewardType.VDP_NO_BOUNTY,
            policyUrl = "https://owasp.org/www-project-webgoat/",
            inScopeDomains = listOf("localhost"),
            outOfScopeDomains = emptyList(),
            assetTypes = listOf("URL"),
            sourceLabel = "Local Safe Lab"
        )
    )

    private companion object {
        const val TAG = "PublicBountyFeed"
    }
}
