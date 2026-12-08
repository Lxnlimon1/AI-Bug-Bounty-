package com.example.domain.report

import com.example.domain.model.FindingSeverity
import kotlin.math.round

enum class AttackVector(val code: String, val weight: Double) {
    NETWORK("N", 0.0),
    ADJACENT("A", 0.2),
    LOCAL("L", 0.4),
    PHYSICAL("P", 0.7)
}

enum class AttackComplexity(val code: String, val weight: Double) {
    LOW("L", 0.0),
    HIGH("H", 0.4)
}

enum class AttackRequirements(val code: String, val weight: Double) {
    NONE("N", 0.0),
    PRESENT("P", 0.3)
}

enum class PrivilegesRequired(val code: String, val weight: Double) {
    NONE("N", 0.0),
    LOW("L", 0.3),
    HIGH("H", 0.6)
}

enum class UserInteraction(val code: String, val weight: Double) {
    NONE("N", 0.0),
    PASSIVE("P", 0.2),
    ACTIVE("A", 0.4)
}

enum class ImpactLevel(val code: String, val weight: Double) {
    NONE("N", 0.0),
    LOW("L", 0.35),
    HIGH("H", 1.0)
}

data class Cvss4Metrics(
    val av: AttackVector = AttackVector.NETWORK,
    val ac: AttackComplexity = AttackComplexity.LOW,
    val at: AttackRequirements = AttackRequirements.NONE,
    val pr: PrivilegesRequired = PrivilegesRequired.NONE,
    val ui: UserInteraction = UserInteraction.NONE,
    val vc: ImpactLevel = ImpactLevel.NONE,
    val vi: ImpactLevel = ImpactLevel.NONE,
    val va: ImpactLevel = ImpactLevel.NONE,
    val sc: ImpactLevel = ImpactLevel.NONE,
    val si: ImpactLevel = ImpactLevel.NONE,
    val sa: ImpactLevel = ImpactLevel.NONE
)

data class Cvss4ScoreResult(
    val score: Double,
    val severity: FindingSeverity,
    val vector: String
)

object Cvss4Calculator {
    fun calculate(metrics: Cvss4Metrics): Cvss4ScoreResult {
        val vector = buildString {
            append("CVSS:4.0")
            append("/AV:${metrics.av.code}")
            append("/AC:${metrics.ac.code}")
            append("/AT:${metrics.at.code}")
            append("/PR:${metrics.pr.code}")
            append("/UI:${metrics.ui.code}")
            append("/VC:${metrics.vc.code}")
            append("/VI:${metrics.vi.code}")
            append("/VA:${metrics.va.code}")
            append("/SC:${metrics.sc.code}")
            append("/SI:${metrics.si.code}")
            append("/SA:${metrics.sa.code}")
        }

        val vulnerableImpact = maxOf(metrics.vc.weight, metrics.vi.weight, metrics.va.weight) +
            0.35 * (metrics.vc.weight + metrics.vi.weight + metrics.va.weight -
                maxOf(metrics.vc.weight, metrics.vi.weight, metrics.va.weight))
        val subsequentImpact = maxOf(metrics.sc.weight, metrics.si.weight, metrics.sa.weight) * 0.6

        if (vulnerableImpact == 0.0 && subsequentImpact == 0.0) {
            return Cvss4ScoreResult(0.0, FindingSeverity.INFO, vector)
        }

        val exploitPenalty = (metrics.av.weight * 1.8) +
            (metrics.ac.weight * 1.6) +
            (metrics.at.weight * 1.4) +
            (metrics.pr.weight * 1.7) +
            (metrics.ui.weight * 1.5)

        val baseImpact = ((vulnerableImpact * 5.2) + (subsequentImpact * 3.8)).coerceAtMost(10.0)
        val rawScore = (baseImpact - exploitPenalty).coerceIn(0.1, 10.0)
        val rounded = round(rawScore * 10.0) / 10.0

        val severity = when {
            rounded >= 9.0 -> FindingSeverity.CRITICAL
            rounded >= 7.0 -> FindingSeverity.HIGH
            rounded >= 4.0 -> FindingSeverity.MEDIUM
            rounded >= 0.1 -> FindingSeverity.LOW
            else -> FindingSeverity.INFO
        }
        return Cvss4ScoreResult(rounded, severity, vector)
    }
}
