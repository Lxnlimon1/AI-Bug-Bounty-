package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.analysis.PipelineStageReport
import com.example.domain.model.ResearchProgram
import com.example.domain.model.VerificationStatus
import com.example.domain.model.VulnerabilityFinding
import com.example.domain.report.Cvss4Metrics
import com.example.domain.report.ReportQualityResult
import com.example.ui.i18n.BugExplanationResolver
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg

@Composable
fun FindingsReportsScreen(
    programs: List<ResearchProgram>,
    findings: List<VulnerabilityFinding>,
    onCreateManualFinding: (
        programId: String,
        title: String,
        affectedAsset: String,
        category: String,
        summary: String,
        reproductionSteps: String,
        safePoc: String,
        actualResult: String,
        expectedResult: String,
        impact: String,
        evidence: String,
        remediation: String
    ) -> Unit,
    onRunSevenStageAndCrossReview: (VulnerabilityFinding, ResearchProgram?, List<VulnerabilityFinding>) -> Unit,
    onApplyCvss4: (VulnerabilityFinding, Cvss4Metrics) -> Unit,
    onToggleExportApproval: (VulnerabilityFinding, Boolean, ResearchProgram?, List<VulnerabilityFinding>) -> Unit,
    onDeleteFinding: (VulnerabilityFinding) -> Unit,
    onEvaluateSevenStage: (VulnerabilityFinding, ResearchProgram?, List<VulnerabilityFinding>) -> PipelineStageReport,
    onCheckQuality: (VulnerabilityFinding, ResearchProgram?, List<VulnerabilityFinding>) -> ReportQualityResult,
    onGenerateMarkdown: (VulnerabilityFinding, ResearchProgram?) -> String,
    onGenerateHtml: (VulnerabilityFinding, ResearchProgram?) -> String
) {
    var statusFilter by remember { mutableStateOf<VerificationStatus?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedFindingId by remember { mutableStateOf<String?>(null) }
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current

    val filtered = if (statusFilter == null) {
        findings.sortedByDescending { it.damagePercent() }
    } else {
        findings.filter { it.statusEnum() == statusFilter }.sortedByDescending { it.damagePercent() }
    }

    val selectedFinding = findings.firstOrNull { it.id == selectedFindingId }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("findings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.findingsHeader,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = strings.findingsSubheader,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    enabled = programs.isNotEmpty(),
                    modifier = Modifier.testTag("add_finding_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberEmerald,
                        contentColor = ObsidianBg
                    )
                ) {
                    Icon(Icons.Filled.Add, contentDescription = strings.addFindingBtn)
                    Text(" ${strings.addFindingBtn}")
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("${strings.allFilterLabel} (${findings.size})") }
                )
                VerificationStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st.displayName) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = CarbonSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CarbonBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.emptyFindingsText,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { finding ->
                val explanation = remember(finding.id, finding.title, finding.category, finding.actualResult, activeLang) {
                    BugExplanationResolver.resolve(finding, activeLang)
                }
                val damagePct = finding.damagePercent()
                val sevColor = when {
                    damagePct >= 70 -> CrimsonAlert
                    damagePct >= 40 -> AmberWarning
                    damagePct >= 20 -> ElectricCyan
                    else -> CyberEmerald
                }
                Surface(
                    color = CarbonSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, sevColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finding_card_${finding.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DamageGaugeRing(
                                percent = damagePct,
                                color = sevColor,
                                size = 62.dp,
                                subtitle = strings.damageSuffix
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = explanation.localizedTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = finding.affectedAsset,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                            }
                            IconButton(onClick = { onDeleteFinding(finding) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete Finding",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill("${finding.severityEnum().displayName} (${finding.cvssScore})", sevColor)
                            StatusPill(finding.statusEnum().displayName, CyberEmerald)
                            if (finding.humanApprovedForExport) {
                                StatusPill("Export Approved", ElectricCyan)
                            }
                        }

                        Surface(
                            color = ObsidianBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = strings.whyHappenedLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberWarning
                                )
                                Text(
                                    text = explanation.whyItHappened,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Surface(
                            color = ObsidianBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.38f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = strings.howToFixLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberEmerald
                                )
                                Text(
                                    text = explanation.howToFixSteps,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { selectedFindingId = finding.id },
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_finding_workspace_${finding.id}")
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = ElectricCyan)
                            Text(" ${strings.openWorkspaceBtn}", color = ElectricCyan)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog && programs.isNotEmpty()) {
        CreateFindingDialog(
            programs = programs,
            onDismiss = { showCreateDialog = false },
            onSave = { pid, title, asset, cat, summary, steps, poc, actual, expected, impact, evidence, rem ->
                onCreateManualFinding(pid, title, asset, cat, summary, steps, poc, actual, expected, impact, evidence, rem)
                showCreateDialog = false
            }
        )
    }

    selectedFinding?.let { finding ->
        val program = programs.firstOrNull { it.id == finding.programId }
        val stageReport = onEvaluateSevenStage(finding, program, findings)
        val qualityResult = onCheckQuality(finding, program, findings)

        FindingWorkspaceDialog(
            finding = finding,
            program = program,
            stageReport = stageReport,
            qualityResult = qualityResult,
            onDismiss = { selectedFindingId = null },
            onRunCrossReview = { onRunSevenStageAndCrossReview(finding, program, findings) },
            onApplyCvss4 = { metrics -> onApplyCvss4(finding, metrics) },
            onToggleExportApproval = { approved -> onToggleExportApproval(finding, approved, program, findings) },
            onGenerateMarkdown = { onGenerateMarkdown(finding, program) },
            onGenerateHtml = { onGenerateHtml(finding, program) }
        )
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CreateFindingDialog(
    programs: List<ResearchProgram>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, String, String, String, String) -> Unit
) {
    var selectedProgramId by remember { mutableStateOf(programs.first().id) }
    var title by remember { mutableStateOf("") }
    var asset by remember { mutableStateOf("https://demo.owasp-juice.shop/rest/user/whoami") }
    var category by remember { mutableStateOf("Broken Access Control / IDOR") }
    var summary by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("1. Send authenticated GET request.\n2. Observe unauthorized response.") }
    var poc by remember { mutableStateOf("curl -i \"https://demo.owasp-juice.shop/...\"") }
    var actual by remember { mutableStateOf("") }
    var expected by remember { mutableStateOf("HTTP 403 Forbidden for unauthorized user.") }
    var impact by remember { mutableStateOf("") }
    var evidence by remember { mutableStateOf("") }
    var remediation by remember { mutableStateOf("Enforce server-side ownership checks on every resource endpoint.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Vulnerability Observation") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    programs.forEach { p ->
                        FilterChip(selected = selectedProgramId == p.id, onClick = { selectedProgramId = p.id }, label = { Text(p.name) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = asset, onValueChange = { asset = it }, label = { Text("Affected Asset URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Technical Summary") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = steps, onValueChange = { steps = it }, label = { Text("Reproduction Steps") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = poc, onValueChange = { poc = it }, label = { Text("Safe PoC") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = actual, onValueChange = { actual = it }, label = { Text("Actual Observed Result") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = expected, onValueChange = { expected = it }, label = { Text("Expected Result") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = impact, onValueChange = { impact = it }, label = { Text("Security Impact") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = evidence, onValueChange = { evidence = it }, label = { Text("Non-sensitive Evidence") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = remediation, onValueChange = { remediation = it }, label = { Text("Remediation") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedProgramId, title, asset, category, summary, steps, poc, actual, expected, impact, evidence, remediation) },
                enabled = title.trim().length >= 3 && asset.isNotBlank()
            ) { Text("Save Draft") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
