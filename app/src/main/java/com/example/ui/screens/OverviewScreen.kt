package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.PhaseStatus
import com.example.domain.model.PlatformRoadmap
import com.example.domain.model.ResearchProgram
import com.example.domain.model.RoadmapPhase
import com.example.domain.model.ScanJob
import com.example.domain.model.ScanJobStatus
import com.example.domain.model.VerificationStatus
import com.example.domain.model.VulnerabilityFinding
import com.example.ui.DataUiState

@Composable
fun OverviewScreen(
    programsState: DataUiState<List<ResearchProgram>>,
    findingsState: DataUiState<List<VulnerabilityFinding>>,
    scanJobsState: DataUiState<List<ScanJob>>,
    auditState: DataUiState<List<AuditLogEntry>>,
    isEmergencyStopped: Boolean,
    onToggleEmergencyStop: () -> Unit,
    onNavigateScope: () -> Unit,
    onNavigateFindings: () -> Unit,
    onNavigateAi: () -> Unit
) {
    val programs = (programsState as? DataUiState.Success)?.data.orEmpty()
    val findings = (findingsState as? DataUiState.Success)?.data.orEmpty()
    val scanJobs = (scanJobsState as? DataUiState.Success)?.data.orEmpty()
    val audits = (auditState as? DataUiState.Success)?.data.orEmpty()

    val authorizedAssetsCount = programs.sumOf { it.inScopeDomains.size }
    val approvedProgramsCount = programs.count { it.humanApproved }
    val scansCompleted = scanJobs.count { it.statusEnum() == ScanJobStatus.COMPLETED }
    val confirmedCount = findings.count { it.statusEnum() == VerificationStatus.CONFIRMED }
    val falsePositiveCount = findings.count { it.statusEnum() == VerificationStatus.FALSE_POSITIVE }
    val highCriticalCount = findings.count { it.severity == "CRITICAL" || it.severity == "HIGH" }
    val awaitingReviewCount = findings.count { !it.humanApprovedForExport }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("overview_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            EmergencyControlCard(
                isEmergencyStopped = isEmergencyStopped,
                onToggle = onToggleEmergencyStop
            )
        }

        item {
            Text(
                text = "Research Telemetry",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Security,
                        label = "Programs",
                        value = programs.size.toString(),
                        subtext = "$approvedProgramsCount active-approved"
                    )
                    MetricTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.GppGood,
                        label = "Authorized Rules",
                        value = authorizedAssetsCount.toString(),
                        subtext = "Passive default"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Radar,
                        label = "Scans Completed",
                        value = scansCompleted.toString(),
                        subtext = "${scanJobs.size} total scan jobs"
                    )
                    MetricTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.BugReport,
                        label = "Confirmed / High+",
                        value = "$confirmedCount / $highCriticalCount",
                        subtext = "${findings.size} total • $falsePositiveCount FP"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Description,
                        label = "Awaiting Review",
                        value = awaitingReviewCount.toString(),
                        subtext = "Human export gate"
                    )
                    MetricTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.VerifiedUser,
                        label = "Audit Events",
                        value = audits.size.toString(),
                        subtext = "Immutable trail"
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNavigateScope,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_scope_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Scan & Scope")
                }
                Button(
                    onClick = onNavigateFindings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_findings_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Reports")
                }
                OutlinedButton(
                    onClick = onNavigateAi,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_ai_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("AI Brain")
                }
            }
        }

        item {
            Text(
                text = "Platform Architecture Phases (1–10)",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(PlatformRoadmap.phases, key = { it.number }) { phase ->
            PhaseRoadmapCard(phase = phase)
        }
    }
}

@Composable
private fun EmergencyControlCard(
    isEmergencyStopped: Boolean,
    onToggle: () -> Unit
) {
    val containerColor = if (isEmergencyStopped) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (isEmergencyStopped) Icons.Filled.Warning else Icons.Filled.GppGood,
                    contentDescription = "Engine Status",
                    tint = if (isEmergencyStopped) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEmergencyStopped) "ALL OPERATIONS HALTED" else "Authorization Guard Active",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isEmergencyStopped) {
                            "Emergency Stop engaged. Zero outbound target checks permitted."
                        } else {
                            "Default passive mode. Active probes blocked without human approval."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = onToggle,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("emergency_stop_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isEmergencyStopped) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    contentColor = if (isEmergencyStopped) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.StopCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isEmergencyStopped) " Resume Passive Engine" else " EMERGENCY STOP",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    subtext: String
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun PhaseRoadmapCard(phase: RoadmapPhase) {
    val (statusText, statusColor, statusIcon) = when (phase.status) {
        PhaseStatus.COMPLETED -> Triple("READY", MaterialTheme.colorScheme.primary, Icons.Filled.CheckCircle)
        PhaseStatus.IN_PROGRESS -> Triple("ACTIVE", MaterialTheme.colorScheme.secondary, Icons.Filled.PendingActions)
        PhaseStatus.PLANNED -> Triple("NEXT", MaterialTheme.colorScheme.onSurfaceVariant, Icons.Filled.PendingActions)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${phase.number}",
                    style = MaterialTheme.typography.labelLarge,
                    color = statusColor
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = phase.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = phase.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
            }
        }
    }
}
