package com.example.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.auth.signOutUser
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.ControlHubScreen
import com.example.ui.screens.FindingsReportsScreen
import com.example.ui.screens.ProgramsScreen
import com.example.ui.screens.RadarBugScannerScreen
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg

enum class DashboardDestination(
    val route: String,
    val icon: ImageVector,
    val labelSelector: (AppStrings) -> String
) {
    SCANNER("scanner", Icons.Filled.Radar, { it.navScanner }),
    PROGRAMS("programs", Icons.Filled.Security, { it.navPrograms }),
    FINDINGS("findings", Icons.Filled.BugReport, { it.navFindings }),
    CONTROL("control", Icons.Filled.Psychology, { it.navControl })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BountyScopeApp(
    viewModel: DashboardViewModel,
    userEmail: String,
    context: Context,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DashboardDestination.SCANNER.route
    val activeLang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var showLangMenu by remember { mutableStateOf(false) }

    val programsState by viewModel.programsState.collectAsStateWithLifecycle()
    val findingsState by viewModel.findingsState.collectAsStateWithLifecycle()
    val scanJobsState by viewModel.scanJobsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val isEmergencyStopped by viewModel.isEmergencyStopped.collectAsStateWithLifecycle()
    val scopeState by viewModel.scopeCheckState.collectAsStateWithLifecycle()
    val discoveryState by viewModel.discoveryState.collectAsStateWithLifecycle()
    val scanConsoleState by viewModel.scanConsoleState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val primaryProvider by viewModel.primaryProvider.collectAsStateWithLifecycle()
    val reviewerProvider by viewModel.reviewerProvider.collectAsStateWithLifecycle()
    val vaultRefreshCounter by viewModel.vaultRefreshCounter.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val navigateTo: (DashboardDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.titleLarge,
                            color = CyberEmerald
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                    actions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(end = 10.dp)
                        ) {
                            Box {
                                OutlinedButton(
                                    onClick = { showLangMenu = true },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier.testTag("topbar_language_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Language,
                                        contentDescription = strings.languageLabel,
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = " ${activeLang.shortChip}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ElectricCyan
                                    )
                                }
                                DropdownMenu(
                                    expanded = showLangMenu,
                                    onDismissRequest = { showLangMenu = false }
                                ) {
                                    AppLanguage.entries.forEach { lang ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = lang.nativeName,
                                                    color = if (lang == activeLang) CyberEmerald else Color.Unspecified
                                                )
                                            },
                                            leadingIcon = {
                                                if (lang == activeLang) {
                                                    Icon(Icons.Filled.Check, contentDescription = null, tint = CyberEmerald)
                                                }
                                            },
                                            onClick = {
                                                onSelectLanguage(lang)
                                                showLangMenu = false
                                            },
                                            modifier = Modifier.testTag("lang_option_${lang.code}")
                                        )
                                    }
                                }
                            }

                            FilledTonalButton(
                                onClick = { viewModel.toggleEmergencyStop() },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (isEmergencyStopped) CyberEmerald.copy(alpha = 0.2f) else CrimsonAlert.copy(alpha = 0.18f),
                                    contentColor = if (isEmergencyStopped) CyberEmerald else CrimsonAlert
                                ),
                                modifier = Modifier.testTag("topbar_emergency_stop")
                            ) {
                                Icon(imageVector = Icons.Filled.StopCircle, contentDescription = null)
                                Text(
                                    text = if (isEmergencyStopped) " ${strings.emergencyResume}" else " ${strings.emergencyStop}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = CarbonSurface) {
                        DashboardDestination.entries.forEach { dest ->
                            val label = dest.labelSelector(strings)
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyberEmerald,
                                    selectedTextColor = CyberEmerald,
                                    indicatorColor = CyberEmerald.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = CarbonSurface) {
                        DashboardDestination.entries.forEach { dest ->
                            val label = dest.labelSelector(strings)
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val programs = (programsState as? DataUiState.Success)?.data.orEmpty()
                    val findings = (findingsState as? DataUiState.Success)?.data.orEmpty()
                    val scanJobs = (scanJobsState as? DataUiState.Success)?.data.orEmpty()
                    val audits = (auditLogsState as? DataUiState.Success)?.data.orEmpty()

                    NavHost(
                        navController = navController,
                        startDestination = DashboardDestination.SCANNER.route,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 840.dp)
                    ) {
                        composable(DashboardDestination.SCANNER.route) {
                            RadarBugScannerScreen(
                                programs = programs,
                                allFindings = findings,
                                targetUrl = scopeState.targetUrlInput,
                                scanConsoleState = scanConsoleState,
                                isEmergencyStopped = isEmergencyStopped,
                                onTargetUrlChange = viewModel::updateScopeTargetUrl,
                                onQuickScan = { url, perm ->
                                    viewModel.quickScanWebsite(url, perm, programs, findings, activeLang)
                                },
                                onRunSevenStageAndCrossReview = viewModel::runSevenStageAndCrossReview,
                                onApplyCvss4 = viewModel::applyCvss4,
                                onToggleExportApproval = viewModel::setHumanExportApproval,
                                onEvaluateSevenStage = viewModel::evaluateSevenStageOnly,
                                onCheckQuality = viewModel::checkReportQuality,
                                onGenerateMarkdown = viewModel::generateMarkdownReport,
                                onGenerateHtml = viewModel::generateHtmlReport
                            )
                        }
                        composable(DashboardDestination.PROGRAMS.route) {
                            ProgramsScreen(
                                programs = programs,
                                discoveryState = discoveryState,
                                onAddProgram = viewModel::addProgram,
                                onToggleApproval = viewModel::toggleProgramApproval,
                                onToggleFavorite = viewModel::toggleProgramFavorite,
                                onDeleteProgram = viewModel::deleteProgram,
                                onLoadPublicDirectory = viewModel::loadPublicPrograms,
                                onDiscoverySearchChange = viewModel::updateDiscoverySearch,
                                onDiscoveryRewardFilterChange = viewModel::updateDiscoveryRewardFilter,
                                onImportDiscovered = viewModel::importDiscoveredProgram,
                                onParsePolicy = viewModel::parseAndSavePolicy
                            )
                        }
                        composable(DashboardDestination.FINDINGS.route) {
                            FindingsReportsScreen(
                                programs = programs,
                                findings = findings,
                                onCreateManualFinding = viewModel::createManualFinding,
                                onRunSevenStageAndCrossReview = viewModel::runSevenStageAndCrossReview,
                                onApplyCvss4 = viewModel::applyCvss4,
                                onToggleExportApproval = viewModel::setHumanExportApproval,
                                onDeleteFinding = viewModel::deleteFinding,
                                onEvaluateSevenStage = viewModel::evaluateSevenStageOnly,
                                onCheckQuality = viewModel::checkReportQuality,
                                onGenerateMarkdown = viewModel::generateMarkdownReport,
                                onGenerateHtml = viewModel::generateHtmlReport
                            )
                        }
                        composable(DashboardDestination.CONTROL.route) {
                            val statuses = remember(vaultRefreshCounter) {
                                viewModel.providerAvailability()
                            }
                            ControlHubScreen(
                                programs = programs,
                                scanJobs = scanJobs,
                                auditLogs = audits,
                                userEmail = userEmail,
                                scopeState = scopeState,
                                scanConsoleState = scanConsoleState,
                                isEmergencyStopped = isEmergencyStopped,
                                aiState = aiState,
                                primaryProvider = primaryProvider,
                                reviewerProvider = reviewerProvider,
                                providerStatuses = statuses,
                                maskedPreviewFor = viewModel::maskedKeyPreview,
                                onSelectLanguage = onSelectLanguage,
                                onSelectPrimary = viewModel::selectPrimaryProvider,
                                onSelectReviewer = viewModel::selectReviewerProvider,
                                onRunAnalysis = { payload, role ->
                                    viewModel.testAiBrainConnectivity(payload, role, activeLang)
                                },
                                onRunCrossReview = viewModel::runDualModelCrossReview,
                                onSaveKey = viewModel::saveVaultKey,
                                onDeleteKey = viewModel::deleteVaultKey,
                                onTargetUrlChange = viewModel::updateScopeTargetUrl,
                                onRedirectUrlChange = viewModel::updateRedirectUrl,
                                onSelectProgram = viewModel::selectScopeProgram,
                                onSelectTechnique = viewModel::selectTechnique,
                                onEvaluateScope = { viewModel.evaluateScopeCheck(programs) },
                                onRunPassiveScan = { viewModel.runPassiveScan(programs, findings) },
                                onSignOut = { signOutUser(credentialManager, scope, onSignOutComplete) }
                            )
                        }
                    }
                }
            }
        }
    }
}
