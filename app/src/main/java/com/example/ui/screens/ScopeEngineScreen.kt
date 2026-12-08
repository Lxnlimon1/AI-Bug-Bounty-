package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ResearchProgram
import com.example.domain.model.ScanJob
import com.example.domain.model.ScanJobStatus
import com.example.domain.scanner.ReconSummary
import com.example.domain.scope.AuthorizationDecision
import com.example.domain.scope.TestingTechnique
import com.example.ui.ScanConsoleUiState
import com.example.ui.ScopeCheckUiState

@Composable
fun ScopeEngineScreen(
    programs: List<ResearchProgram>,
    scanJobs: List<ScanJob>,
    uiState: ScopeCheckUiState,
    scanConsoleState: ScanConsoleUiState,
    isEmergencyStopped: Boolean,
    onTargetUrlChange: (String) -> Unit,
    onRedirectUrlChange: (String) -> Unit,
    onSelectProgram: (String) -> Unit,
    onSelectTechnique: (TestingTechnique) -> Unit,
    onEvaluateScope: () -> Unit,
    onRunPassiveScan: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val activeProgramId = uiState.selectedProgramId.ifBlank { programs.firstOrNull()?.id.orEmpty() }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            listOf("Safe Scanner", "Scope Guard", "Scan History").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                    modifier = Modifier.testTag("scope_tab_$idx")
                ) {
                    Text(label)
                }
            }
        }

        when (selectedTab) {
            0 -> SafeScannerTab(
                programs = programs,
                activeProgramId = activeProgramId,
                targetUrlInput = uiState.targetUrlInput,
                scanConsoleState = scanConsoleState,
                isEmergencyStopped = isEmergencyStopped,
                onSelectProgram = onSelectProgram,
                onTargetUrlChange = onTargetUrlChange,
                onRunPassiveScan = onRunPassiveScan
            )
            1 -> ScopeGuardTab(
                programs = programs,
                activeProgramId = activeProgramId,
                uiState = uiState,
                onSelectProgram = onSelectProgram,
                onSelectTechnique = onSelectTechnique,
                onTargetUrlChange = onTargetUrlChange,
                onRedirectUrlChange = onRedirectUrlChange,
                onEvaluateScope = onEvaluateScope
            )
            2 -> ScanHistoryTab(scanJobs = scanJobs)
        }
    }
}

@Composable
private fun SafeScannerTab(
    programs: List<ResearchProgram>,
    activeProgramId: String,
    targetUrlInput: String,
    scanConsoleState: ScanConsoleUiState,
    isEmergencyStopped: Boolean,
    onSelectProgram: (String) -> Unit,
    onTargetUrlChange: (String) -> Unit,
    onRunPassiveScan: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("safe_scanner_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Safe Passive Scanner & Recon",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Runs scope-checked non-destructive HTTP/TLS/CORS/cookie/security.txt/robots.txt checks. Never follows out-of-scope redirects.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                programs.forEach { prog ->
                    FilterChip(
                        selected = prog.id == activeProgramId,
                        onClick = { onSelectProgram(prog.id) },
                        label = { Text(prog.name) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = targetUrlInput,
                onValueChange = onTargetUrlChange,
                label = { Text("Authorized Target URL") },
                placeholder = { Text("https://demo.owasp-juice.shop") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scanner_target_input")
            )
        }

        item {
            Button(
                onClick = onRunPassiveScan,
                enabled = !scanConsoleState.isScanning && !isEmergencyStopped && programs.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_passive_scan_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (scanConsoleState.isScanning) {
                    CircularProgressIndicator()
                    Text(" Running Passive Inspection...")
                } else {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text(" Run Safe Passive Inspection")
                }
            }
        }

        scanConsoleState.blockedReason?.let { blocked ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(
                        text = "Blocked: $blocked",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        scanConsoleState.lastSummary?.let { summary ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        scanConsoleState.lastRecon?.let { recon ->
            item {
                ReconSummaryCard(recon = recon)
            }
        }
    }
}

@Composable
private fun ReconSummaryCard(recon: ReconSummary) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recon_summary_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Recon Intelligence Surface",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Target: ${recon.normalizedTargetUrl}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = "HTTP Status: ${recon.httpStatus} | TLS: ${recon.tlsVersion}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Cipher: ${recon.cipherSuite}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "security.txt present: ${recon.securityTxtPresent}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (recon.detectedTech.isNotEmpty()) {
                Text(
                    text = "Tech Signals: ${recon.detectedTech.joinToString(" • ")}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (recon.robotsEndpoints.isNotEmpty()) {
                Text(
                    text = "robots.txt Paths: ${recon.robotsEndpoints.joinToString(", ")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            recon.redirectBlockedReason?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun ScopeGuardTab(
    programs: List<ResearchProgram>,
    activeProgramId: String,
    uiState: ScopeCheckUiState,
    onSelectProgram: (String) -> Unit,
    onSelectTechnique: (TestingTechnique) -> Unit,
    onTargetUrlChange: (String) -> Unit,
    onRedirectUrlChange: (String) -> Unit,
    onEvaluateScope: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("scope_engine_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Strict Scope & SSRF Engine",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Every target URL, redirect, private IP, technique, and human approval gate is verified before any request runs.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Text(
                text = "1. Select Authorized Program",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                programs.forEach { prog ->
                    FilterChip(
                        selected = prog.id == activeProgramId,
                        onClick = { onSelectProgram(prog.id) },
                        label = { Text(prog.name) }
                    )
                }
            }
        }

        item {
            Text(
                text = "2. Select Technique",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TestingTechnique.PASSIVE_HEADERS,
                    TestingTechnique.PASSIVE_TLS,
                    TestingTechnique.API_AUTH_REVIEW,
                    TestingTechnique.ACTIVE_PROBE,
                    TestingTechnique.DOS
                ).forEach { technique ->
                    FilterChip(
                        selected = uiState.selectedTechnique == technique,
                        onClick = { onSelectTechnique(technique) },
                        label = { Text(technique.name) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = uiState.targetUrlInput,
                onValueChange = onTargetUrlChange,
                label = { Text("Target URL to Verify") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scope_target_input")
            )
        }

        item {
            OutlinedTextField(
                value = uiState.redirectUrlInput,
                onValueChange = onRedirectUrlChange,
                label = { Text("Optional Redirect Location Header") },
                placeholder = { Text("https://169.254.169.254/latest/meta-data") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scope_redirect_input")
            )
        }

        item {
            OutlinedButton(
                onClick = onEvaluateScope,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_scope_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(imageVector = Icons.Filled.Radar, contentDescription = null)
                Text(" Run Scope & SSRF Verification")
            }
        }

        uiState.lastDecision?.let { decision ->
            item {
                DecisionResultCard(title = "Primary Target Decision", decision = decision)
            }
        }

        uiState.redirectDecision?.let { redirectDecision ->
            item {
                DecisionResultCard(title = "Redirect Destination Decision", decision = redirectDecision)
            }
        }
    }
}

@Composable
private fun ScanHistoryTab(scanJobs: List<ScanJob>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("scan_history_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Scan Execution History",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (scanJobs.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "No passive scans executed yet.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(scanJobs, key = { it.id }) { job ->
                val badgeColor = when (job.statusEnum()) {
                    ScanJobStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                    ScanJobStatus.RUNNING -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.error
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${job.modeEnum().displayName} • ${job.findingsDetected} obs",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = job.statusEnum().displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = job.targetUrl,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = job.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DecisionResultCard(
    title: String,
    decision: AuthorizationDecision
) {
    val isAllowed = decision is AuthorizationDecision.Authorized
    val containerColor = if (isAllowed) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (isAllowed) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scope_decision_card"),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isAllowed) Icons.Filled.CheckCircle else Icons.Filled.Block,
                    contentDescription = title,
                    tint = contentColor
                )
                Text(
                    text = "$title: ${if (isAllowed) "AUTHORIZED" else "BLOCKED"}",
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor
                )
            }

            when (decision) {
                is AuthorizationDecision.Authorized -> {
                    Text(
                        text = "Normalized: ${decision.target.normalizedUrl}",
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor
                    )
                    Text(
                        text = "Matched rule: ${decision.matchedPattern} | Remaining RPM quota: ${decision.remainingMinuteQuota}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor
                    )
                }
                is AuthorizationDecision.Denied -> {
                    Text(
                        text = "Rule: ${decision.reason.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor
                    )
                    Text(
                        text = decision.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor
                    )
                }
            }
        }
    }
}
