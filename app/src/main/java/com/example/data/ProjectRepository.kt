package com.example.data

import android.content.Context
import com.example.R
import com.example.model.Project
import com.example.model.ProjectReport
import com.example.model.ProjectStatus
import com.example.model.ReportStatus
import com.example.model.ReportType
import com.example.model.WeatherCondition
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProjectRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Anda harus masuk dengan Google terlebih dahulu.")

    fun observeContractorProjects(userId: String): Flow<List<Project>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "projects"
        return db.collection(path)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    fun observeOwnerProjects(ownerEmail: String?, emailVerified: Boolean): Flow<List<Project>> {
        val cleanEmail = ownerEmail?.trim().orEmpty()
        if (cleanEmail.isBlank() || !emailVerified) return flowOf(emptyList())
        val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
        val path = "projects"
        return db.collection(path)
            .whereEqualTo("ownerEmail", cleanEmail)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.userId != uid }
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                throw error
            }
    }

    fun observeAllContractorReports(userId: String): Flow<List<ProjectReport>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "collectionGroup/reports"
        return db.collectionGroup("reports")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ProjectReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                throw error
            }
    }

    fun observeProjectReports(
        projectId: String,
        contractorUserId: String,
        ownerEmail: String?,
        isOwnerView: Boolean
    ): Flow<List<ProjectReport>> {
        if (projectId.isBlank()) return flowOf(emptyList())
        val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
        val path = "projects/$projectId/reports"
        val baseCollection = db.collection("projects").document(projectId).collection("reports")
        val query = if (isOwnerView && !ownerEmail.isNullOrBlank()) {
            baseCollection.whereEqualTo("ownerEmail", ownerEmail.trim())
        } else {
            baseCollection.whereEqualTo("userId", contractorUserId)
        }
        return query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(ProjectReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                throw error
            }
    }

    suspend fun createProject(
        contractorName: String,
        name: String,
        clientName: String,
        ownerEmail: String,
        location: String,
        contractValue: Long,
        overallProgress: Long,
        plannedProgress: Long,
        status: ProjectStatus,
        startDate: String,
        targetEndDate: String
    ): Result<String> {
        var docPath = "projects"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanClient = clientName.trim()
            val cleanContractor = contractorName.trim().ifBlank { "Kontraktor" }
            val cleanLocation = location.trim().ifBlank { "-" }
            val cleanOwnerEmail = ownerEmail.trim().lowercase()
            require(cleanName.length in 2..120) { "Nama proyek minimal 2 karakter." }
            require(cleanClient.length in 2..100) { "Nama Owner minimal 2 karakter." }
            require(cleanOwnerEmail.length <= 120) { "Email Owner terlalu panjang." }
            require(contractValue >= 0L) { "Nilai kontrak tidak boleh negatif." }
            val clampedProgress = overallProgress.coerceIn(0L, 100L)
            val clampedPlanned = plannedProgress.coerceIn(0L, 100L)

            val docRef = db.collection("projects").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "contractorName" to cleanContractor.take(100),
                "name" to cleanName,
                "clientName" to cleanClient,
                "ownerEmail" to cleanOwnerEmail,
                "location" to cleanLocation.take(160),
                "contractValue" to contractValue,
                "overallProgress" to clampedProgress,
                "plannedProgress" to clampedPlanned,
                "status" to status.name,
                "startDate" to startDate.trim().ifBlank { "-" }.take(30),
                "targetEndDate" to targetEndDate.trim().ifBlank { "-" }.take(30),
                "dailyCount" to 0L,
                "weeklyCount" to 0L,
                "monthlyCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(
        existingProject: Project,
        contractorName: String,
        name: String,
        clientName: String,
        ownerEmail: String,
        location: String,
        contractValue: Long,
        overallProgress: Long,
        plannedProgress: Long,
        status: ProjectStatus,
        startDate: String,
        targetEndDate: String
    ): Result<Unit> {
        val projectId = existingProject.id
        val docPath = "projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "ID proyek tidak valid." }
            check(existingProject.userId == uid) { "Hanya kontraktor pembuat yang dapat mengubah proyek." }
            val cleanName = name.trim()
            val cleanClient = clientName.trim()
            val cleanContractor = contractorName.trim().ifBlank { "Kontraktor" }
            val cleanLocation = location.trim().ifBlank { "-" }
            val cleanOwnerEmail = ownerEmail.trim().lowercase()
            require(cleanName.length in 2..120) { "Nama proyek minimal 2 karakter." }
            require(cleanClient.length in 2..100) { "Nama Owner minimal 2 karakter." }
            require(cleanOwnerEmail.length <= 120) { "Email Owner terlalu panjang." }

            val projectRef = db.collection("projects").document(projectId)
            val batch = db.batch()
            batch.update(
                projectRef,
                mapOf(
                    "contractorName" to cleanContractor.take(100),
                    "name" to cleanName,
                    "clientName" to cleanClient,
                    "ownerEmail" to cleanOwnerEmail,
                    "location" to cleanLocation.take(160),
                    "contractValue" to contractValue.coerceAtLeast(0L),
                    "overallProgress" to overallProgress.coerceIn(0L, 100L),
                    "plannedProgress" to plannedProgress.coerceIn(0L, 100L),
                    "status" to status.name,
                    "startDate" to startDate.trim().ifBlank { "-" }.take(30),
                    "targetEndDate" to targetEndDate.trim().ifBlank { "-" }.take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Keep denormalized ownerEmail / projectName / clientName in sync on child reports
            val metadataChanged = cleanOwnerEmail != existingProject.ownerEmail ||
                cleanName != existingProject.name ||
                cleanClient != existingProject.clientName
            if (metadataChanged) {
                val reportsSnapshot = projectRef.collection("reports")
                    .whereEqualTo("userId", uid)
                    .get()
                    .await()
                reportsSnapshot.documents.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "ownerEmail" to cleanOwnerEmail,
                            "projectName" to cleanName,
                            "clientName" to cleanClient,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(project: Project): Result<Unit> {
        val docPath = "projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "ID proyek tidak valid." }
            check(project.userId == uid) { "Hanya kontraktor pembuat yang dapat menghapus proyek." }
            val projectRef = db.collection("projects").document(project.id)
            val reports = projectRef.collection("reports")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            val batch = db.batch()
            reports.documents.forEach { batch.delete(it.reference) }
            batch.delete(projectRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createReport(
        project: Project,
        reportType: ReportType,
        periodLabel: String,
        reportDate: String,
        weather: WeatherCondition,
        workerCount: Long,
        progressPercent: Long,
        plannedPercent: Long,
        costSpent: Long,
        workSummary: String,
        materialsNote: String,
        issuesNote: String,
        nextPlan: String,
        safetyNote: String,
        status: ReportStatus,
        localPhotoUri: String?
    ): Result<String> {
        var docPath = "projects/${project.id}/reports"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "ID proyek tidak valid." }
            check(project.userId == uid) { "Hanya kontraktor pembuat yang dapat menambah laporan." }
            val cleanPeriod = periodLabel.trim()
            val cleanSummary = workSummary.trim()
            require(cleanPeriod.length in 2..100) { "Label periode minimal 2 karakter." }
            require(cleanSummary.length in 2..2000) { "Ringkasan pekerjaan minimal 2 karakter." }

            val projectRef = db.collection("projects").document(project.id)
            val reportRef = projectRef.collection("reports").document()
            docPath = reportRef.path

            val clampedActual = progressPercent.coerceIn(0L, 100L)
            val clampedPlanned = plannedPercent.coerceIn(0L, 100L)
            val cleanPhoto = localPhotoUri?.trim()?.takeIf { it.isNotEmpty() && it.length <= 500 }

            val reportPayload = buildMap<String, Any> {
                put("userId", uid)
                put("ownerEmail", project.ownerEmail)
                put("projectId", project.id)
                put("projectName", project.name)
                put("clientName", project.clientName)
                put("reportType", reportType.name)
                put("periodLabel", cleanPeriod)
                put("reportDate", reportDate.trim().ifBlank { "-" }.take(30))
                put("weather", weather.name)
                put("workerCount", workerCount.coerceIn(0L, 10000L))
                put("progressPercent", clampedActual)
                put("plannedPercent", clampedPlanned)
                put("costSpent", costSpent.coerceAtLeast(0L))
                put("workSummary", cleanSummary)
                put("materialsNote", materialsNote.trim().take(1000))
                put("issuesNote", issuesNote.trim().take(1000))
                put("nextPlan", nextPlan.trim().take(1000))
                put("safetyNote", safetyNote.trim().take(500))
                put("status", status.name)
                if (cleanPhoto != null) {
                    put("localPhotoUri", cleanPhoto)
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val updatedStatus = when {
                clampedActual >= 100L -> ProjectStatus.COMPLETED.name
                clampedActual < clampedPlanned - 10L -> ProjectStatus.DELAYED.name
                else -> project.status
            }

            val projectSyncMap = mutableMapOf<String, Any>(
                "overallProgress" to clampedActual,
                "plannedProgress" to clampedPlanned,
                "status" to updatedStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            when (reportType) {
                ReportType.DAILY -> projectSyncMap["dailyCount"] = FieldValue.increment(1L)
                ReportType.WEEKLY -> projectSyncMap["weeklyCount"] = FieldValue.increment(1L)
                ReportType.MONTHLY -> projectSyncMap["monthlyCount"] = FieldValue.increment(1L)
            }

            val batch = db.batch()
            batch.set(reportRef, reportPayload)
            batch.update(projectRef, projectSyncMap)
            batch.commit().await()
            Result.success(reportRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDraftReport(
        project: Project,
        existingReport: ProjectReport,
        periodLabel: String,
        reportDate: String,
        weather: WeatherCondition,
        workerCount: Long,
        progressPercent: Long,
        plannedPercent: Long,
        costSpent: Long,
        workSummary: String,
        materialsNote: String,
        issuesNote: String,
        nextPlan: String,
        safetyNote: String,
        status: ReportStatus,
        localPhotoUri: String?
    ): Result<Unit> {
        val docPath = "projects/${project.id}/reports/${existingReport.id}"
        return try {
            val uid = requireUserId()
            check(existingReport.userId == uid) { "Anda tidak memiliki izin mengubah laporan ini." }
            check(existingReport.statusEnum == ReportStatus.DRAFT) {
                "Laporan yang sudah dikirim ke Owner bersifat final."
            }
            val cleanPeriod = periodLabel.trim()
            val cleanSummary = workSummary.trim()
            require(cleanPeriod.length in 2..100) { "Label periode minimal 2 karakter." }
            require(cleanSummary.length in 2..2000) { "Ringkasan pekerjaan minimal 2 karakter." }

            val clampedActual = progressPercent.coerceIn(0L, 100L)
            val clampedPlanned = plannedPercent.coerceIn(0L, 100L)
            val cleanPhoto = localPhotoUri?.trim()?.takeIf { it.isNotEmpty() && it.length <= 500 }

            val projectRef = db.collection("projects").document(project.id)
            val reportRef = projectRef.collection("reports").document(existingReport.id)

            val updateMap = mutableMapOf<String, Any>(
                "periodLabel" to cleanPeriod,
                "reportDate" to reportDate.trim().ifBlank { "-" }.take(30),
                "weather" to weather.name,
                "workerCount" to workerCount.coerceIn(0L, 10000L),
                "progressPercent" to clampedActual,
                "plannedPercent" to clampedPlanned,
                "costSpent" to costSpent.coerceAtLeast(0L),
                "workSummary" to cleanSummary,
                "materialsNote" to materialsNote.trim().take(1000),
                "issuesNote" to issuesNote.trim().take(1000),
                "nextPlan" to nextPlan.trim().take(1000),
                "safetyNote" to safetyNote.trim().take(500),
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhoto != null) {
                updateMap["localPhotoUri"] = cleanPhoto
            } else if (existingReport.localPhotoUri != null) {
                updateMap["localPhotoUri"] = FieldValue.delete()
            }

            val updatedProjectStatus = when {
                clampedActual >= 100L -> ProjectStatus.COMPLETED.name
                clampedActual < clampedPlanned - 10L -> ProjectStatus.DELAYED.name
                else -> project.status
            }

            val batch = db.batch()
            batch.update(reportRef, updateMap)
            batch.update(
                projectRef,
                mapOf(
                    "overallProgress" to clampedActual,
                    "plannedProgress" to clampedPlanned,
                    "status" to updatedProjectStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markReportAsSent(projectId: String, report: ProjectReport): Result<Unit> {
        val docPath = "projects/$projectId/reports/${report.id}"
        return try {
            val uid = requireUserId()
            check(report.userId == uid) { "Hanya kontraktor pembuat yang dapat mengirim laporan." }
            if (report.statusEnum == ReportStatus.SENT) return Result.success(Unit)
            db.collection("projects").document(projectId)
                .collection("reports").document(report.id)
                .update(
                    mapOf(
                        "status" to ReportStatus.SENT.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReport(project: Project, report: ProjectReport): Result<Unit> {
        val docPath = "projects/${project.id}/reports/${report.id}"
        return try {
            val uid = requireUserId()
            check(report.userId == uid) { "Hanya kontraktor pembuat yang dapat menghapus laporan." }
            val projectRef = db.collection("projects").document(project.id)
            val reportRef = projectRef.collection("reports").document(report.id)

            val projectSyncMap = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            when (report.typeEnum) {
                ReportType.DAILY -> projectSyncMap["dailyCount"] = (project.dailyCount - 1L).coerceAtLeast(0L)
                ReportType.WEEKLY -> projectSyncMap["weeklyCount"] = (project.weeklyCount - 1L).coerceAtLeast(0L)
                ReportType.MONTHLY -> projectSyncMap["monthlyCount"] = (project.monthlyCount - 1L).coerceAtLeast(0L)
            }

            val batch = db.batch()
            batch.delete(reportRef)
            batch.update(projectRef, projectSyncMap)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
