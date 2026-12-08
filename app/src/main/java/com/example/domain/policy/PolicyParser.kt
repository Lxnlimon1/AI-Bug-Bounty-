package com.example.domain.policy

import com.example.domain.ai.AgentRole
import com.example.domain.ai.AiAnalysisRequest
import com.example.domain.ai.AiProviderType
import com.example.domain.ai.MultiAiCoordinator
import com.example.domain.model.ProgramPlatform
import com.example.domain.model.ResearchProgram
import com.example.domain.model.RewardType
import org.json.JSONObject

data class ParsedPolicyResult(
    val programName: String,
    val platform: ProgramPlatform,
    val rewardType: RewardType,
    val inScopeDomains: List<String>,
    val outOfScopeDomains: List<String>,
    val permittedTechniques: List<String>,
    val prohibitedTechniques: List<String>,
    val maxRequestsPerMinute: Long,
    val parserSource: String
) {
    fun toResearchProgram(userId: String, policyUrl: String): ResearchProgram = ResearchProgram(
        userId = userId,
        name = programName.ifBlank { "Parsed Program" },
        platform = platform.name,
        rewardType = rewardType.name,
        policyUrl = policyUrl,
        inScopeDomains = inScopeDomains,
        outOfScopeDomains = outOfScopeDomains,
        permittedTechniques = permittedTechniques,
        prohibitedTechniques = prohibitedTechniques,
        maxRequestsPerMinute = maxRequestsPerMinute.coerceIn(1L, 120L),
        favorite = false,
        humanApproved = false
    )
}

class PolicyParser(
    private val aiCoordinator: MultiAiCoordinator? = null
) {
    fun parseDeterministic(
        rawPolicyText: String,
        defaultName: String = "Parsed Program",
        defaultPlatform: ProgramPlatform = ProgramPlatform.DIRECT_VDP
    ): ParsedPolicyResult {
        val lines = rawPolicyText.lines()
        val inScope = linkedSetOf<String>()
        val outScope = linkedSetOf<String>()
        var currentSection = Section.UNKNOWN

        val domainRegex = Regex("""(?:\*\.)?[a-zA-Z0-9-]+(?:\.[a-zA-Z0-9-]+)+""")
        lines.forEach { line ->
            val lower = line.lowercase()
            when {
                "out of scope" in lower || "out-of-scope" in lower || "excluded" in lower ->
                    currentSection = Section.OUT_OF_SCOPE
                "in scope" in lower || "in-scope" in lower || "eligible targets" in lower ->
                    currentSection = Section.IN_SCOPE
            }
            val found = domainRegex.findAll(line).map { it.value.lowercase() }.toList()
            if (currentSection == Section.OUT_OF_SCOPE) {
                outScope.addAll(found)
            } else {
                inScope.addAll(found)
            }
        }
        inScope.removeAll(outScope)

        val fullLower = rawPolicyText.lowercase()
        val rewardType = when {
            "no bounty" in fullLower || "no monetary" in fullLower || "vdp" in fullLower || "hall of fame" in fullLower ->
                RewardType.VDP_NO_BOUNTY
            "discretionary" in fullLower ->
                RewardType.DISCRETIONARY
            "bounty" in fullLower || "$" in rawPolicyText || "reward" in fullLower ->
                RewardType.PAID_BOUNTY
            else -> RewardType.VDP_NO_BOUNTY
        }

        val prohibited = linkedSetOf("DOS", "DESTRUCTIVE", "CREDENTIAL_STUFFING", "PHISHING")
        if ("social engineering" in fullLower) prohibited.add("SOCIAL_ENGINEERING")
        if ("automated scanner" in fullLower || "no automated" in fullLower) prohibited.add("AUTOMATED_SCANNING")

        val permitted = mutableListOf("PASSIVE_HEADERS", "PASSIVE_TLS", "PASSIVE_CONFIG")
        if ("api" in fullLower && "no automated" !in fullLower) {
            permitted.add("API_AUTH_REVIEW")
        }

        val rpmMatch = Regex("""(\d{1,3})\s*(?:req|requests)\s*/?\s*(?:min|minute)""", RegexOption.IGNORE_CASE)
            .find(rawPolicyText)
        val rpsMatch = Regex("""(\d{1,2})\s*(?:req|requests)\s*/?\s*(?:sec|second)""", RegexOption.IGNORE_CASE)
            .find(rawPolicyText)
        val rpm = when {
            rpmMatch != null -> rpmMatch.groupValues[1].toLongOrNull()?.coerceIn(1L, 120L) ?: 20L
            rpsMatch != null -> (rpsMatch.groupValues[1].toLongOrNull()?.times(60L) ?: 20L).coerceIn(1L, 120L)
            else -> 20L
        }

        return ParsedPolicyResult(
            programName = defaultName,
            platform = defaultPlatform,
            rewardType = rewardType,
            inScopeDomains = inScope.take(50),
            outOfScopeDomains = outScope.take(50),
            permittedTechniques = permitted,
            prohibitedTechniques = prohibited.toList(),
            maxRequestsPerMinute = rpm,
            parserSource = "Rule-Based Policy Parser"
        )
    }

    suspend fun parseWithAiOrFallback(
        rawPolicyText: String,
        providerType: AiProviderType,
        defaultName: String,
        defaultPlatform: ProgramPlatform
    ): ParsedPolicyResult {
        val deterministic = parseDeterministic(rawPolicyText, defaultName, defaultPlatform)
        val coordinator = aiCoordinator ?: return deterministic
        if (providerType == AiProviderType.RULE_BASED) return deterministic

        val instruction = """
            Extract the bug bounty testing policy into a single valid JSON object with keys:
            programName (string), rewardType ("PAID_BOUNTY"|"VDP_NO_BOUNTY"|"DISCRETIONARY"),
            inScopeDomains (array of domain strings), outOfScopeDomains (array of domain strings),
            maxRequestsPerMinute (integer 1..120), prohibitedTechniques (array of strings).
            Return ONLY raw JSON. Do not invent domains not present in the text.
        """.trimIndent()

        val aiResult = coordinator.getProvider(providerType).analyzeUnary(
            AiAnalysisRequest(
                role = AgentRole.PROGRAM_INTELLIGENCE,
                instruction = instruction,
                untrustedTargetData = rawPolicyText
            )
        )

        val jsonText = aiResult.getOrNull()?.trim()
            ?.removePrefix("```json")?.removePrefix("```")?.removeSuffix("```")?.trim()
            ?: return deterministic

        return try {
            val obj = JSONObject(jsonText)
            val inList = obj.optJSONArray("inScopeDomains")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            } ?: deterministic.inScopeDomains
            val outList = obj.optJSONArray("outOfScopeDomains")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            } ?: deterministic.outOfScopeDomains
            val prohibited = obj.optJSONArray("prohibitedTechniques")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            } ?: deterministic.prohibitedTechniques

            ParsedPolicyResult(
                programName = obj.optString("programName").ifBlank { defaultName },
                platform = defaultPlatform,
                rewardType = RewardType.fromRaw(obj.optString("rewardType")),
                inScopeDomains = inList.ifEmpty { deterministic.inScopeDomains },
                outOfScopeDomains = outList,
                permittedTechniques = deterministic.permittedTechniques,
                prohibitedTechniques = prohibited.ifEmpty { deterministic.prohibitedTechniques },
                maxRequestsPerMinute = obj.optLong("maxRequestsPerMinute", deterministic.maxRequestsPerMinute).coerceIn(1L, 120L),
                parserSource = providerType.displayName
            )
        } catch (_: Exception) {
            deterministic
        }
    }

    private enum class Section { UNKNOWN, IN_SCOPE, OUT_OF_SCOPE }
}
