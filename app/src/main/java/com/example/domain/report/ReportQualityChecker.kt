package com.example.domain.report

import com.example.domain.analysis.AnalysisPipeline
import com.example.domain.model.FindingSeverity
import com.example.domain.model.ResearchProgram
import com.example.domain.model.VerificationStatus
import com.example.domain.model.VulnerabilityFinding
import com.example.domain.scope.AuthorizationDecision
import com.example.domain.scope.ScopeAuthorizationEngine
import com.example.domain.scope.TestingTechnique
import com.example.security.EncryptedKeyVault

data class QualityCheckIssue(
    val checkName: String,
    val isBlocking: Boolean,
    val message: String
)

data class ReportQualityResult(
    val issues: List<QualityCheckIssue>,
    val passedBlockingChecks: Boolean,
    val readyForHumanExport: Boolean
)

object ReportQualityChecker {

    fun validate(
        finding: VulnerabilityFinding,
        program: ResearchProgram?,
        existingFindings: List<VulnerabilityFinding>,
        scopeEngine: ScopeAuthorizationEngine
    ): ReportQualityResult {
        val issues = mutableListOf<QualityCheckIssue>()

        if (finding.evidence.trim().length < 10) {
            issues.add(QualityCheckIssue("Missing Evidence", true, "Provide concrete, non-sensitive observed evidence."))
        }

        if (finding.statusEnum() == VerificationStatus.UNVERIFIED ||
            finding.statusEnum() == VerificationStatus.FALSE_POSITIVE ||
            finding.statusEnum() == VerificationStatus.MANUAL_REVIEW_REQUIRED
        ) {
            issues.add(
                QualityCheckIssue(
                    "Unverified Claim",
                    true,
                    "Finding status is ${finding.statusEnum().displayName}. Verify independently before exporting."
                )
            )
        }

        if (finding.reproductionSteps.trim().length < 15) {
            issues.add(QualityCheckIssue("Invalid Reproduction Steps", true, "Include clear numbered reproduction steps."))
        }

        val expectedSeverity = when {
            finding.cvssScore >= 9.0 -> FindingSeverity.CRITICAL
            finding.cvssScore >= 7.0 -> FindingSeverity.HIGH
            finding.cvssScore >= 4.0 -> FindingSeverity.MEDIUM
            finding.cvssScore >= 0.1 -> FindingSeverity.LOW
            else -> FindingSeverity.INFO
        }
        if (finding.severityEnum() != expectedSeverity) {
            issues.add(
                QualityCheckIssue(
                    "Severity Mismatch",
                    true,
                    "Severity ${finding.severityEnum().displayName} does not match CVSS 4.0 score (${finding.cvssScore} -> ${expectedSeverity.displayName})."
                )
            )
        }

        if (program != null) {
            val scopeDecision = scopeEngine.evaluateAuthorization(
                rawTargetUrl = finding.affectedAsset,
                program = program,
                technique = TestingTechnique.PASSIVE_HEADERS,
                isEmergencyStopped = false,
                consumeRateQuota = false
            )
            if (scopeDecision is AuthorizationDecision.Denied) {
                issues.add(
                    QualityCheckIssue(
                        "Scope Violation",
                        true,
                        "Affected asset fails scope check (${scopeDecision.reason.name}): ${scopeDecision.message}"
                    )
                )
            }
        }

        val duplicate = AnalysisPipeline.findPotentialDuplicate(finding, existingFindings)
        if (duplicate != null) {
            issues.add(
                QualityCheckIssue(
                    "Duplicate Warning",
                    true,
                    "Closely matches existing finding '${duplicate.title}'."
                )
            )
        }

        val combinedText = listOf(
            finding.summary, finding.evidence, finding.safePoc, finding.reproductionSteps
        ).joinToString("\n")
        if (EncryptedKeyVault.redactSecrets(combinedText) != combinedText) {
            issues.add(
                QualityCheckIssue(
                    "Sensitive Information Detected",
                    true,
                    "Potential API key or Bearer token detected in report body. Redact before export."
                )
            )
        }

        if (finding.impact.trim().length < 15) {
            issues.add(QualityCheckIssue("Unclear Impact", true, "Clearly explain realistic security and business impact."))
        }

        if (finding.remediation.trim().length < 15) {
            issues.add(QualityCheckIssue("Missing Remediation", true, "Provide actionable remediation guidance."))
        }

        val passedBlocking = issues.none { it.isBlocking }
        return ReportQualityResult(
            issues = issues,
            passedBlockingChecks = passedBlocking,
            readyForHumanExport = passedBlocking && finding.humanApprovedForExport
        )
    }
}
