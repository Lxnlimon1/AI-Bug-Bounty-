package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.analysis.PipelineStageReport
import com.example.domain.model.FindingSeverity
import com.example.domain.model.ResearchProgram
import com.example.domain.model.VulnerabilityFinding
import com.example.domain.report.Cvss4Metrics
import com.example.domain.report.ReportQualityResult
import com.example.ui.ScanConsoleUiState
import com.example.ui.i18n.BugExplanationResolver
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RadarBugScannerScreen(
    programs: List<ResearchProgram>,
    allFindings: List<VulnerabilityFinding>,
    targetUrl: String,
    scanConsoleState: ScanConsoleUiState,
    isEmergencyStopped: Boolean,
    onTargetUrlChange: (String) -> Unit,
    onQuickScan: (url: String, permissionConfirmed: Boolean) -> Unit,
    onRunSevenStageAndCrossReview: (VulnerabilityFinding, ResearchProgram?, List<VulnerabilityFinding>) -> Unit,
    onApplyCvss4: (VulnerabilityFinding, Cvss4Metrics) -> Unit,
    onToggleExportApproval: (VulnerabilityFinding, Boolean, ResearchProgram?, List<VulnerabilityFinding>) -> Unit,
    onEvaluateSevenStage: (VulnerabilityFinding, ResearchProgram?, List<VulnerabilityFinding>) -> PipelineStageReport,
    onCheckQuality: (VulnerabilityFinding, ResearchProgram?, List<VulnerabilityFinding>) -> ReportQualityResult,
    onGenerateMarkdown: (VulnerabilityFinding, ResearchProgram?) -> String,
    onGenerateHtml: (VulnerabilityFinding, ResearchProgram?) -> String
) {
    var permissionConfirmed by remember { mutableStateOf(true) }
    var selectedFindingId by remember { mutableStateOf<String?>(null) }
    val strings = LocalAppStrings.current

    val activeBugs = if (scanConsoleState.detectedBugs.isNotEmpty() || scanConsoleState.lastRecon != null) {
        scanConsoleState.detectedBugs
    } else {
        allFindings.sortedByDescending { it.damagePercent() }
    }
    val selectedFinding = (activeBugs + allFindings).firstOrNull { it.id.isNotBlank() && it.id == selectedFindingId }
        ?: activeBugs.firstOrNull { it.title == selectedFindingId }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("radar_scanner_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Cyber Radar Hero + Direct URL Input Card
        item {
            RadarCommandCard(
                targetUrl = targetUrl,
                programs = programs,
                isScanning = scanConsoleState.isScanning,
                isEmergencyStopped = isEmergencyStopped,
                permissionConfirmed = permissionConfirmed,
                onPermissionChange = { permissionConfirmed = it },
                onTargetUrlChange = onTargetUrlChange,
                onStartScan = { onQuickScan(targetUrl, permissionConfirmed) }
            )
        }

        // 2. Blocked / Error Notice if any
        scanConsoleState.blockedReason?.let { reason ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonAlert)
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // 3. Site Overall Damage % Score Card
        scanConsoleState.lastRecon?.let { recon ->
            item {
                SiteDamageSummaryCard(
                    reconUrl = recon.normalizedTargetUrl,
                    httpStatus = recon.httpStatus,
                    tlsVersion = recon.tlsVersion,
                    damagePercent = scanConsoleState.overallDamagePercent,
                    bugs = scanConsoleState.detectedBugs,
                    securityTxtPresent = recon.securityTxtPresent
                )
            }
        }

        // 4. Real AI Summary Card
        scanConsoleState.aiThreatSummary?.let { aiSummary ->
            item {
                Surface(
                    color = CarbonSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        Brush.linearGradient(listOf(ElectricCyan.copy(alpha = 0.7f), CyberEmerald.copy(alpha = 0.5f)))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ElectricCyan)
                            Text(
                                text = strings.aiSummaryTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricCyan
                            )
                        }
                        Text(
                            text = aiSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 5. Bug List Header or Empty Illustration
        if (activeBugs.isEmpty()) {
            item {
                EmptyRadarStateCard(hasScanned = scanConsoleState.lastRecon != null)
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.bugListTitle} (${activeBugs.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = strings.sortedByDamage,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberEmerald
                    )
                }
            }

            items(activeBugs, key = { it.id.ifBlank { it.title + it.affectedAsset } }) { bug ->
                BugDamageCard(
                    finding = bug,
                    onOpenDetails = {
                        selectedFindingId = bug.id.ifBlank { bug.title }
                    }
                )
            }
        }
    }

    selectedFinding?.let { finding ->
        val program = programs.firstOrNull { it.id == finding.programId }
        val stageReport = onEvaluateSevenStage(finding, program, allFindings)
        val qualityResult = onCheckQuality(finding, program, allFindings)

        FindingWorkspaceDialog(
            finding = finding,
            program = program,
            stageReport = stageReport,
            qualityResult = qualityResult,
            onDismiss = { selectedFindingId = null },
            onRunCrossReview = { onRunSevenStageAndCrossReview(finding, program, allFindings) },
            onApplyCvss4 = { metrics -> onApplyCvss4(finding, metrics) },
            onToggleExportApproval = { approved -> onToggleExportApproval(finding, approved, program, allFindings) },
            onGenerateMarkdown = { onGenerateMarkdown(finding, program) },
            onGenerateHtml = { onGenerateHtml(finding, program) }
        )
    }
}

@Composable
private fun RadarCommandCard(
    targetUrl: String,
    programs: List<ResearchProgram>,
    isScanning: Boolean,
    isEmergencyStopped: Boolean,
    permissionConfirmed: Boolean,
    onPermissionChange: (Boolean) -> Unit,
    onTargetUrlChange: (String) -> Unit,
    onStartScan: () -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(listOf(CyberEmerald.copy(alpha = 0.7f), ElectricCyan.copy(alpha = 0.4f)))
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Hero Image Banner with live Radar Sweep overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_radar_hero_1796750205810),
                    contentDescription = "BountyScope Cyber Radar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    CarbonSurface.copy(alpha = 0.96f)
                                )
                            )
                        )
                )
                if (isScanning) {
                    AnimatedRadarSweep(modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.scannerEyebrow,
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberEmerald
                    )
                    Text(
                        text = strings.scannerHeadline,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = targetUrl,
                    onValueChange = onTargetUrlChange,
                    leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null, tint = ElectricCyan) },
                    label = { Text(strings.urlInputLabel) },
                    placeholder = { Text("https://demo.owasp-juice.shop") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberEmerald,
                        unfocusedBorderColor = CarbonElevated,
                        focusedContainerColor = ObsidianBg,
                        unfocusedContainerColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("radar_url_input")
                )

                // Quick Target Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = targetUrl.contains("demo.owasp-juice.shop"),
                        onClick = { onTargetUrlChange("https://demo.owasp-juice.shop") },
                        label = { Text("Safe Lab Demo") }
                    )
                    programs.take(4).forEach { prog ->
                        val domain = prog.inScopeDomains.firstOrNull { !it.startsWith("*") && it != "localhost" }
                        if (domain != null) {
                            FilterChip(
                                selected = targetUrl.contains(domain),
                                onClick = { onTargetUrlChange("https://$domain") },
                                label = { Text(domain) }
                            )
                        }
                    }
                }

                // Explicit Authorization Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg.copy(alpha = 0.7f))
                        .clickable { onPermissionChange(!permissionConfirmed) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = permissionConfirmed,
                        onCheckedChange = onPermissionChange,
                        colors = CheckboxDefaults.colors(checkedColor = CyberEmerald)
                    )
                    Text(
                        text = strings.permissionCheckbox,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Button(
                    onClick = onStartScan,
                    enabled = targetUrl.isNotBlank() && !isScanning && !isEmergencyStopped,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("radar_scan_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberEmerald,
                        contentColor = ObsidianBg
                    )
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ObsidianBg, strokeWidth = 2.5.dp)
                        Text("  ${strings.scanningButton}", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Filled.Radar, contentDescription = null)
                        Text("  ${strings.scanButton}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteDamageSummaryCard(
    reconUrl: String,
    httpStatus: Int,
    tlsVersion: String,
    damagePercent: Int,
    bugs: List<VulnerabilityFinding>,
    securityTxtPresent: Boolean
) {
    val strings = LocalAppStrings.current
    val riskColor = damageColor(damagePercent)
    val riskVerdict = strings.riskVerdictFor(damagePercent)

    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, riskColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("site_damage_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DamageGaugeRing(
                percent = damagePercent,
                color = riskColor,
                size = 86.dp,
                subtitle = strings.damageSuffix
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = riskVerdict,
                    style = MaterialTheme.typography.titleMedium,
                    color = riskColor
                )
                Text(
                    text = reconUrl,
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Text(
                    text = strings.totalBugsFormat(bugs.size, httpStatus, tlsVersion),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (securityTxtPresent) strings.securityTxtYes else strings.securityTxtNo,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BugDamageCard(
    finding: VulnerabilityFinding,
    onOpenDetails: () -> Unit
) {
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val explanation = remember(finding.id, finding.title, finding.category, finding.actualResult, activeLang) {
        BugExplanationResolver.resolve(finding, activeLang)
    }

    val pct = finding.damagePercent()
    val accent = damageColor(pct)
    val sevLabel = when (finding.severityEnum()) {
        FindingSeverity.CRITICAL -> "CRITICAL"
        FindingSeverity.HIGH -> "HIGH"
        FindingSeverity.MEDIUM -> "MEDIUM"
        FindingSeverity.LOW -> "LOW"
        FindingSeverity.INFO -> "INFO"
    }

    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails)
            .testTag("radar_bug_card_${finding.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DamageGaugeRing(
                    percent = pct,
                    color = accent,
                    size = 64.dp,
                    subtitle = strings.damageSuffix
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TagChip(text = sevLabel, color = accent)
                        TagChip(text = finding.category, color = ElectricCyan)
                    }
                    Text(
                        text = explanation.localizedTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }

            // Why did this bug happen?
            Surface(
                color = ObsidianBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.whyHappenedLabel,
                        style = MaterialTheme.typography.labelMedium,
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

            // Step-by-step instructions to solve it
            Surface(
                color = ObsidianBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CyberEmerald.copy(alpha = 0.38f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.howToFixLabel,
                        style = MaterialTheme.typography.labelMedium,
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = strings.openDetailsLink,
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
            }
        }
    }
}

@Composable
fun DamageGaugeRing(
    percent: Int,
    color: Color,
    size: Dp,
    subtitle: String
) {
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = this.size.minDimension * 0.11f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

            drawArc(
                color = color.copy(alpha = 0.16f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = (percent.coerceIn(0, 100) / 100f) * 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AnimatedRadarSweep(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radar")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )
    Canvas(modifier = modifier.size(64.dp)) {
        val radius = size.minDimension / 2f
        drawCircle(color = CyberEmerald.copy(alpha = 0.25f), radius = radius, style = Stroke(width = 2f))
        drawCircle(color = ElectricCyan.copy(alpha = 0.2f), radius = radius * 0.6f, style = Stroke(width = 1.5f))
        val rad = Math.toRadians(angle.toDouble())
        val end = Offset(
            x = center.x + (radius * cos(rad)).toFloat(),
            y = center.y + (radius * sin(rad)).toFloat()
        )
        drawLine(color = CyberEmerald, start = center, end = end, strokeWidth = 4f, cap = StrokeCap.Round)
    }
}

@Composable
private fun EmptyRadarStateCard(hasScanned: Boolean) {
    val strings = LocalAppStrings.current
    Surface(
        color = CarbonSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, CarbonBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_scan_1796750205992),
                contentDescription = "Ready to Scan Website",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            AnimatedVisibility(visible = hasScanned) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CyberEmerald)
                    Text(
                        text = strings.emptyHealthy,
                        style = MaterialTheme.typography.titleMedium,
                        color = CyberEmerald
                    )
                }
            }
            if (!hasScanned) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = ElectricCyan)
                    Text(
                        text = strings.howToUseTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
                Text(
                    text = strings.howToUseSteps,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TagChip(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

private fun damageColor(percent: Int): Color = when {
    percent >= 70 -> CrimsonAlert
    percent >= 40 -> AmberWarning
    percent >= 20 -> ElectricCyan
    else -> CyberEmerald
}
