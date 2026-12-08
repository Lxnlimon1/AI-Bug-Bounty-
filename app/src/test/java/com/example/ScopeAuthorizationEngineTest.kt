package com.example

import com.example.domain.model.ProgramPlatform
import com.example.domain.model.ResearchProgram
import com.example.domain.model.RewardType
import com.example.domain.scope.AuthorizationDecision
import com.example.domain.scope.DenialReason
import com.example.domain.scope.ScopeAuthorizationEngine
import com.example.domain.scope.SlidingWindowRateLimiter
import com.example.domain.scope.TestingTechnique
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class ScopeAuthorizationEngineTest {

    private val publicDns: (String) -> List<InetAddress> = { host ->
        when (host) {
            "rebind.example.com" -> listOf(InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
            else -> listOf(InetAddress.getByAddress(byteArrayOf(93, 184.toByte(), 216.toByte(), 34)))
        }
    }

    private fun sampleProgram(
        humanApproved: Boolean = false,
        rpm: Long = 5L
    ) = ResearchProgram(
        id = "prog_1",
        userId = "user_1",
        name = "Example Bounty",
        platform = ProgramPlatform.HACKERONE.name,
        rewardType = RewardType.PAID_BOUNTY.name,
        policyUrl = "https://hackerone.com/example",
        inScopeDomains = listOf("*.example.com", "portal.example.org"),
        outOfScopeDomains = listOf("admin.example.com"),
        permittedTechniques = listOf("PASSIVE_HEADERS", "PASSIVE_TLS", "ACTIVE_PROBE"),
        prohibitedTechniques = listOf("DOS", "DESTRUCTIVE"),
        maxRequestsPerMinute = rpm,
        humanApproved = humanApproved
    )

    @Test
    fun `matches exact and valid wildcard domains without matching unrelated suffixes`() {
        val engine = ScopeAuthorizationEngine(dnsResolver = publicDns)
        assertTrue(engine.matchesScopePattern("api.example.com", "*.example.com"))
        assertTrue(engine.matchesScopePattern("portal.example.org", "portal.example.org"))
        assertFalse(engine.matchesScopePattern("badexample.com", "*.example.com"))
        assertFalse(engine.matchesScopePattern("evil.com", "*"))
        assertFalse(engine.matchesScopePattern("evil.com", "*.com"))
    }

    @Test
    fun `blocks SSRF private, loopback, metadata IPs and private DNS rebinding`() {
        val engine = ScopeAuthorizationEngine(dnsResolver = publicDns)
        val prog = sampleProgram(humanApproved = true)

        val targets = listOf(
            "http://127.0.0.1/admin",
            "http://localhost:8080/health",
            "http://169.254.169.254/latest/meta-data/",
            "http://10.0.0.5/",
            "http://172.16.4.2/",
            "http://192.168.1.10/",
            "https://rebind.example.com/api"
        )
        targets.forEach { url ->
            val decision = engine.evaluateAuthorization(url, prog, TestingTechnique.PASSIVE_HEADERS, isEmergencyStopped = false)
            assertTrue("Expected SSRF denial for $url", decision is AuthorizationDecision.Denied)
            assertEquals(DenialReason.SSRF_PRIVATE_OR_LOOPBACK_HOST, (decision as AuthorizationDecision.Denied).reason)
        }
    }

    @Test
    fun `enforces out-of-scope blocking and redirect host validation`() {
        val engine = ScopeAuthorizationEngine(dnsResolver = publicDns)
        val prog = sampleProgram()

        val excluded = engine.evaluateAuthorization(
            "https://admin.example.com/login",
            prog,
            TestingTechnique.PASSIVE_HEADERS,
            isEmergencyStopped = false
        )
        assertEquals(DenialReason.EXCLUDED_BY_OUT_OF_SCOPE, (excluded as AuthorizationDecision.Denied).reason)

        val redirectOut = engine.validateRedirect(
            originalUrl = "https://api.example.com/callback",
            redirectLocation = "https://attacker.com/steal",
            program = prog,
            technique = TestingTechnique.PASSIVE_HEADERS,
            isEmergencyStopped = false
        )
        assertEquals(DenialReason.NOT_IN_SCOPE, (redirectOut as AuthorizationDecision.Denied).reason)
    }

    @Test
    fun `requires human approval for active probes and blocks prohibited techniques`() {
        val engine = ScopeAuthorizationEngine(dnsResolver = publicDns)
        val unapprovedProg = sampleProgram(humanApproved = false)

        val passiveOk = engine.evaluateAuthorization(
            "https://api.example.com/v1/status",
            unapprovedProg,
            TestingTechnique.PASSIVE_HEADERS,
            isEmergencyStopped = false
        )
        assertTrue(passiveOk is AuthorizationDecision.Authorized)

        val activeBlocked = engine.evaluateAuthorization(
            "https://api.example.com/v1/status",
            unapprovedProg,
            TestingTechnique.ACTIVE_PROBE,
            isEmergencyStopped = false
        )
        assertEquals(DenialReason.HUMAN_APPROVAL_REQUIRED, (activeBlocked as AuthorizationDecision.Denied).reason)

        val dosBlocked = engine.evaluateAuthorization(
            "https://api.example.com/v1/status",
            sampleProgram(humanApproved = true),
            TestingTechnique.DOS,
            isEmergencyStopped = false
        )
        assertEquals(DenialReason.PROHIBITED_TECHNIQUE, (dosBlocked as AuthorizationDecision.Denied).reason)
    }

    @Test
    fun `emergency stop and sliding window rate limiter enforce limits`() {
        var fakeNow = 1_000_000L
        val limiter = SlidingWindowRateLimiter { fakeNow }
        val engine = ScopeAuthorizationEngine(rateLimiter = limiter, dnsResolver = publicDns)
        val prog = sampleProgram(rpm = 2L)

        val stopped = engine.evaluateAuthorization(
            "https://api.example.com/a",
            prog,
            TestingTechnique.PASSIVE_HEADERS,
            isEmergencyStopped = true,
            consumeRateQuota = true
        )
        assertEquals(DenialReason.EMERGENCY_STOP_ACTIVE, (stopped as AuthorizationDecision.Denied).reason)

        assertTrue(
            engine.evaluateAuthorization("https://api.example.com/1", prog, TestingTechnique.PASSIVE_HEADERS, false, true)
                is AuthorizationDecision.Authorized
        )
        assertTrue(
            engine.evaluateAuthorization("https://api.example.com/2", prog, TestingTechnique.PASSIVE_HEADERS, false, true)
                is AuthorizationDecision.Authorized
        )
        val third = engine.evaluateAuthorization("https://api.example.com/3", prog, TestingTechnique.PASSIVE_HEADERS, false, true)
        assertEquals(DenialReason.RATE_LIMIT_EXCEEDED, (third as AuthorizationDecision.Denied).reason)

        // Advance clock past 60s window
        fakeNow += 61_000L
        assertTrue(
            engine.evaluateAuthorization("https://api.example.com/4", prog, TestingTechnique.PASSIVE_HEADERS, false, true)
                is AuthorizationDecision.Authorized
        )
    }
}
