package com.example.domain.analysis

import com.example.domain.model.ResearchProgram
import com.example.domain.model.VerificationStatus
import com.example.domain.model.VulnerabilityFinding
import com.example.domain.scope.AuthorizationDecision
import com.example.domain.scope.ScopeAuthorizationEngine
import com.example.domain.scope.TestingTechnique
import java.util.Locale

data class PipelineStageReport(
    val stage1Detection: String,
    val stage2Context: String,
    val stage3Evidence: String,
    val stage4Verification: VerificationStatus,
    val stage5Impact: String,
    val stage6Severity: String,
    val stage7DuplicateOfId: String?
)

object AnalysisPipeline {

    fun findPotentialDuplicate(
        candidate: VulnerabilityFinding,
        existingFindings: List<VulnerabilityFinding>
    ): VulnerabilityFinding? {
        val candidateHost = candidate.affectedAsset.lowercase(Locale.ROOT).substringBefore('?')
        val candidateTokens = tokenize(candidate.title + " " + candidate.category)
        if (candidateTokens.isEmpty()) return null

        return existingFindings.firstOrNull { existing ->
            if (existing.id == candidate.id) return@firstOrNull false
            val existingHost = existing.affectedAsset.lowercase(Locale.ROOT).substringBefore('?')
            if (existingHost != candidateHost) return@firstOrNull false
            val existingTokens = tokenize(existing.title + " " + existing.category)
            val intersection = candidateTokens.intersect(existingTokens).size.toDouble()
            val union = candidateTokens.union(existingTokens).size.toDouble().coerceAtLeast(1.0)
            (intersection / union) >= 0.55
        }
    }

    fun evaluateSevenStage(
        finding: VulnerabilityFinding,
        program: ResearchProgram?,
        existingFindings: List<VulnerabilityFinding>,
        scopeEngine: ScopeAuthorizationEngine
    ): PipelineStageReport {
        val duplicate = findPotentialDuplicate(finding, existingFindings)
        val inScope = if (program != null) {
            scopeEngine.evaluateAuthorization(
                rawTargetUrl = finding.affectedAsset,
                program = program,
                technique = TestingTechnique.PASSIVE_HEADERS,
                isEmergencyStopped = false,
                consumeRateQuota = false
            ) is AuthorizationDecision.Authorized
        } else {
            true
        }

        val hasConcreteEvidence = finding.evidence.isNotBlank() && finding.actualResult.isNotBlank()
        val status = when {
            !inScope -> VerificationStatus.OUT_OF_SCOPE
            duplicate != null -> VerificationStatus.DUPLICATE
            !hasConcreteEvidence -> VerificationStatus.UNVERIFIED
            finding.statusEnum() == VerificationStatus.CONFIRMED &&
                finding.reproductionSteps.isNotBlank() &&
                finding.aiReviewNote.contains("verified", ignoreCase = true) -> VerificationStatus.CONFIRMED
            finding.statusEnum() == VerificationStatus.MANUAL_REVIEW_REQUIRED -> VerificationStatus.MANUAL_REVIEW_REQUIRED
            else -> VerificationStatus.LIKELY
        }

        return PipelineStageReport(
            stage1Detection = "${finding.category}: ${finding.title}",
            stage2Context = "Asset=${finding.affectedAsset} | InScope=$inScope",
            stage3Evidence = if (hasConcreteEvidence) "Minimal non-sensitive evidence captured" else "Missing concrete evidence",
            stage4Verification = status,
            stage5Impact = finding.impact.ifBlank { "Impact requires explicit justification" },
            stage6Severity = "${finding.severityEnum().displayName} (CVSS ${finding.cvssScore})",
            stage7DuplicateOfId = duplicate?.id
        )
    }

    private fun tokenize(text: String): Set<String> =
        Regex("[a-z0-9]+")
            .findAll(text.lowercase(Locale.ROOT))
            .map { it.value }
            .filter { it.length > 2 }
            .toSet()
}
