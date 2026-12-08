package com.example

import com.example.data.remote.PublicBountyFeedClient
import com.example.domain.analysis.AnalysisPipeline
import com.example.domain.model.FindingSeverity
import com.example.domain.model.ProgramPlatform
import com.example.domain.model.ResearchProgram
import com.example.domain.model.RewardType
import com.example.domain.model.VerificationStatus
import com.example.domain.model.VulnerabilityFinding
import com.example.domain.policy.PolicyParser
import com.example.domain.report.AttackComplexity
import com.example.domain.report.AttackVector
import com.example.domain.report.Cvss4Calculator
import com.example.domain.report.Cvss4Metrics
import com.example.domain.report.ImpactLevel
import com.example.domain.report.PrivilegesRequired
import com.example.domain.report.ReportExporter
import com.example.domain.report.ReportQualityChecker
import com.example.domain.report.UserInteraction
import com.example.domain.scanner.SafePassiveScanner
import com.example.domain.scope.ScopeAuthorizationEngine
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.BugExplanationResolver
import com.example.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3To8UnitTests {

    private val scopeEngine = ScopeAuthorizationEngine(dnsResolver = { emptyList() })

    private fun sampleProgram(): ResearchProgram = ResearchProgram(
        id = "prog_1",
        userId = "uid_1",
        name = "Acme Security",
        platform = ProgramPlatform.HACKERONE.name,
        rewardType = RewardType.PAID_BOUNTY.name,
        inScopeDomains = listOf("*.acme.com", "api.acme.com"),
        outOfScopeDomains = listOf("blog.acme.com")
    )

    @Test
    fun policyParser_extractsInScopeOutOfScopeAndRpm() {
        val raw = """
            Rewards: Paid bounty up to $5,000.
            In-Scope:
            *.acme.com
            portal.acme.com
            Out-of-Scope:
            blog.acme.com
            Rules: Max 12 requests/minute. No automated scanner floods.
        """.trimIndent()
        val parsed = PolicyParser().parseDeterministic(raw, "Acme", ProgramPlatform.HACKERONE)
        assertEquals(RewardType.PAID_BOUNTY, parsed.rewardType)
        assertTrue("*.acme.com" in parsed.inScopeDomains)
        assertTrue("blog.acme.com" in parsed.outOfScopeDomains)
        assertFalse("blog.acme.com" in parsed.inScopeDomains)
        assertEquals(12L, parsed.maxRequestsPerMinute)
        assertTrue("AUTOMATED_SCANNING" in parsed.prohibitedTechniques)
    }

    @Test
    fun publicFeedClient_parsesJsonAndSeparatesPaidVsVdp() {
        val sampleJson = """
            [
              {
                "name": "Acme Paid",
                "url": "https://hackerone.com/acme",
                "offers_bounties": true,
                "targets": {
                  "in_scope": [{"asset_identifier": "api.acme.com", "asset_type": "URL"}],
                  "out_of_scope": [{"asset_identifier": "legacy.acme.com"}]
                }
              },
              {
                "name": "NonProfit VDP",
                "url": "https://hackerone.com/nonprofit",
                "offers_bounties": false,
                "targets": {
                  "in_scope": [{"asset_identifier": "www.nonprofit.org", "asset_type": "URL"}],
                  "out_of_scope": []
                }
              }
            ]
        """.trimIndent()
        val items = PublicBountyFeedClient().parseFeedJson(sampleJson, ProgramPlatform.HACKERONE)
        assertEquals(2, items.size)
        assertEquals(RewardType.PAID_BOUNTY, items[0].rewardType)
        assertEquals(RewardType.VDP_NO_BOUNTY, items[1].rewardType)
        assertEquals(listOf("api.acme.com"), items[0].inScopeDomains)
    }

    @Test
    fun passiveScanner_flagsMissingHstsWildcardCorsAndInsecureCookies() {
        val scanner = SafePassiveScanner(scopeEngine)
        val headers = mapOf(
            "Access-Control-Allow-Origin" to "*",
            "Access-Control-Allow-Credentials" to "true",
            "Server" to "nginx/1.18.0"
        )
        val findings = scanner.analyzeHeadersPassively(
            targetUrl = "https://api.acme.com/v1/me",
            program = sampleProgram(),
            isHttps = true,
            statusCode = 200,
            headerLookup = { headers[it] },
            setCookies = listOf("sid=abc123; Path=/")
        )
        assertTrue(findings.size >= 6)
        assertTrue(findings.any { it.title.contains("HSTS") })
        assertTrue(findings.any { it.title.contains("CORS") })
        assertTrue(findings.any { it.title.contains("Cookie") })
        assertTrue(findings.any { it.title.contains("Content-Security-Policy") })
        assertTrue(findings.any { it.title.contains("Clickjacking") })
        assertTrue(findings.any { it.damagePercent() in 1..100 })
    }

    @Test
    fun cvss4Calculator_computesCriticalAndInfoAccurately() {
        val critical = Cvss4Calculator.calculate(
            Cvss4Metrics(
                av = AttackVector.NETWORK,
                ac = AttackComplexity.LOW,
                pr = PrivilegesRequired.NONE,
                ui = UserInteraction.NONE,
                vc = ImpactLevel.HIGH,
                vi = ImpactLevel.HIGH,
                va = ImpactLevel.HIGH,
                sc = ImpactLevel.HIGH
            )
        )
        assertTrue(critical.score >= 9.0)
        assertEquals(FindingSeverity.CRITICAL, critical.severity)
        assertTrue(critical.vector.startsWith("CVSS:4.0/AV:N"))

        val info = Cvss4Calculator.calculate(Cvss4Metrics())
        assertEquals(0.0, info.score, 0.001)
        assertEquals(FindingSeverity.INFO, info.severity)
    }

    @Test
    fun analysisPipeline_detectsDuplicateAndEnforcesOutOfScope() {
        val existing = VulnerabilityFinding(
            id = "f1",
            programId = "prog_1",
            title = "IDOR on Order Details Endpoint",
            affectedAsset = "https://api.acme.com/orders/100",
            category = "Broken Access Control"
        )
        val duplicateCandidate = VulnerabilityFinding(
            id = "f2",
            programId = "prog_1",
            title = "IDOR on Order Details Endpoint",
            affectedAsset = "https://api.acme.com/orders/100?view=full",
            category = "Broken Access Control"
        )
        val foundDup = AnalysisPipeline.findPotentialDuplicate(duplicateCandidate, listOf(existing))
        assertNotNull(foundDup)

        val outOfScopeFinding = existing.copy(id = "f3", affectedAsset = "https://blog.acme.com/post")
        val stageReport = AnalysisPipeline.evaluateSevenStage(outOfScopeFinding, sampleProgram(), listOf(existing), scopeEngine)
        assertEquals(VerificationStatus.OUT_OF_SCOPE, stageReport.stage4Verification)
    }

    @Test
    fun reportQualityChecker_blocksSecretsMismatchUnverifiedAndAllowsCleanApprovedFinding() {
        val badFinding = VulnerabilityFinding(
            id = "f_bad",
            programId = "prog_1",
            title = "Test",
            affectedAsset = "https://blog.acme.com/admin",
            severity = FindingSeverity.CRITICAL.name,
            cvssScore = 2.0,
            verificationStatus = VerificationStatus.UNVERIFIED.name,
            evidence = "Authorization: Bearer supersecret_token_value_123456",
            reproductionSteps = "short",
            impact = "short",
            remediation = "short"
        )
        val badQc = ReportQualityChecker.validate(badFinding, sampleProgram(), emptyList(), scopeEngine)
        assertFalse(badQc.passedBlockingChecks)
        assertFalse(badQc.readyForHumanExport)
        assertTrue(badQc.issues.any { it.checkName == "Sensitive Information Detected" })
        assertTrue(badQc.issues.any { it.checkName == "Scope Violation" })
        assertTrue(badQc.issues.any { it.checkName == "Severity Mismatch" })

        val cleanFinding = VulnerabilityFinding(
            id = "f_good",
            programId = "prog_1",
            title = "Cross-Origin Resource Sharing Misconfiguration",
            affectedAsset = "https://api.acme.com/v1/profile",
            category = "API Security",
            severity = FindingSeverity.MEDIUM.name,
            cvssScore = 5.3,
            verificationStatus = VerificationStatus.CONFIRMED.name,
            summary = "Authenticated endpoint returns permissive CORS headers.",
            reproductionSteps = "1. Send passive GET with Origin header.\n2. Inspect ACAO and ACAC headers.",
            safePoc = "curl -i https://api.acme.com/v1/profile",
            actualResult = "Observed ACAO: * with ACAC: true",
            expectedResult = "Explicit origin allowlist enforced.",
            impact = "Cross-origin readers could access authenticated API data in supported clients.",
            evidence = "HTTP 200 | ACAO=* | ACAC=true",
            remediation = "Replace wildcard origin with an explicit allowlist of trusted origins.",
            humanApprovedForExport = true
        )
        val goodQc = ReportQualityChecker.validate(cleanFinding, sampleProgram(), emptyList(), scopeEngine)
        assertTrue(goodQc.passedBlockingChecks)
        assertTrue(goodQc.readyForHumanExport)
    }

    @Test
    fun reportExporter_redactsSecretsAndEscapesHtml() {
        val finding = VulnerabilityFinding(
            id = "f_exp",
            programId = "prog_1",
            title = "XSS <script>alert(1)</script>",
            affectedAsset = "https://api.acme.com/search",
            category = "XSS",
            severity = FindingSeverity.MEDIUM.name,
            cvssScore = 5.4,
            verificationStatus = VerificationStatus.CONFIRMED.name,
            summary = "Reflected payload with token sk-proj-1234567890abcdef123456",
            evidence = "Authorization: Bearer secret_token_987654321",
            reproductionSteps = "1. Load search page with benign marker.",
            actualResult = "Unescaped output returned.",
            expectedResult = "Output encoded.",
            impact = "Script execution in victim origin.",
            remediation = "Encode output contextually."
        )
        val md = ReportExporter.toMarkdown(finding, sampleProgram())
        assertFalse(md.contains("secret_token_987654321"))
        assertFalse(md.contains("sk-proj-1234567890abcdef123456"))
        assertTrue(md.contains("[REDACTED"))

        val html = ReportExporter.toHtml(finding, sampleProgram())
        assertTrue(html.contains("&lt;script&gt;"))
        assertFalse(html.contains("<script>alert"))
    }

    @Test
    fun i18nAndBugExplanation_supportsBengaliEnglishSpanishWithRootCauseAndFix() {
        val sampleFinding = VulnerabilityFinding(
            id = "f_cors",
            programId = "prog_1",
            title = "Permissive CORS Policy with Credentials Enabled",
            affectedAsset = "https://api.acme.com/v1/me",
            category = "API Security Misconfiguration",
            cvssScore = 7.1
        )
        AppLanguage.entries.forEach { lang ->
            val ui = stringsFor(lang)
            assertTrue(ui.scanButton.isNotBlank())
            assertTrue(ui.whyHappenedLabel.isNotBlank())
            assertTrue(ui.howToFixLabel.isNotBlank())

            val exp = BugExplanationResolver.resolve(sampleFinding, lang)
            assertTrue(exp.localizedTitle.isNotBlank())
            assertTrue(exp.whyItHappened.length > 25)
            assertTrue(exp.howToFixSteps.contains("1.") || exp.howToFixSteps.contains("১."))
        }
        assertEquals(AppLanguage.ES, AppLanguage.fromCode("es"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.BN, AppLanguage.fromCode("bn"))
    }
}
