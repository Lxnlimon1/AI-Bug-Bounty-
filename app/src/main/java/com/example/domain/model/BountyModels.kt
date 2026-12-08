package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class ProgramPlatform(val displayName: String) {
    HACKERONE("HackerOne"),
    BUGCROWD("Bugcrowd"),
    INTIGRITI("Intigriti"),
    YESWEHACK("YesWeHack"),
    DIRECT_VDP("Direct VDP"),
    SAFE_LAB("Safe Lab");

    companion object {
        fun fromRaw(raw: String): ProgramPlatform =
            entries.firstOrNull { it.name == raw } ?: DIRECT_VDP
    }
}

enum class RewardType(val displayName: String) {
    PAID_BOUNTY("Paid Bounty"),
    VDP_NO_BOUNTY("VDP (No Cash)"),
    DISCRETIONARY("Discretionary");

    companion object {
        fun fromRaw(raw: String): RewardType =
            entries.firstOrNull { it.name == raw } ?: VDP_NO_BOUNTY
    }
}

enum class FindingSeverity(val displayName: String) {
    CRITICAL("Critical"),
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low"),
    INFO("Info");

    companion object {
        fun fromRaw(raw: String): FindingSeverity =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

enum class VerificationStatus(val displayName: String) {
    CONFIRMED("Confirmed"),
    LIKELY("Likely"),
    UNVERIFIED("Unverified"),
    FALSE_POSITIVE("False Positive"),
    DUPLICATE("Duplicate"),
    OUT_OF_SCOPE("Out of Scope"),
    MANUAL_REVIEW_REQUIRED("Manual Review Required");

    companion object {
        fun fromRaw(raw: String): VerificationStatus =
            entries.firstOrNull { it.name == raw } ?: UNVERIFIED
    }
}

enum class ScanMode(val displayName: String) {
    PASSIVE("Passive"),
    SAFE_LAB("Safe Lab");

    companion object {
        fun fromRaw(raw: String): ScanMode =
            entries.firstOrNull { it.name == raw } ?: PASSIVE
    }
}

enum class ScanJobStatus(val displayName: String) {
    RUNNING("Running"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    BLOCKED("Blocked"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String): ScanJobStatus =
            entries.firstOrNull { it.name == raw } ?: FAILED
    }
}

enum class AuditOutcome(val displayName: String) {
    ALLOWED("Allowed"),
    BLOCKED("Blocked"),
    STOPPED("Stopped"),
    INFO("Info"),
    ERROR("Error");

    companion object {
        fun fromRaw(raw: String): AuditOutcome =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

@Keep
@IgnoreExtraProperties
data class ResearchProgram(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val platform: String = ProgramPlatform.DIRECT_VDP.name,
    val rewardType: String = RewardType.VDP_NO_BOUNTY.name,
    val policyUrl: String = "",
    val inScopeDomains: List<String> = emptyList(),
    val outOfScopeDomains: List<String> = emptyList(),
    val permittedTechniques: List<String> = listOf("PASSIVE_HEADERS", "PASSIVE_TLS", "PASSIVE_CONFIG"),
    val prohibitedTechniques: List<String> = listOf("DOS", "DESTRUCTIVE", "CREDENTIAL_STUFFING", "PHISHING"),
    val maxRequestsPerMinute: Long = 20L,
    val favorite: Boolean = false,
    val humanApproved: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun platformEnum(): ProgramPlatform = ProgramPlatform.fromRaw(platform)
    fun rewardEnum(): RewardType = RewardType.fromRaw(rewardType)

    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "name" to name.trim().take(120),
        "platform" to platformEnum().name,
        "rewardType" to rewardEnum().name,
        "policyUrl" to policyUrl.trim().take(500),
        "inScopeDomains" to inScopeDomains.map { it.trim() }.filter { it.isNotEmpty() }.take(50),
        "outOfScopeDomains" to outOfScopeDomains.map { it.trim() }.filter { it.isNotEmpty() }.take(50),
        "permittedTechniques" to permittedTechniques.map { it.trim() }.filter { it.isNotEmpty() }.take(20),
        "prohibitedTechniques" to prohibitedTechniques.map { it.trim() }.filter { it.isNotEmpty() }.take(20),
        "maxRequestsPerMinute" to maxRequestsPerMinute.coerceIn(1L, 120L),
        "favorite" to favorite,
        "humanApproved" to humanApproved,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class VulnerabilityFinding(
    @DocumentId val id: String = "",
    val userId: String = "",
    val programId: String = "",
    val title: String = "",
    val affectedAsset: String = "",
    val category: String = "",
    val severity: String = FindingSeverity.INFO.name,
    val verificationStatus: String = VerificationStatus.UNVERIFIED.name,
    val cvssScore: Double = 0.0,
    val cvssVector: String = "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:N/VC:N/VI:N/VA:N/SC:N/SI:N/SA:N",
    val summary: String = "",
    val preconditions: String = "",
    val reproductionSteps: String = "",
    val safePoc: String = "",
    val actualResult: String = "",
    val expectedResult: String = "",
    val impact: String = "",
    val evidence: String = "",
    val remediation: String = "",
    val aiReviewNote: String = "",
    val humanApprovedForExport: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun severityEnum(): FindingSeverity = FindingSeverity.fromRaw(severity)
    fun statusEnum(): VerificationStatus = VerificationStatus.fromRaw(verificationStatus)
    fun damagePercent(): Int = (cvssScore.coerceIn(0.0, 10.0) * 10.0).toInt().coerceIn(0, 100)

    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "programId" to programId.trim(),
        "title" to title.trim().take(160).padEnd(3, '_'),
        "affectedAsset" to affectedAsset.trim().take(300).ifEmpty { "unknown" },
        "category" to category.trim().take(80).ifEmpty { "Security Misconfiguration" },
        "severity" to severityEnum().name,
        "verificationStatus" to statusEnum().name,
        "cvssScore" to cvssScore.coerceIn(0.0, 10.0),
        "cvssVector" to cvssVector.trim().take(160),
        "summary" to summary.trim().take(4000),
        "preconditions" to preconditions.trim().take(2000),
        "reproductionSteps" to reproductionSteps.trim().take(4000),
        "safePoc" to safePoc.trim().take(4000),
        "actualResult" to actualResult.trim().take(2000),
        "expectedResult" to expectedResult.trim().take(2000),
        "impact" to impact.trim().take(4000),
        "evidence" to evidence.trim().take(4000),
        "remediation" to remediation.trim().take(4000),
        "aiReviewNote" to aiReviewNote.trim().take(2000),
        "humanApprovedForExport" to humanApprovedForExport,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ScanJob(
    @DocumentId val id: String = "",
    val userId: String = "",
    val programId: String = "",
    val targetUrl: String = "",
    val mode: String = ScanMode.PASSIVE.name,
    val status: String = ScanJobStatus.RUNNING.name,
    val findingsDetected: Long = 0L,
    val summary: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun modeEnum(): ScanMode = ScanMode.fromRaw(mode)
    fun statusEnum(): ScanJobStatus = ScanJobStatus.fromRaw(status)

    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "programId" to programId.trim(),
        "targetUrl" to targetUrl.trim().take(300).ifEmpty { "unknown" },
        "mode" to modeEnum().name,
        "status" to statusEnum().name,
        "findingsDetected" to findingsDetected.coerceIn(0L, 500L),
        "summary" to summary.trim().take(2000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val target: String = "",
    val outcome: String = AuditOutcome.INFO.name,
    val details: String = "",
    val createdAt: Timestamp? = null
) {
    fun outcomeEnum(): AuditOutcome = AuditOutcome.fromRaw(outcome)

    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "action" to action.trim().take(100),
        "target" to target.trim().take(300),
        "outcome" to outcomeEnum().name,
        "details" to details.trim().take(1000),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

enum class PhaseStatus {
    COMPLETED,
    IN_PROGRESS,
    PLANNED
}

data class RoadmapPhase(
    val number: Int,
    val title: String,
    val summary: String,
    val status: PhaseStatus
)

object PlatformRoadmap {
    val phases: List<RoadmapPhase> = listOf(
        RoadmapPhase(1, "Project Setup & Architecture", "Kotlin/Compose MVVM, Firebase Auth, App Check, Firestore rules, Scope & AI foundations", PhaseStatus.COMPLETED),
        RoadmapPhase(2, "Mobile Dashboard & Auth", "Google Sign-In gate, adaptive phone/tablet navigation, Emergency Stop, Audit trail", PhaseStatus.COMPLETED),
        RoadmapPhase(3, "Program Discovery & Policy Parser", "Live public directory feed, bounty vs VDP filters, AI & rule-based policy parser", PhaseStatus.COMPLETED),
        RoadmapPhase(4, "Scope & Authorization Engine", "Allowlist, SSRF IP blocking, DNS check, redirect validation, rate limiter", PhaseStatus.COMPLETED),
        RoadmapPhase(5, "Safe Scanning & Recon Engine", "Passive HTTP/TLS/CORS/cookie/security.txt inspector & Safe Lab mode", PhaseStatus.COMPLETED),
        RoadmapPhase(6, "Multi-AI Provider Integration", "Gemini (Firebase AI Logic), Claude/GPT key vault, rule-based fallback", PhaseStatus.COMPLETED),
        RoadmapPhase(7, "Vulnerability Analysis & Verification", "7-stage verification pipeline, CVSS 4.0 scoring, duplicate & cross-review detection", PhaseStatus.COMPLETED),
        RoadmapPhase(8, "Report Generator & QC", "9-point quality control gate, human approval, Markdown/HTML export & share", PhaseStatus.COMPLETED),
        RoadmapPhase(9, "GitHub Actions Integration", "Private repo CI workflow, unit & rules tests, scope-gated safety rules", PhaseStatus.COMPLETED),
        RoadmapPhase(10, "Security Testing & Docs", "Hardening verification, local lab Docker setup & beginner Android docs", PhaseStatus.COMPLETED)
    )
}
