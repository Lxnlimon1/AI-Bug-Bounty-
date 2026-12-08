package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.BountyRepository
import com.example.data.remote.DiscoveredProgram
import com.example.data.remote.PublicBountyFeedClient
import com.example.domain.ai.AgentRole
import com.example.domain.ai.AiAnalysisRequest
import com.example.domain.ai.AiProviderType
import com.example.domain.ai.AiStreamEvent
import com.example.domain.ai.CrossReviewResult
import com.example.domain.ai.MultiAiCoordinator
import com.example.domain.analysis.AnalysisPipeline
import com.example.domain.analysis.PipelineStageReport
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.AuditOutcome
import com.example.domain.model.FindingSeverity
import com.example.domain.model.ProgramPlatform
import com.example.domain.model.ResearchProgram
import com.example.domain.model.RewardType
import com.example.domain.model.ScanJob
import com.example.domain.model.ScanJobStatus
import com.example.domain.model.ScanMode
import com.example.domain.model.VerificationStatus
import com.example.domain.model.VulnerabilityFinding
import com.example.domain.policy.PolicyParser
import com.example.domain.report.Cvss4Calculator
import com.example.domain.report.Cvss4Metrics
import com.example.domain.report.ReportExporter
import com.example.domain.report.ReportQualityChecker
import com.example.domain.report.ReportQualityResult
import com.example.domain.scanner.ReconSummary
import com.example.domain.scanner.SafePassiveScanner
import com.example.domain.scope.AuthorizationDecision
import com.example.domain.scope.ScopeAuthorizationEngine
import com.example.domain.scope.TestingTechnique
import com.example.security.KeyVault
import com.example.security.SecretKeySlot
import com.example.ui.i18n.AppLanguage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class ScopeCheckUiState(
    val targetUrlInput: String = "https://demo.owasp-juice.shop/rest/products/search",
    val selectedProgramId: String = "",
    val selectedTechnique: TestingTechnique = TestingTechnique.PASSIVE_HEADERS,
    val lastDecision: AuthorizationDecision? = null,
    val redirectUrlInput: String = "",
    val redirectDecision: AuthorizationDecision? = null
)

enum class RewardFilter(val label: String) {
    ALL("All"),
    PAID_BOUNTY("Paid Bounty"),
    VDP_ONLY("VDP Only")
}

data class DiscoveryUiState(
    val selectedPlatform: ProgramPlatform = ProgramPlatform.SAFE_LAB,
    val rewardFilter: RewardFilter = RewardFilter.ALL,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val programs: List<DiscoveredProgram> = emptyList(),
    val errorMessage: String? = null
)

data class ScanConsoleUiState(
    val isScanning: Boolean = false,
    val scannedUrl: String = "",
    val lastRecon: ReconSummary? = null,
    val detectedBugs: List<VulnerabilityFinding> = emptyList(),
    val overallDamagePercent: Int = 0,
    val aiThreatSummary: String? = null,
    val lastSummary: String? = null,
    val blockedReason: String? = null
)

sealed interface AiWorkspaceState {
    data object Idle : AiWorkspaceState
    data object Loading : AiWorkspaceState
    data class Streaming(val text: String, val provider: AiProviderType) : AiWorkspaceState
    data class Success(val text: String, val provider: AiProviderType, val model: String) : AiWorkspaceState
    data class CrossReviewed(val result: CrossReviewResult) : AiWorkspaceState
    data class Error(val message: String) : AiWorkspaceState
}

class DashboardViewModel(
    private val repository: BountyRepository,
    private val scopeEngine: ScopeAuthorizationEngine,
    private val aiCoordinator: MultiAiCoordinator,
    private val keyVault: KeyVault,
    private val feedClient: PublicBountyFeedClient,
    private val policyParser: PolicyParser,
    private val passiveScanner: SafePassiveScanner,
    private val currentUserId: String
) : ViewModel() {

    val programsState: StateFlow<DataUiState<List<ResearchProgram>>> =
        repository.observePrograms(currentUserId)
            .map<List<ResearchProgram>, DataUiState<List<ResearchProgram>>> { DataUiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreOrThrow(error)
                Log.w(TAG, "Error observing programs", root)
                emit(DataUiState.Error(root.message ?: "Failed to load programs"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataUiState.Loading)

    val findingsState: StateFlow<DataUiState<List<VulnerabilityFinding>>> =
        repository.observeFindings(currentUserId)
            .map<List<VulnerabilityFinding>, DataUiState<List<VulnerabilityFinding>>> { DataUiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreOrThrow(error)
                Log.w(TAG, "Error observing findings", root)
                emit(DataUiState.Error(root.message ?: "Failed to load findings"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataUiState.Loading)

    val scanJobsState: StateFlow<DataUiState<List<ScanJob>>> =
        repository.observeScanJobs(currentUserId)
            .map<List<ScanJob>, DataUiState<List<ScanJob>>> { DataUiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreOrThrow(error)
                Log.w(TAG, "Error observing scan jobs", root)
                emit(DataUiState.Error(root.message ?: "Failed to load scan jobs"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataUiState.Loading)

    val auditLogsState: StateFlow<DataUiState<List<AuditLogEntry>>> =
        repository.observeAuditLogs(currentUserId)
            .map<List<AuditLogEntry>, DataUiState<List<AuditLogEntry>>> { DataUiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreOrThrow(error)
                Log.w(TAG, "Error observing audit logs", root)
                emit(DataUiState.Error(root.message ?: "Failed to load audit logs"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DataUiState.Loading)

    private val _isEmergencyStopped = MutableStateFlow(false)
    val isEmergencyStopped: StateFlow<Boolean> = _isEmergencyStopped.asStateFlow()

    private val _scopeCheckState = MutableStateFlow(ScopeCheckUiState())
    val scopeCheckState: StateFlow<ScopeCheckUiState> = _scopeCheckState.asStateFlow()

    private val _discoveryState = MutableStateFlow(
        DiscoveryUiState(programs = feedClient.builtInSafeLabCatalog())
    )
    val discoveryState: StateFlow<DiscoveryUiState> = _discoveryState.asStateFlow()

    private val _scanConsoleState = MutableStateFlow(ScanConsoleUiState())
    val scanConsoleState: StateFlow<ScanConsoleUiState> = _scanConsoleState.asStateFlow()

    private val _aiState = MutableStateFlow<AiWorkspaceState>(AiWorkspaceState.Idle)
    val aiState: StateFlow<AiWorkspaceState> = _aiState.asStateFlow()

    private val _primaryProvider = MutableStateFlow(AiProviderType.GEMINI_FIREBASE)
    val primaryProvider: StateFlow<AiProviderType> = _primaryProvider.asStateFlow()

    private val _reviewerProvider = MutableStateFlow(AiProviderType.RULE_BASED)
    val reviewerProvider: StateFlow<AiProviderType> = _reviewerProvider.asStateFlow()

    private val _vaultRefreshCounter = MutableStateFlow(0)
    val vaultRefreshCounter: StateFlow<Int> = _vaultRefreshCounter.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var activeScanJob: Job? = null

    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            repository.ensureSafeLabStarter(currentUserId)
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun toggleEmergencyStop() {
        val next = !_isEmergencyStopped.value
        _isEmergencyStopped.value = next
        if (next) {
            activeScanJob?.cancel()
            _scanConsoleState.update {
                it.copy(
                    isScanning = false,
                    blockedReason = "Emergency Stop engaged by researcher.",
                    lastSummary = "Active scan task cancelled immediately."
                )
            }
        }
        viewModelScope.launch {
            repository.logAuditEvent(
                action = if (next) "EMERGENCY_STOP_TRIGGERED" else "EMERGENCY_STOP_CLEARED",
                target = "ALL_ACTIVE_JOBS",
                outcome = if (next) AuditOutcome.STOPPED else AuditOutcome.INFO,
                details = if (next) {
                    "Operator activated emergency stop. Running jobs cancelled and authorization denied."
                } else {
                    "Operator resumed authorization engine with passive defaults."
                }
            )
        }
    }

    fun updateScopeTargetUrl(url: String) {
        _scopeCheckState.update { it.copy(targetUrlInput = url) }
    }

    fun updateRedirectUrl(url: String) {
        _scopeCheckState.update { it.copy(redirectUrlInput = url) }
    }

    fun selectScopeProgram(programId: String) {
        _scopeCheckState.update { it.copy(selectedProgramId = programId) }
    }

    fun selectTechnique(technique: TestingTechnique) {
        _scopeCheckState.update { it.copy(selectedTechnique = technique) }
    }

    fun evaluateScopeCheck(programs: List<ResearchProgram>) {
        val state = _scopeCheckState.value
        val program = programs.firstOrNull { it.id == state.selectedProgramId } ?: programs.firstOrNull()
        if (program == null) {
            _statusBanner.value = "Add or select a program before verifying target scope."
            return
        }
        val decision = scopeEngine.evaluateAuthorization(
            rawTargetUrl = state.targetUrlInput,
            program = program,
            technique = state.selectedTechnique,
            isEmergencyStopped = _isEmergencyStopped.value,
            consumeRateQuota = true
        )
        val redirectDecision = if (state.redirectUrlInput.isNotBlank()) {
            scopeEngine.validateRedirect(
                originalUrl = state.targetUrlInput,
                redirectLocation = state.redirectUrlInput,
                program = program,
                technique = state.selectedTechnique,
                isEmergencyStopped = _isEmergencyStopped.value
            )
        } else null

        _scopeCheckState.update {
            it.copy(selectedProgramId = program.id, lastDecision = decision, redirectDecision = redirectDecision)
        }
        viewModelScope.launch {
            val outcome = if (decision is AuthorizationDecision.Authorized) AuditOutcome.ALLOWED else AuditOutcome.BLOCKED
            val detail = when (decision) {
                is AuthorizationDecision.Authorized ->
                    "Matched '${decision.matchedPattern}' for ${state.selectedTechnique.name}; quota left: ${decision.remainingMinuteQuota}/min"
                is AuthorizationDecision.Denied ->
                    "${decision.reason.name}: ${decision.message}"
            }
            repository.logAuditEvent("SCOPE_VERIFICATION", state.targetUrlInput.take(280), outcome, detail)
        }
    }

    fun runPassiveScan(programs: List<ResearchProgram>, existingFindings: List<VulnerabilityFinding>) {
        val state = _scopeCheckState.value
        val program = programs.firstOrNull { it.id == state.selectedProgramId } ?: programs.firstOrNull()
        if (program == null) {
            _statusBanner.value = "Select an authorized program before scanning."
            return
        }
        executeScanForProgram(state.targetUrlInput, program, existingFindings)
    }

    fun quickScanWebsite(
        rawUrl: String,
        hasExplicitPermission: Boolean,
        programs: List<ResearchProgram>,
        existingFindings: List<VulnerabilityFinding>,
        language: AppLanguage = AppLanguage.BN
    ) {
        if (_isEmergencyStopped.value) {
            _statusBanner.value = when (language) {
                AppLanguage.BN -> "Emergency Stop চালু আছে। স্ক্যান করতে আগে চালু করুন।"
                AppLanguage.EN -> "Emergency Stop is active. Resume before scanning."
                AppLanguage.ES -> "Parada de emergencia activa. Reanuda antes de escanear."
            }
            return
        }
        val cleanInput = rawUrl.trim().let {
            if (it.startsWith("http://", true) || it.startsWith("https://", true)) it else "https://$it"
        }
        _scopeCheckState.update { it.copy(targetUrlInput = cleanInput) }

        val normResult = scopeEngine.normalizeUrl(cleanInput)
        val normalized = normResult.getOrElse { err ->
            _scanConsoleState.value = ScanConsoleUiState(
                scannedUrl = cleanInput,
                blockedReason = err.message ?: when (language) {
                    AppLanguage.BN -> "সঠিক ওয়েবসাইট লিংক দিন (যেমন: https://example.com)।"
                    AppLanguage.EN -> "Enter a valid website URL (e.g. https://example.com)."
                    AppLanguage.ES -> "Ingresa una URL válida (ej. https://example.com)."
                }
            )
            return
        }

        val matchingProgram = programs.firstOrNull { prog ->
            prog.outOfScopeDomains.none { scopeEngine.matchesScopePattern(normalized.host, it) } &&
                prog.inScopeDomains.any { scopeEngine.matchesScopePattern(normalized.host, it) }
        }

        if (matchingProgram != null) {
            _scopeCheckState.update { it.copy(selectedProgramId = matchingProgram.id) }
            executeScanForProgram(normalized.normalizedUrl, matchingProgram, existingFindings, language)
            return
        }

        if (!hasExplicitPermission) {
            _scanConsoleState.value = ScanConsoleUiState(
                scannedUrl = normalized.normalizedUrl,
                blockedReason = when (language) {
                    AppLanguage.BN -> "অনুমতি নিশ্চিত করুন: এই ওয়েবসাইট (${normalized.host}) টেস্ট করার অনুমতি টিক চিহ্ন দিয়ে নিশ্চিত করুন।"
                    AppLanguage.EN -> "Confirm permission: check the authorization box before scanning ${normalized.host}."
                    AppLanguage.ES -> "Confirma permiso: marca la casilla de autorización antes de escanear ${normalized.host}."
                }
            )
            return
        }

        if (scopeEngine.isPrivateOrRestrictedHost(normalized.host, allowSafeLabLocalhost = false)) {
            _scanConsoleState.value = ScanConsoleUiState(
                scannedUrl = normalized.normalizedUrl,
                blockedReason = when (language) {
                    AppLanguage.BN -> "SSRF নিরাপত্তা ব্লক: প্রাইভেট, লোকাল বা মেটাডেটা ঠিকানা (${normalized.host}) স্ক্যান করা নিষিদ্ধ।"
                    AppLanguage.EN -> "SSRF Security Block: scanning private, local, or metadata hosts (${normalized.host}) is blocked."
                    AppLanguage.ES -> "Bloqueo SSRF: no se permite escanear direcciones privadas o locales (${normalized.host})."
                }
            )
            return
        }

        viewModelScope.launch {
            val newProg = ResearchProgram(
                userId = currentUserId,
                name = "${normalized.host} (Authorized)",
                platform = ProgramPlatform.DIRECT_VDP.name,
                rewardType = RewardType.DISCRETIONARY.name,
                policyUrl = normalized.normalizedUrl,
                inScopeDomains = listOf(normalized.host, "*.${normalized.host}"),
                outOfScopeDomains = emptyList(),
                maxRequestsPerMinute = 20L,
                favorite = false,
                humanApproved = false
            )
            val createdId = repository.addProgram(newProg).getOrElse { err ->
                _scanConsoleState.value = ScanConsoleUiState(
                    scannedUrl = normalized.normalizedUrl,
                    blockedReason = err.message ?: "Failed to create authorized program."
                )
                return@launch
            }
            val savedProg = newProg.copy(id = createdId)
            _scopeCheckState.update { it.copy(selectedProgramId = createdId) }
            repository.logAuditEvent(
                "TARGET_AUTHORIZED_BY_USER",
                normalized.host,
                AuditOutcome.ALLOWED,
                "Researcher explicitly confirmed passive testing authorization."
            )
            executeScanForProgram(normalized.normalizedUrl, savedProg, existingFindings, language)
        }
    }

    private fun executeScanForProgram(
        targetUrl: String,
        program: ResearchProgram,
        existingFindings: List<VulnerabilityFinding>,
        language: AppLanguage = AppLanguage.BN
    ) {
        if (_isEmergencyStopped.value) {
            _statusBanner.value = "Emergency Stop is active. Resume before scanning."
            return
        }

        activeScanJob?.cancel()
        activeScanJob = viewModelScope.launch {
            _scanConsoleState.value = ScanConsoleUiState(
                isScanning = true,
                scannedUrl = targetUrl
            )
            val mode = if (program.platformEnum() == ProgramPlatform.SAFE_LAB) ScanMode.SAFE_LAB else ScanMode.PASSIVE
            val jobId = repository.createScanJob(
                ScanJob(
                    userId = currentUserId,
                    programId = program.id,
                    targetUrl = targetUrl,
                    mode = mode.name,
                    status = ScanJobStatus.RUNNING.name,
                    summary = "Starting ${mode.displayName} inspection..."
                )
            ).getOrNull()

            try {
                val outcome = passiveScanner.runPassiveInspection(
                    rawTargetUrl = targetUrl,
                    program = program,
                    isEmergencyStopped = { _isEmergencyStopped.value }
                )

                val savedFindings = mutableListOf<VulnerabilityFinding>()
                var newSavedCount = 0
                outcome.observations.forEach { obs ->
                    val withProg = obs.copy(userId = currentUserId, programId = program.id)
                    val dup = AnalysisPipeline.findPotentialDuplicate(withProg, existingFindings)
                    if (dup == null) {
                        val newId = repository.addFinding(withProg).getOrNull()
                        if (newId != null) {
                            newSavedCount++
                            savedFindings.add(withProg.copy(id = newId))
                        } else {
                            savedFindings.add(withProg)
                        }
                    } else {
                        savedFindings.add(dup)
                    }
                }

                val siteDamage = if (savedFindings.isEmpty()) {
                    0
                } else {
                    val maxScore = savedFindings.maxOf { it.cvssScore }
                    val avgScore = savedFindings.map { it.cvssScore }.average()
                    ((maxScore * 0.72 + avgScore * 0.28) * 10.0).toInt().coerceIn(5, 100)
                }

                val jobStatus = if (outcome.blockedReason != null) ScanJobStatus.BLOCKED else ScanJobStatus.COMPLETED
                if (jobId != null) {
                    repository.updateScanJob(jobId, jobStatus, newSavedCount.toLong(), outcome.summaryText)
                }

                _scanConsoleState.value = ScanConsoleUiState(
                    isScanning = false,
                    scannedUrl = targetUrl,
                    lastRecon = outcome.recon,
                    detectedBugs = savedFindings.sortedByDescending { it.damagePercent() },
                    overallDamagePercent = siteDamage,
                    aiThreatSummary = null,
                    lastSummary = outcome.summaryText,
                    blockedReason = outcome.blockedReason
                )

                repository.logAuditEvent(
                    action = if (outcome.blockedReason != null) "SAFE_SCAN_BLOCKED" else "SAFE_SCAN_COMPLETED",
                    target = targetUrl.take(280),
                    outcome = if (outcome.blockedReason != null) AuditOutcome.BLOCKED else AuditOutcome.ALLOWED,
                    details = "${outcome.summaryText} (siteRisk=$siteDamage%, newSaved=$newSavedCount)"
                )

                // Real AI threat & next-step summary if findings or recon succeeded
                if (outcome.blockedReason == null && outcome.recon != null) {
                    val observationDigest = buildString {
                        appendLine("Target: $targetUrl | HTTP ${outcome.recon.httpStatus} | TLS ${outcome.recon.tlsVersion}")
                        appendLine("Overall Estimated Risk Score: $siteDamage%")
                        savedFindings.forEach {
                            appendLine("- ${it.title} (${it.severityEnum().displayName}, ${it.damagePercent()}% damage): ${it.actualResult}")
                        }
                    }
                    val aiSummary = aiCoordinator.getProvider(_primaryProvider.value).analyzeUnary(
                        AiAnalysisRequest(
                            role = AgentRole.VULNERABILITY_RESEARCH,
                            instruction = "Respond strictly in ${language.aiInstructionName} (keeping technical header names like HSTS, CSP, CORS, TLS in English). In 3 clear bullet points, explain: (1) the real passive bugs observed and realistic impact, (2) why they happened on the server, and (3) exact step-by-step fix priorities. Do not invent unverified vulnerabilities.",
                            untrustedTargetData = observationDigest
                        )
                    ).getOrNull()
                    if (!aiSummary.isNullOrBlank()) {
                        _scanConsoleState.update { it.copy(aiThreatSummary = aiSummary) }
                    }
                }
            } catch (ce: CancellationException) {
                withContext(NonCancellable) {
                    if (jobId != null) {
                        repository.updateScanJob(jobId, ScanJobStatus.CANCELLED, 0L, "Cancelled by Emergency Stop or operator.")
                    }
                }
                throw ce
            }
        }
    }

    fun loadPublicPrograms(platform: ProgramPlatform) {
        viewModelScope.launch {
            _discoveryState.update {
                it.copy(selectedPlatform = platform, isLoading = true, errorMessage = null)
            }
            feedClient.fetchPublicPrograms(platform).fold(
                onSuccess = { list ->
                    _discoveryState.update { it.copy(isLoading = false, programs = list) }
                },
                onFailure = { err ->
                    _discoveryState.update {
                        it.copy(
                            isLoading = false,
                            programs = emptyList(),
                            errorMessage = err.message ?: "Failed to load public directory."
                        )
                    }
                }
            )
        }
    }

    fun updateDiscoverySearch(query: String) {
        _discoveryState.update { it.copy(searchQuery = query) }
    }

    fun updateDiscoveryRewardFilter(filter: RewardFilter) {
        _discoveryState.update { it.copy(rewardFilter = filter) }
    }

    fun importDiscoveredProgram(discovered: DiscoveredProgram) {
        viewModelScope.launch {
            val program = discovered.toResearchProgram(currentUserId)
            repository.addProgram(program).fold(
                onSuccess = {
                    _statusBanner.value = "Imported '${discovered.name}' (Passive mode by default)."
                    repository.logAuditEvent(
                        "PROGRAM_IMPORTED",
                        discovered.name,
                        AuditOutcome.INFO,
                        "Imported from ${discovered.sourceLabel}; InScope=${discovered.inScopeDomains.size}"
                    )
                },
                onFailure = { err -> _statusBanner.value = err.message ?: "Failed to import program." }
            )
        }
    }

    fun parseAndSavePolicy(
        name: String,
        platform: ProgramPlatform,
        policyUrl: String,
        rawPolicyText: String,
        useAi: Boolean
    ) {
        viewModelScope.launch {
            val provider = if (useAi) _primaryProvider.value else AiProviderType.RULE_BASED
            val parsed = policyParser.parseWithAiOrFallback(
                rawPolicyText = rawPolicyText,
                providerType = provider,
                defaultName = name.ifBlank { "Parsed Program" },
                defaultPlatform = platform
            )
            if (parsed.inScopeDomains.isEmpty()) {
                _statusBanner.value = "No in-scope domains detected in policy text. Check formatting."
                return@launch
            }
            val program = parsed.toResearchProgram(currentUserId, policyUrl)
            repository.addProgram(program).fold(
                onSuccess = {
                    _statusBanner.value = "Parsed '${program.name}' via ${parsed.parserSource} (${program.inScopeDomains.size} scope rules)."
                    repository.logAuditEvent(
                        "POLICY_PARSED",
                        program.name,
                        AuditOutcome.INFO,
                        "Parser=${parsed.parserSource}; Reward=${parsed.rewardType.name}; RPM=${parsed.maxRequestsPerMinute}"
                    )
                },
                onFailure = { err -> _statusBanner.value = err.message ?: "Failed to save parsed policy." }
            )
        }
    }

    fun addProgram(
        name: String,
        platform: ProgramPlatform,
        rewardType: RewardType,
        policyUrl: String,
        inScopeRaw: String,
        outOfScopeRaw: String,
        rpm: Long
    ) {
        val inScope = inScopeRaw.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }
        val outOfScope = outOfScopeRaw.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }
        val program = ResearchProgram(
            userId = currentUserId,
            name = name.trim(),
            platform = platform.name,
            rewardType = rewardType.name,
            policyUrl = policyUrl.trim(),
            inScopeDomains = inScope,
            outOfScopeDomains = outOfScope,
            maxRequestsPerMinute = rpm.coerceIn(1L, 120L)
        )
        viewModelScope.launch {
            repository.addProgram(program).fold(
                onSuccess = {
                    _statusBanner.value = "Saved program '${program.name}'."
                    repository.logAuditEvent(
                        "PROGRAM_ADDED",
                        program.name,
                        AuditOutcome.INFO,
                        "Platform=${platform.name}, Reward=${rewardType.name}, InScope=${inScope.size}"
                    )
                },
                onFailure = { err -> _statusBanner.value = err.message ?: "Failed to save program." }
            )
        }
    }

    fun toggleProgramApproval(program: ResearchProgram) {
        viewModelScope.launch {
            val nextApproved = !program.humanApproved
            repository.updateProgramApprovalAndFavorite(program.id, nextApproved, program.favorite)
                .onSuccess {
                    repository.logAuditEvent(
                        if (nextApproved) "HUMAN_APPROVAL_GRANTED" else "HUMAN_APPROVAL_REVOKED",
                        program.name,
                        AuditOutcome.INFO,
                        "Active probe gate set to humanApproved=$nextApproved."
                    )
                }
                .onFailure { _statusBanner.value = it.message ?: "Unable to update approval." }
        }
    }

    fun toggleProgramFavorite(program: ResearchProgram) {
        viewModelScope.launch {
            repository.updateProgramApprovalAndFavorite(program.id, program.humanApproved, !program.favorite)
                .onFailure { _statusBanner.value = it.message ?: "Unable to update favorite." }
        }
    }

    fun deleteProgram(program: ResearchProgram) {
        viewModelScope.launch {
            repository.deleteProgram(program.id).onSuccess {
                repository.logAuditEvent("PROGRAM_DELETED", program.name, AuditOutcome.INFO, "Removed from workspace.")
            }
        }
    }

    fun createManualFinding(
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
    ) {
        val finding = VulnerabilityFinding(
            userId = currentUserId,
            programId = programId,
            title = title.trim(),
            affectedAsset = affectedAsset.trim(),
            category = category.trim().ifEmpty { "Broken Access Control" },
            severity = FindingSeverity.MEDIUM.name,
            verificationStatus = VerificationStatus.UNVERIFIED.name,
            cvssScore = 5.3,
            summary = summary.trim(),
            reproductionSteps = reproductionSteps.trim(),
            safePoc = safePoc.trim(),
            actualResult = actualResult.trim(),
            expectedResult = expectedResult.trim(),
            impact = impact.trim(),
            evidence = evidence.trim(),
            remediation = remediation.trim()
        )
        viewModelScope.launch {
            repository.addFinding(finding).fold(
                onSuccess = {
                    _statusBanner.value = "Finding logged as UNVERIFIED (ready for 7-stage & CVSS review)."
                    repository.logAuditEvent("FINDING_CREATED", finding.title, AuditOutcome.INFO, finding.affectedAsset)
                },
                onFailure = { _statusBanner.value = it.message ?: "Failed to save finding." }
            )
        }
    }

    fun applyCvss4(finding: VulnerabilityFinding, metrics: Cvss4Metrics) {
        val calc = Cvss4Calculator.calculate(metrics)
        val updated = finding.copy(
            cvssScore = calc.score,
            severity = calc.severity.name,
            cvssVector = calc.vector,
            humanApprovedForExport = false
        )
        viewModelScope.launch {
            repository.updateFindingReportDetails(updated).onSuccess {
                _statusBanner.value = "Updated CVSS 4.0: ${calc.score} (${calc.severity.displayName})"
                repository.logAuditEvent("CVSS4_UPDATED", finding.title, AuditOutcome.INFO, calc.vector)
            }.onFailure { _statusBanner.value = it.message ?: "Failed to update CVSS." }
        }
    }

    fun runSevenStageAndCrossReview(
        finding: VulnerabilityFinding,
        program: ResearchProgram?,
        existingFindings: List<VulnerabilityFinding>
    ) {
        viewModelScope.launch {
            val stageReport = AnalysisPipeline.evaluateSevenStage(finding, program, existingFindings, scopeEngine)
            if (stageReport.stage4Verification == VerificationStatus.OUT_OF_SCOPE ||
                stageReport.stage4Verification == VerificationStatus.DUPLICATE
            ) {
                repository.updateFindingReview(
                    findingId = finding.id,
                    verificationStatus = stageReport.stage4Verification,
                    aiReviewNote = "7-Stage Gate: ${stageReport.stage2Context}. DuplicateOf=${stageReport.stage7DuplicateOfId ?: "None"}",
                    humanApprovedForExport = false
                )
                _statusBanner.value = "7-Stage flagged ${stageReport.stage4Verification.displayName}."
                return@launch
            }

            val crossReview = aiCoordinator.runCrossReview(
                primaryType = _primaryProvider.value,
                reviewerType = _reviewerProvider.value,
                subjectText = "Title: ${finding.title}\nAsset: ${finding.affectedAsset}\nEvidence: ${finding.evidence}\nActual: ${finding.actualResult}\nSteps: ${finding.reproductionSteps}"
            )
            crossReview.fold(
                onSuccess = { res ->
                    val nextStatus = when {
                        res.requiresManualReview -> VerificationStatus.MANUAL_REVIEW_REQUIRED
                        res.primarySummary.contains("FALSE_POSITIVE", ignoreCase = true) -> VerificationStatus.FALSE_POSITIVE
                        finding.evidence.length >= 10 && finding.reproductionSteps.length >= 15 -> VerificationStatus.CONFIRMED
                        else -> VerificationStatus.LIKELY
                    }
                    val note = "[${res.primaryProvider.displayName} vs ${res.reviewerProvider.displayName}] " +
                        "Agreed=${res.agreementDetected}. ${res.reviewerSummary.take(400)}"
                    repository.updateFindingReview(finding.id, nextStatus, note, false)
                    _statusBanner.value = "7-Stage & Cross-Review -> ${nextStatus.displayName}"
                    repository.logAuditEvent("FINDING_VERIFIED", finding.title, AuditOutcome.INFO, "Status=${nextStatus.name}")
                },
                onFailure = { err ->
                    _statusBanner.value = err.message ?: "Cross-review failed."
                }
            )
        }
    }

    fun updateFindingDetails(updated: VulnerabilityFinding) {
        viewModelScope.launch {
            repository.updateFindingReportDetails(updated.copy(humanApprovedForExport = false))
                .onSuccess { _statusBanner.value = "Updated finding details." }
                .onFailure { _statusBanner.value = it.message ?: "Failed to update finding." }
        }
    }

    fun setHumanExportApproval(
        finding: VulnerabilityFinding,
        approved: Boolean,
        program: ResearchProgram?,
        existingFindings: List<VulnerabilityFinding>
    ) {
        if (approved) {
            val qc = ReportQualityChecker.validate(finding, program, existingFindings, scopeEngine)
            if (!qc.passedBlockingChecks) {
                val firstIssue = qc.issues.firstOrNull { it.isBlocking }?.message ?: "Quality checks failed."
                _statusBanner.value = "Export approval blocked: $firstIssue"
                return
            }
        }
        viewModelScope.launch {
            repository.updateFindingReview(
                findingId = finding.id,
                verificationStatus = finding.statusEnum(),
                aiReviewNote = finding.aiReviewNote,
                humanApprovedForExport = approved
            ).onSuccess {
                _statusBanner.value = if (approved) "Report approved by human for manual export." else "Export approval revoked."
                repository.logAuditEvent(
                    if (approved) "REPORT_EXPORT_APPROVED" else "REPORT_EXPORT_REVOKED",
                    finding.title,
                    AuditOutcome.INFO,
                    "humanApprovedForExport=$approved"
                )
            }
        }
    }

    fun deleteFinding(finding: VulnerabilityFinding) {
        viewModelScope.launch {
            repository.deleteFinding(finding.id).onSuccess {
                _statusBanner.value = "Deleted finding '${finding.title}'."
                repository.logAuditEvent("FINDING_DELETED", finding.title, AuditOutcome.INFO, finding.affectedAsset)
            }
        }
    }

    fun evaluateSevenStageOnly(
        finding: VulnerabilityFinding,
        program: ResearchProgram?,
        existingFindings: List<VulnerabilityFinding>
    ): PipelineStageReport = AnalysisPipeline.evaluateSevenStage(finding, program, existingFindings, scopeEngine)

    fun checkReportQuality(
        finding: VulnerabilityFinding,
        program: ResearchProgram?,
        existingFindings: List<VulnerabilityFinding>
    ): ReportQualityResult = ReportQualityChecker.validate(finding, program, existingFindings, scopeEngine)

    fun generateMarkdownReport(finding: VulnerabilityFinding, program: ResearchProgram?): String {
        viewModelScope.launch {
            repository.logAuditEvent("REPORT_EXPORTED_MD", finding.title, AuditOutcome.INFO, "Generated Markdown report")
        }
        return ReportExporter.toMarkdown(finding, program)
    }

    fun generateHtmlReport(finding: VulnerabilityFinding, program: ResearchProgram?): String {
        viewModelScope.launch {
            repository.logAuditEvent("REPORT_EXPORTED_HTML", finding.title, AuditOutcome.INFO, "Generated HTML report")
        }
        return ReportExporter.toHtml(finding, program)
    }

    fun selectPrimaryProvider(provider: AiProviderType) { _primaryProvider.value = provider }
    fun selectReviewerProvider(provider: AiProviderType) { _reviewerProvider.value = provider }

    fun testAiBrainConnectivity(
        samplePolicyText: String,
        role: AgentRole,
        language: AppLanguage = AppLanguage.BN
    ) {
        val provider = _primaryProvider.value
        viewModelScope.launch {
            val request = AiAnalysisRequest(
                role = role,
                instruction = "Respond in ${language.aiInstructionName}. Summarize authorized scope, key restrictions, root cause if vulnerability data is provided, and recommended safe passive checks & fixes concisely in bullet points.",
                untrustedTargetData = samplePolicyText
            )
            aiCoordinator.streamWithProvider(provider, request).collect { event ->
                when (event) {
                    AiStreamEvent.Loading -> _aiState.value = AiWorkspaceState.Loading
                    is AiStreamEvent.Streaming -> _aiState.value = AiWorkspaceState.Streaming(event.text, event.provider)
                    is AiStreamEvent.Completed -> {
                        _aiState.value = AiWorkspaceState.Success(event.text, event.provider, event.modelUsed)
                        repository.logAuditEvent("AI_AGENT_RUN", "${role.name} (${event.modelUsed})", AuditOutcome.INFO, "Completed ${event.provider.displayName}.")
                    }
                    is AiStreamEvent.Error -> _aiState.value = AiWorkspaceState.Error(event.message)
                }
            }
        }
    }

    fun runDualModelCrossReview(observation: String) {
        viewModelScope.launch {
            _aiState.value = AiWorkspaceState.Loading
            aiCoordinator.runCrossReview(_primaryProvider.value, _reviewerProvider.value, observation).fold(
                onSuccess = { review ->
                    _aiState.value = AiWorkspaceState.CrossReviewed(review)
                    repository.logAuditEvent(
                        "AI_CROSS_REVIEW",
                        "${review.primaryProvider.name} vs ${review.reviewerProvider.name}",
                        if (review.requiresManualReview) AuditOutcome.BLOCKED else AuditOutcome.ALLOWED,
                        if (review.requiresManualReview) "Disagreement detected; MANUAL_REVIEW_REQUIRED." else "Models aligned."
                    )
                },
                onFailure = { err -> _aiState.value = AiWorkspaceState.Error(err.message ?: "Cross-review failed.") }
            )
        }
    }

    fun providerAvailability(): List<Pair<AiProviderType, Boolean>> {
        _vaultRefreshCounter.value
        return aiCoordinator.providerStatusList()
    }

    fun saveVaultKey(slot: SecretKeySlot, value: String) {
        keyVault.saveSecret(slot, value)
        _vaultRefreshCounter.update { it + 1 }
        _statusBanner.value = "${slot.label} updated in encrypted local vault."
        viewModelScope.launch {
            repository.logAuditEvent("KEY_VAULT_UPDATED", slot.name, AuditOutcome.INFO, "Secret stored locally (redacted).")
        }
    }

    fun deleteVaultKey(slot: SecretKeySlot) {
        keyVault.deleteSecret(slot)
        _vaultRefreshCounter.update { it + 1 }
        _statusBanner.value = "${slot.label} removed from vault."
    }

    fun maskedKeyPreview(slot: SecretKeySlot): String {
        _vaultRefreshCounter.value
        return keyVault.maskedPreview(slot)
    }

    private fun unwrapFirestoreOrThrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private companion object {
        const val TAG = "DashboardVM"
    }
}
