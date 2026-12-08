package com.example

import com.example.domain.model.AuditLogEntry
import com.example.domain.model.AuditOutcome
import com.example.domain.model.FindingSeverity
import com.example.domain.model.PlatformRoadmap
import com.example.domain.model.ProgramPlatform
import com.example.domain.model.ResearchProgram
import com.example.domain.model.RewardType
import com.example.domain.model.VerificationStatus
import com.example.domain.model.VulnerabilityFinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleRobolectricTest {

    @Test
    fun `program model serialization omits document id and clamps rate limits`() {
        val program = ResearchProgram(
            id = "doc_123",
            userId = "uid_abc",
            name = "  Example Corp  ",
            platform = ProgramPlatform.HACKERONE.name,
            rewardType = RewardType.PAID_BOUNTY.name,
            inScopeDomains = listOf(" *.example.com ", ""),
            maxRequestsPerMinute = 500L
        )
        val map = program.toCreateMap("uid_abc")
        assertFalse(map.containsKey("id"))
        assertEquals("Example Corp", map["name"])
        assertEquals(120L, map["maxRequestsPerMinute"])
        assertEquals(listOf("*.example.com"), map["inScopeDomains"])
    }

    @Test
    fun `finding and audit models clamp cvss and safely handle unknown enums`() {
        val finding = VulnerabilityFinding(
            id = "find_1",
            programId = "prog_1",
            title = "IDOR on Order Endpoint",
            affectedAsset = "https://api.example.com/orders/123",
            category = "IDOR",
            severity = "UNKNOWN_SEV",
            verificationStatus = "UNKNOWN_STATUS",
            cvssScore = 15.0
        )
        assertEquals(FindingSeverity.INFO, finding.severityEnum())
        assertEquals(VerificationStatus.UNVERIFIED, finding.statusEnum())
        val map = finding.toCreateMap("uid_abc")
        assertFalse(map.containsKey("id"))
        assertEquals(10.0, map["cvssScore"])

        val audit = AuditLogEntry(
            action = "SCOPE_CHECK",
            target = "https://api.example.com",
            outcome = AuditOutcome.ALLOWED.name,
            details = "Matched *.example.com"
        )
        val auditMap = audit.toCreateMap("uid_abc")
        assertFalse(auditMap.containsKey("id"))
        assertEquals("ALLOWED", auditMap["outcome"])
        assertTrue(PlatformRoadmap.phases.size == 10)
    }
}
