package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ai.AgentRole
import com.example.domain.ai.AiProviderType
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.ResearchProgram
import com.example.domain.model.ScanJob
import com.example.domain.scope.TestingTechnique
import com.example.security.SecretKeySlot
import com.example.ui.AiWorkspaceState
import com.example.ui.ScanConsoleUiState
import com.example.ui.ScopeCheckUiState
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg

@Composable
fun ControlHubScreen(
    programs: List<ResearchProgram>,
    scanJobs: List<ScanJob>,
    auditLogs: List<AuditLogEntry>,
    userEmail: String,
    scopeState: ScopeCheckUiState,
    scanConsoleState: ScanConsoleUiState,
    isEmergencyStopped: Boolean,
    aiState: AiWorkspaceState,
    primaryProvider: AiProviderType,
    reviewerProvider: AiProviderType,
    providerStatuses: List<Pair<AiProviderType, Boolean>>,
    maskedPreviewFor: (SecretKeySlot) -> String,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onSelectPrimary: (AiProviderType) -> Unit,
    onSelectReviewer: (AiProviderType) -> Unit,
    onRunAnalysis: (String, AgentRole) -> Unit,
    onRunCrossReview: (String) -> Unit,
    onSaveKey: (SecretKeySlot, String) -> Unit,
    onDeleteKey: (SecretKeySlot) -> Unit,
    onTargetUrlChange: (String) -> Unit,
    onRedirectUrlChange: (String) -> Unit,
    onSelectProgram: (String) -> Unit,
    onSelectTechnique: (TestingTechnique) -> Unit,
    onEvaluateScope: () -> Unit,
    onRunPassiveScan: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    val strings = LocalAppStrings.current
    val activeLang = LocalAppLanguage.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            listOf(strings.controlTabAi, strings.controlTabScope, strings.controlTabAudit).forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedSection == idx,
                    onClick = { selectedSection = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                    modifier = Modifier.testTag("control_tab_$idx")
                ) {
                    Text(label)
                }
            }
        }

        when (selectedSection) {
            0 -> Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = CarbonSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, tint = ElectricCyan)
                            Text(
                                text = strings.languageCardTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                        Text(
                            text = strings.languageCardSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                val selected = lang == activeLang
                                Surface(
                                    color = if (selected) CyberEmerald.copy(alpha = 0.2f) else ObsidianBg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (selected) CyberEmerald else CarbonBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectLanguage(lang) }
                                        .testTag("settings_lang_${lang.code}")
                                ) {
                                    Text(
                                        text = lang.nativeName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) CyberEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                AiBrainScreen(
                    aiState = aiState,
                    primaryProvider = primaryProvider,
                    reviewerProvider = reviewerProvider,
                    providerStatuses = providerStatuses,
                    maskedPreviewFor = maskedPreviewFor,
                    onSelectPrimary = onSelectPrimary,
                    onSelectReviewer = onSelectReviewer,
                    onRunAnalysis = onRunAnalysis,
                    onRunCrossReview = onRunCrossReview,
                    onSaveKey = onSaveKey,
                    onDeleteKey = onDeleteKey
                )
            }
            1 -> ScopeEngineScreen(
                programs = programs,
                scanJobs = scanJobs,
                uiState = scopeState,
                scanConsoleState = scanConsoleState,
                isEmergencyStopped = isEmergencyStopped,
                onTargetUrlChange = onTargetUrlChange,
                onRedirectUrlChange = onRedirectUrlChange,
                onSelectProgram = onSelectProgram,
                onSelectTechnique = onSelectTechnique,
                onEvaluateScope = onEvaluateScope,
                onRunPassiveScan = onRunPassiveScan
            )
            2 -> AuditScreen(
                auditLogs = auditLogs,
                userEmail = userEmail,
                onSignOut = onSignOut
            )
        }
    }
}
