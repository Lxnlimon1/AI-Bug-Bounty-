package com.example.domain.report

import com.example.domain.model.ResearchProgram
import com.example.domain.model.VulnerabilityFinding
import com.example.security.EncryptedKeyVault

object ReportExporter {

    fun toMarkdown(finding: VulnerabilityFinding, program: ResearchProgram?): String {
        val clean = redactFinding(finding)
        return buildString {
            appendLine("# ${clean.title}")
            appendLine()
            appendLine("- **Program:** ${program?.name ?: clean.programId} (${program?.platformEnum()?.displayName ?: "Unknown"})")
            appendLine("- **Affected Asset:** `${clean.affectedAsset}`")
            appendLine("- **Category:** ${clean.category}")
            appendLine("- **Severity:** ${clean.severityEnum().displayName} (CVSS 4.0: ${clean.cvssScore} — `${clean.cvssVector}`)")
            appendLine("- **Verification Status:** ${clean.statusEnum().displayName}")
            appendLine()
            appendLine("## Executive Summary")
            appendLine(clean.summary)
            appendLine()
            appendLine("## Preconditions")
            appendLine(clean.preconditions.ifBlank { "None beyond normal target reachability." })
            appendLine()
            appendLine("## Reproduction Steps")
            appendLine(clean.reproductionSteps)
            appendLine()
            appendLine("## Safe Proof of Concept")
            appendLine("```")
            appendLine(clean.safePoc.ifBlank { "N/A (passive observation)" })
            appendLine("```")
            appendLine()
            appendLine("## Actual vs. Expected Result")
            appendLine("- **Actual Result:** ${clean.actualResult}")
            appendLine("- **Expected Result:** ${clean.expectedResult}")
            appendLine()
            appendLine("## Security Impact")
            appendLine(clean.impact)
            appendLine()
            appendLine("## Evidence")
            appendLine("```")
            appendLine(clean.evidence)
            appendLine("```")
            appendLine()
            appendLine("## Recommended Remediation")
            appendLine(clean.remediation)
            appendLine()
            appendLine("## AI Cross-Review Note")
            appendLine(clean.aiReviewNote.ifBlank { "Human researcher reviewed prior to manual submission." })
            appendLine()
            appendLine("## References")
            appendLine("- OWASP Web Security Testing Guide (WSTG)")
            appendLine("- FIRST CVSS v4.0 Specification")
        }
    }

    fun toHtml(finding: VulnerabilityFinding, program: ResearchProgram?): String {
        val clean = redactFinding(finding)
        fun esc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("\n", "<br/>")

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8" />
              <title>${esc(clean.title)}</title>
              <style>
                body { font-family: system-ui, -apple-system, sans-serif; margin: 32px; color: #0f172a; line-height: 1.6; }
                h1 { color: #064e3b; border-bottom: 2px solid #10b981; padding-bottom: 8px; }
                h2 { color: #1e293b; margin-top: 24px; }
                pre { background: #0f172a; color: #e2e8f0; padding: 14px; border-radius: 8px; overflow-x: auto; }
                .meta { background: #f1f5f9; padding: 14px; border-radius: 8px; }
              </style>
            </head>
            <body>
              <h1>${esc(clean.title)}</h1>
              <div class="meta">
                <strong>Program:</strong> ${esc(program?.name ?: clean.programId)}<br/>
                <strong>Asset:</strong> <code>${esc(clean.affectedAsset)}</code><br/>
                <strong>Category:</strong> ${esc(clean.category)}<br/>
                <strong>Severity:</strong> ${esc(clean.severityEnum().displayName)} (CVSS 4.0: ${clean.cvssScore} / <code>${esc(clean.cvssVector)}</code>)<br/>
                <strong>Status:</strong> ${esc(clean.statusEnum().displayName)}
              </div>
              <h2>Executive Summary</h2>
              <p>${esc(clean.summary)}</p>
              <h2>Preconditions</h2>
              <p>${esc(clean.preconditions)}</p>
              <h2>Reproduction Steps</h2>
              <p>${esc(clean.reproductionSteps)}</p>
              <h2>Safe Proof of Concept</h2>
              <pre>${esc(clean.safePoc)}</pre>
              <h2>Actual vs. Expected Result</h2>
              <p><strong>Actual:</strong> ${esc(clean.actualResult)}<br/><strong>Expected:</strong> ${esc(clean.expectedResult)}</p>
              <h2>Security Impact</h2>
              <p>${esc(clean.impact)}</p>
              <h2>Evidence</h2>
              <pre>${esc(clean.evidence)}</pre>
              <h2>Recommended Remediation</h2>
              <p>${esc(clean.remediation)}</p>
              <h2>References</h2>
              <ul>
                <li>OWASP Web Security Testing Guide (WSTG)</li>
                <li>FIRST CVSS v4.0 Specification</li>
              </ul>
            </body>
            </html>
        """.trimIndent()
    }

    private fun redactFinding(finding: VulnerabilityFinding): VulnerabilityFinding = finding.copy(
        summary = EncryptedKeyVault.redactSecrets(finding.summary),
        safePoc = EncryptedKeyVault.redactSecrets(finding.safePoc),
        evidence = EncryptedKeyVault.redactSecrets(finding.evidence),
        reproductionSteps = EncryptedKeyVault.redactSecrets(finding.reproductionSteps)
    )
}
