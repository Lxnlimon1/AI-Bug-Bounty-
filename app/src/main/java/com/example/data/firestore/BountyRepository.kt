package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.AuditOutcome
import com.example.domain.model.ProgramPlatform
import com.example.domain.model.ResearchProgram
import com.example.domain.model.RewardType
import com.example.domain.model.ScanJob
import com.example.domain.model.ScanJobStatus
import com.example.domain.model.VerificationStatus
import com.example.domain.model.VulnerabilityFinding
import com.example.security.isFirebaseInitialized
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import java.util.UUID

class BountyRepository(
    private val dbProvider: () -> FirebaseFirestore,
    private val authProvider: () -> FirebaseAuth = { Firebase.auth },
    private val useLocalFallback: Boolean = false
) {
    private val db: FirebaseFirestore by lazy(dbProvider)
    private val auth: FirebaseAuth by lazy(authProvider)

    private val localPrograms = MutableStateFlow<List<ResearchProgram>>(emptyList())
    private val localFindings = MutableStateFlow<List<VulnerabilityFinding>>(emptyList())
    private val localScanJobs = MutableStateFlow<List<ScanJob>>(emptyList())
    private val localAuditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())

    constructor(db: FirebaseFirestore, auth: FirebaseAuth = Firebase.auth) : this(
        dbProvider = { db },
        authProvider = { auth },
        useLocalFallback = false
    )

    constructor(context: Context) : this(
        dbProvider = {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        },
        useLocalFallback = !isFirebaseInitialized(context.applicationContext)
    )

    private fun requireUserId(): String {
        if (useLocalFallback) return LOCAL_RESEARCHER_UID
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    fun observePrograms(userId: String): Flow<List<ResearchProgram>> {
        if (useLocalFallback) return localPrograms.asStateFlow()
        return flow {
            val (uid, firestore) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val currentUid = requireUserId()
                check(currentUid == userId) { "Signed-in user mismatch." }
                currentUid to db
            }
            val path = "users/$uid/programs"
            emitAll(
                firestore.collection("users").document(uid).collection("programs")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            ResearchProgram::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.favorite }
                    }
                    .catch { error ->
                        unwrapAndLog(error, OperationType.LIST, path, uid)
                        throw error
                    }
            )
        }
    }

    fun observeFindings(userId: String): Flow<List<VulnerabilityFinding>> {
        if (useLocalFallback) return localFindings.asStateFlow()
        return flow {
            val (uid, firestore) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val currentUid = requireUserId()
                check(currentUid == userId) { "Signed-in user mismatch." }
                currentUid to db
            }
            val path = "users/$uid/findings"
            emitAll(
                firestore.collection("users").document(uid).collection("findings")
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            VulnerabilityFinding::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    .catch { error ->
                        unwrapAndLog(error, OperationType.LIST, path, uid)
                        throw error
                    }
            )
        }
    }

    fun observeScanJobs(userId: String): Flow<List<ScanJob>> {
        if (useLocalFallback) return localScanJobs.asStateFlow()
        return flow {
            val (uid, firestore) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val currentUid = requireUserId()
                check(currentUid == userId) { "Signed-in user mismatch." }
                currentUid to db
            }
            val path = "users/$uid/scan_jobs"
            emitAll(
                firestore.collection("users").document(uid).collection("scan_jobs")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(30)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            ScanJob::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    .catch { error ->
                        unwrapAndLog(error, OperationType.LIST, path, uid)
                        throw error
                    }
            )
        }
    }

    fun observeAuditLogs(userId: String): Flow<List<AuditLogEntry>> {
        if (useLocalFallback) return localAuditLogs.asStateFlow()
        return flow {
            val (uid, firestore) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val currentUid = requireUserId()
                check(currentUid == userId) { "Signed-in user mismatch." }
                currentUid to db
            }
            val path = "users/$uid/audit_logs"
            emitAll(
                firestore.collection("users").document(uid).collection("audit_logs")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(60)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            AuditLogEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    .catch { error ->
                        unwrapAndLog(error, OperationType.LIST, path, uid)
                        throw error
                    }
            )
        }
    }

    suspend fun addProgram(program: ResearchProgram): Result<String> {
        if (useLocalFallback) {
            require(program.name.trim().isNotEmpty()) { "Program name cannot be blank." }
            val newId = program.id.ifBlank { UUID.randomUUID().toString() }
            val saved = program.copy(id = newId, userId = LOCAL_RESEARCHER_UID)
            localPrograms.update { list -> (list + saved).sortedByDescending { it.favorite } }
            return Result.success(newId)
        }
        var path = "users/unknown/programs"
        return try {
            val uid = requireUserId()
            require(program.name.trim().isNotEmpty()) { "Program name cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("programs").document()
            path = docRef.path
            docRef.set(program.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProgramApprovalAndFavorite(
        programId: String,
        humanApproved: Boolean,
        favorite: Boolean
    ): Result<Unit> {
        if (useLocalFallback) {
            localPrograms.update { list ->
                list.map {
                    if (it.id == programId) it.copy(humanApproved = humanApproved, favorite = favorite) else it
                }.sortedByDescending { it.favorite }
            }
            return Result.success(Unit)
        }
        var path = "users/unknown/programs/$programId"
        return try {
            val uid = requireUserId()
            require(programId.isNotBlank()) { "Program ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("programs").document(programId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "humanApproved" to humanApproved,
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProgram(programId: String): Result<Unit> {
        if (useLocalFallback) {
            localPrograms.update { list -> list.filterNot { it.id == programId } }
            return Result.success(Unit)
        }
        var path = "users/unknown/programs/$programId"
        return try {
            val uid = requireUserId()
            require(programId.isNotBlank()) { "Program ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("programs").document(programId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addFinding(finding: VulnerabilityFinding): Result<String> {
        if (useLocalFallback) {
            require(finding.programId.isNotBlank()) { "Finding requires a valid programId." }
            val newId = finding.id.ifBlank { UUID.randomUUID().toString() }
            val saved = finding.copy(id = newId, userId = LOCAL_RESEARCHER_UID)
            localFindings.update { list -> listOf(saved) + list }
            return Result.success(newId)
        }
        var path = "users/unknown/findings"
        return try {
            val uid = requireUserId()
            require(finding.programId.isNotBlank()) { "Finding requires a valid programId." }
            val docRef = db.collection("users").document(uid).collection("findings").document()
            path = docRef.path
            docRef.set(finding.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFindingReview(
        findingId: String,
        verificationStatus: VerificationStatus,
        aiReviewNote: String,
        humanApprovedForExport: Boolean
    ): Result<Unit> {
        if (useLocalFallback) {
            localFindings.update { list ->
                list.map {
                    if (it.id == findingId) {
                        it.copy(
                            verificationStatus = verificationStatus.name,
                            aiReviewNote = aiReviewNote.trim().take(2000),
                            humanApprovedForExport = humanApprovedForExport
                        )
                    } else it
                }
            }
            return Result.success(Unit)
        }
        var path = "users/unknown/findings/$findingId"
        return try {
            val uid = requireUserId()
            require(findingId.isNotBlank()) { "Finding ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("findings").document(findingId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "verificationStatus" to verificationStatus.name,
                    "aiReviewNote" to aiReviewNote.trim().take(2000),
                    "humanApprovedForExport" to humanApprovedForExport,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFindingReportDetails(
        finding: VulnerabilityFinding
    ): Result<Unit> {
        if (useLocalFallback) {
            localFindings.update { list ->
                list.map { if (it.id == finding.id) finding else it }
            }
            return Result.success(Unit)
        }
        var path = "users/unknown/findings/${finding.id}"
        return try {
            val uid = requireUserId()
            require(finding.id.isNotBlank()) { "Finding ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("findings").document(finding.id)
            path = docRef.path
            docRef.update(
                mapOf(
                    "title" to finding.title.trim().take(160),
                    "affectedAsset" to finding.affectedAsset.trim().take(300),
                    "category" to finding.category.trim().take(80),
                    "severity" to finding.severityEnum().name,
                    "verificationStatus" to finding.statusEnum().name,
                    "cvssScore" to finding.cvssScore.coerceIn(0.0, 10.0),
                    "cvssVector" to finding.cvssVector.trim().take(160),
                    "summary" to finding.summary.trim().take(4000),
                    "preconditions" to finding.preconditions.trim().take(2000),
                    "reproductionSteps" to finding.reproductionSteps.trim().take(4000),
                    "safePoc" to finding.safePoc.trim().take(4000),
                    "actualResult" to finding.actualResult.trim().take(2000),
                    "expectedResult" to finding.expectedResult.trim().take(2000),
                    "impact" to finding.impact.trim().take(4000),
                    "evidence" to finding.evidence.trim().take(4000),
                    "remediation" to finding.remediation.trim().take(4000),
                    "aiReviewNote" to finding.aiReviewNote.trim().take(2000),
                    "humanApprovedForExport" to finding.humanApprovedForExport,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFinding(findingId: String): Result<Unit> {
        if (useLocalFallback) {
            localFindings.update { list -> list.filterNot { it.id == findingId } }
            return Result.success(Unit)
        }
        var path = "users/unknown/findings/$findingId"
        return try {
            val uid = requireUserId()
            require(findingId.isNotBlank()) { "Finding ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("findings").document(findingId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createScanJob(job: ScanJob): Result<String> {
        if (useLocalFallback) {
            val newId = job.id.ifBlank { UUID.randomUUID().toString() }
            val saved = job.copy(id = newId, userId = LOCAL_RESEARCHER_UID)
            localScanJobs.update { list -> (listOf(saved) + list).take(30) }
            return Result.success(newId)
        }
        var path = "users/unknown/scan_jobs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("scan_jobs").document()
            path = docRef.path
            docRef.set(job.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateScanJob(
        jobId: String,
        status: ScanJobStatus,
        findingsDetected: Long,
        summary: String
    ): Result<Unit> {
        if (useLocalFallback) {
            localScanJobs.update { list ->
                list.map {
                    if (it.id == jobId) {
                        it.copy(
                            status = status.name,
                            findingsDetected = findingsDetected.coerceIn(0L, 500L),
                            summary = summary.trim().take(2000)
                        )
                    } else it
                }
            }
            return Result.success(Unit)
        }
        var path = "users/unknown/scan_jobs/$jobId"
        return try {
            val uid = requireUserId()
            require(jobId.isNotBlank()) { "Job ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("scan_jobs").document(jobId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "findingsDetected" to findingsDetected.coerceIn(0L, 500L),
                    "summary" to summary.trim().take(2000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logAuditEvent(
        action: String,
        target: String,
        outcome: AuditOutcome,
        details: String
    ): Result<Unit> {
        if (useLocalFallback) {
            val entry = AuditLogEntry(
                id = UUID.randomUUID().toString(),
                userId = LOCAL_RESEARCHER_UID,
                action = action,
                target = target,
                outcome = outcome.name,
                details = details
            )
            localAuditLogs.update { list -> (listOf(entry) + list).take(60) }
            return Result.success(Unit)
        }
        var path = "users/unknown/audit_logs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("audit_logs").document()
            path = docRef.path
            val entry = AuditLogEntry(
                userId = uid,
                action = action,
                target = target,
                outcome = outcome.name,
                details = details
            )
            docRef.set(entry.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureSafeLabStarter(userId: String): Result<Unit> {
        if (useLocalFallback) {
            if (localPrograms.value.isEmpty()) {
                val safeLab = ResearchProgram(
                    id = "safe_lab_starter",
                    userId = LOCAL_RESEARCHER_UID,
                    name = "OWASP Juice Shop (Local Safe Lab)",
                    platform = ProgramPlatform.SAFE_LAB.name,
                    rewardType = RewardType.VDP_NO_BOUNTY.name,
                    policyUrl = "https://owasp.org/www-project-juice-shop/",
                    inScopeDomains = listOf("localhost", "demo.owasp-juice.shop"),
                    outOfScopeDomains = listOf("admin.internal.local"),
                    permittedTechniques = listOf("PASSIVE_HEADERS", "PASSIVE_TLS", "PASSIVE_CONFIG", "API_AUTH_REVIEW"),
                    prohibitedTechniques = listOf("DOS", "DESTRUCTIVE", "CREDENTIAL_STUFFING", "PHISHING"),
                    maxRequestsPerMinute = 20L,
                    favorite = true,
                    humanApproved = false
                )
                addProgram(safeLab)
                logAuditEvent(
                    action = "SAFE_LAB_INITIALIZED",
                    target = "OWASP Juice Shop (Local Safe Lab)",
                    outcome = AuditOutcome.INFO,
                    details = "Initialized local standalone research workspace."
                )
            }
            return Result.success(Unit)
        }
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val existing = db.collection("users").document(uid).collection("programs")
                .limit(1)
                .get()
                .await()
            if (existing.isEmpty) {
                val safeLab = ResearchProgram(
                    userId = uid,
                    name = "OWASP Juice Shop (Local Safe Lab)",
                    platform = ProgramPlatform.SAFE_LAB.name,
                    rewardType = RewardType.VDP_NO_BOUNTY.name,
                    policyUrl = "https://owasp.org/www-project-juice-shop/",
                    inScopeDomains = listOf("localhost", "demo.owasp-juice.shop"),
                    outOfScopeDomains = listOf("admin.internal.local"),
                    permittedTechniques = listOf("PASSIVE_HEADERS", "PASSIVE_TLS", "PASSIVE_CONFIG", "API_AUTH_REVIEW"),
                    prohibitedTechniques = listOf("DOS", "DESTRUCTIVE", "CREDENTIAL_STUFFING", "PHISHING"),
                    maxRequestsPerMinute = 20L,
                    favorite = true,
                    humanApproved = false
                )
                addProgram(safeLab)
                logAuditEvent(
                    action = "SAFE_LAB_INITIALIZED",
                    target = "OWASP Juice Shop (Local Safe Lab)",
                    outcome = AuditOutcome.INFO,
                    details = "Created local Safe Lab profile with passive defaults and humanApproved=false."
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/programs")
            Result.failure(e)
        }
    }

    private fun unwrapAndLog(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    private companion object {
        const val LOCAL_RESEARCHER_UID = "local_researcher"
    }
}
