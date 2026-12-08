package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.analysis.PipelineStageReport
import com.example.domain.model.ResearchProgram
import com.example.domain.model.VulnerabilityFinding
import com.example.domain.report.AttackComplexity
import com.example.domain.report.AttackVector
import com.example.domain.report.Cvss4Calculator
import com.example.domain.report.Cvss4Metrics
import com.example.domain.report.ImpactLevel
import com.example.domain.report.PrivilegesRequired
import com.example.domain.report.ReportQualityResult
import com.example.domain.report.UserInteraction
import com.example.ui.i18n.BugExplanationResolver
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.ObsidianBg

@Composable
fun FindingWorkspaceDialog(
    finding: VulnerabilityFinding,
    program: ResearchProgram?,
    stageReport: PipelineStageReport,
    qualityResult: ReportQualityResult,
    onDismiss: () -> Unit,
    onRunCrossReview: () -> Unit,
    onApplyCvss4: (Cvss4Metrics) -> Unit,
    onToggleExportApproval: (Boolean) -> Unit,
    onGenerateMarkdown: () -> String,
    onGenerateHtml: () -> String
) {
    val context = LocalContext.current
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val explanation = remember(finding.id, finding.title, finding.category, finding.actualResult, activeLang) {
        BugExplanationResolver.resolve(finding, activeLang)
    }

    var av by remember { mutableStateOf(AttackVector.NETWORK) }
    var ac by remember { mutableStateOf(AttackComplexity.LOW) }
    var pr by remember { mutableStateOf(PrivilegesRequired.NONE) }
    var ui by remember { mutableStateOf(UserInteraction.NONE) }
    var vc by remember { mutableStateOf(ImpactLevel.LOW) }
    var vi by remember { mutableStateOf(ImpactLevel.NONE) }
    var va by remember { mutableStateOf(ImpactLevel.NONE) }
    var previewText by remember { mutableStateOf<String?>(null) }

    val liveMetrics = Cvss4Metrics(av = av, ac = ac, pr = pr, ui = ui, vc = vc, vi = vi, va = va)
    val previewCvss = Cvss4Calculator.calculate(liveMetrics)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = explanation.localizedTitle,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Asset: ${finding.affectedAsset}\nStatus: ${finding.statusEnum().displayName} | CVSS: ${finding.cvssScore} (${finding.damagePercent()}% ${strings.damageSuffix})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                // Root cause explanation card
                Surface(
                    color = ObsidianBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.wsRootCauseTitle,
                            style = MaterialTheme.typography.labelLarge,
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

                // Step-by-step fix instructions card
                Surface(
                    color = ObsidianBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.wsHowToFixTitle,
                            style = MaterialTheme.typography.labelLarge,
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

                if (finding.safePoc.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Verify Command (Safe PoC):\n${finding.safePoc}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                HorizontalDivider()

                // 7-Stage Pipeline & Dual-AI Cross-Review
                Text(strings.wsPipelineTitle, style = MaterialTheme.typography.titleMedium)
                Text("1. Detection: ${stageReport.stage1Detection}", style = MaterialTheme.typography.bodySmall)
                Text("2. Context: ${stageReport.stage2Context}", style = MaterialTheme.typography.bodySmall)
                Text("3. Evidence: ${stageReport.stage3Evidence}", style = MaterialTheme.typography.bodySmall)
                Text("4. Gate Verdict: ${stageReport.stage4Verification.displayName}", style = MaterialTheme.typography.bodySmall)
                Text("5. Impact: ${stageReport.stage5Impact}", style = MaterialTheme.typography.bodySmall)
                Text("6. Severity: ${stageReport.stage6Severity}", style = MaterialTheme.typography.bodySmall)
                Text("7. Duplicate Check: ${stageReport.stage7DuplicateOfId ?: "No duplicate found"}", style = MaterialTheme.typography.bodySmall)

                if (finding.aiReviewNote.isNotBlank()) {
                    Text(
                        text = "AI Note: ${finding.aiReviewNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = onRunCrossReview,
                    modifier = Modifier.fillMaxWidth().testTag("finding_cross_review_button")
                ) {
                    Icon(Icons.Filled.Verified, contentDescription = null)
                    Text(" ${strings.wsCrossReviewBtn}")
                }

                HorizontalDivider()

                // Interactive CVSS 4.0 Calculator
                Text(strings.wsCvssTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Preview: ${previewCvss.score} (${previewCvss.severity.displayName})\n${previewCvss.vector}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Text("Attack Vector / Complexity", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AttackVector.entries.forEach {
                        FilterChip(selected = av == it, onClick = { av = it }, label = { Text("AV:${it.code}") })
                    }
                    AttackComplexity.entries.forEach {
                        FilterChip(selected = ac == it, onClick = { ac = it }, label = { Text("AC:${it.code}") })
                    }
                }

                Text("Privileges / User Interaction", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrivilegesRequired.entries.forEach {
                        FilterChip(selected = pr == it, onClick = { pr = it }, label = { Text("PR:${it.code}") })
                    }
                    UserInteraction.entries.forEach {
                        FilterChip(selected = ui == it, onClick = { ui = it }, label = { Text("UI:${it.code}") })
                    }
                }

                Text("Vulnerable System Impact (C / I / A)", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ImpactLevel.entries.forEach {
                        FilterChip(selected = vc == it, onClick = { vc = it }, label = { Text("VC:${it.code}") })
                    }
                    ImpactLevel.entries.forEach {
                        FilterChip(selected = vi == it, onClick = { vi = it }, label = { Text("VI:${it.code}") })
                    }
                    ImpactLevel.entries.forEach {
                        FilterChip(selected = va == it, onClick = { va = it }, label = { Text("VA:${it.code}") })
                    }
                }

                OutlinedButton(
                    onClick = { onApplyCvss4(liveMetrics) },
                    modifier = Modifier.fillMaxWidth().testTag("apply_cvss4_button")
                ) {
                    Text("${strings.wsSaveCvssBtn} (${previewCvss.score})")
                }

                HorizontalDivider()

                // 9-Point Report Quality Gate
                Text(strings.wsQcTitle, style = MaterialTheme.typography.titleMedium)
                if (qualityResult.issues.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.wsQcAllPassed, color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    qualityResult.issues.forEach { issue ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(
                                    text = "${issue.checkName}: ${issue.message}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (finding.humanApprovedForExport) strings.wsHumanApproved else strings.wsRequireApproval,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = finding.humanApprovedForExport,
                        onCheckedChange = onToggleExportApproval,
                        modifier = Modifier.testTag("human_export_approval_switch")
                    )
                }

                // Export Actions (Human Export Only - Never Auto-Submit)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { previewText = onGenerateMarkdown() },
                        enabled = qualityResult.readyForHumanExport,
                        modifier = Modifier.weight(1f).testTag("preview_markdown_button")
                    ) {
                        Text("Markdown")
                    }
                    OutlinedButton(
                        onClick = { previewText = onGenerateHtml() },
                        enabled = qualityResult.readyForHumanExport,
                        modifier = Modifier.weight(1f).testTag("preview_html_button")
                    ) {
                        Text("HTML")
                    }
                }

                previewText?.let { body ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(body.take(1200), style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("BountyScope Report", body))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                                    Text(" ${strings.wsCopy}")
                                }
                                Button(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "[Bug Bounty Draft] ${finding.title}")
                                            putExtra(Intent.EXTRA_TEXT, body)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export Report (${program?.name ?: "Program"})"))
                                    },
                                    modifier = Modifier.weight(1f).testTag("share_report_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null)
                                    Text(" ${strings.wsShare}")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.wsClose) }
        }
    )
}
