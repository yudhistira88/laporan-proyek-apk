package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ProjectRepository
import com.example.model.Project
import com.example.model.ProjectReport
import com.example.model.ProjectStatus
import com.example.model.ReportStatus
import com.example.model.ReportType
import com.example.model.WeatherCondition
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class SelectedProjectKey(
    val projectId: String,
    val contractorUserId: String,
    val ownerEmail: String,
    val isOwnerView: Boolean
)

class LaporProViewModel(
    private val repository: ProjectRepository,
    val currentUserId: String,
    val currentUserEmail: String?,
    val emailVerified: Boolean,
    val currentUserName: String
) : ViewModel() {

    private val _selectedProjectKey = MutableStateFlow<SelectedProjectKey?>(null)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val contractorProjectsState: StateFlow<UiState<List<Project>>> =
        repository.observeContractorProjects(currentUserId)
            .toUiStateFlow("Gagal memuat daftar proyek.")

    val ownerProjectsState: StateFlow<UiState<List<Project>>> =
        repository.observeOwnerProjects(currentUserEmail, emailVerified)
            .toUiStateFlow("Gagal memuat proyek Owner.")

    val allReportsState: StateFlow<UiState<List<ProjectReport>>> =
        repository.observeAllContractorReports(currentUserId)
            .toUiStateFlow("Gagal memuat daftar laporan.")

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedProjectReportsState: StateFlow<UiState<List<ProjectReport>>> =
        _selectedProjectKey
            .flatMapLatest { key ->
                if (key == null) {
                    flowOf(emptyList())
                } else {
                    repository.observeProjectReports(
                        projectId = key.projectId,
                        contractorUserId = key.contractorUserId,
                        ownerEmail = key.ownerEmail,
                        isOwnerView = key.isOwnerView
                    )
                }
            }
            .toUiStateFlow("Gagal memuat laporan proyek.")

    fun selectProject(project: Project) {
        val isOwnerView = project.userId != currentUserId
        _selectedProjectKey.value = SelectedProjectKey(
            projectId = project.id,
            contractorUserId = project.userId,
            ownerEmail = project.ownerEmail,
            isOwnerView = isOwnerView
        )
    }

    fun clearMessage() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun createProject(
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
        targetEndDate: String,
        onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createProject(
                contractorName = contractorName,
                name = name,
                clientName = clientName,
                ownerEmail = ownerEmail,
                location = location,
                contractValue = contractValue,
                overallProgress = overallProgress,
                plannedProgress = plannedProgress,
                status = status,
                startDate = startDate,
                targetEndDate = targetEndDate
            )
            _isBusy.value = false
            result.onSuccess { newId ->
                _snackbarMessage.value = "Proyek \"$name\" berhasil dibuat."
                onSuccess(newId)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal membuat proyek."
            }
        }
    }

    fun updateProject(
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
        targetEndDate: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateProject(
                existingProject = existingProject,
                contractorName = contractorName,
                name = name,
                clientName = clientName,
                ownerEmail = ownerEmail,
                location = location,
                contractValue = contractValue,
                overallProgress = overallProgress,
                plannedProgress = plannedProgress,
                status = status,
                startDate = startDate,
                targetEndDate = targetEndDate
            )
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Data proyek diperbarui."
                onSuccess()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal memperbarui proyek."
            }
        }
    }

    fun deleteProject(project: Project, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteProject(project)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Proyek dihapus."
                onSuccess()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menghapus proyek."
            }
        }
    }

    fun saveReport(
        project: Project,
        editingReport: ProjectReport?,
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
        localPhotoUri: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (editingReport == null) {
                repository.createReport(
                    project = project,
                    reportType = reportType,
                    periodLabel = periodLabel,
                    reportDate = reportDate,
                    weather = weather,
                    workerCount = workerCount,
                    progressPercent = progressPercent,
                    plannedPercent = plannedPercent,
                    costSpent = costSpent,
                    workSummary = workSummary,
                    materialsNote = materialsNote,
                    issuesNote = issuesNote,
                    nextPlan = nextPlan,
                    safetyNote = safetyNote,
                    status = status,
                    localPhotoUri = localPhotoUri
                ).map { Unit }
            } else {
                repository.updateDraftReport(
                    project = project,
                    existingReport = editingReport,
                    periodLabel = periodLabel,
                    reportDate = reportDate,
                    weather = weather,
                    workerCount = workerCount,
                    progressPercent = progressPercent,
                    plannedPercent = plannedPercent,
                    costSpent = costSpent,
                    workSummary = workSummary,
                    materialsNote = materialsNote,
                    issuesNote = issuesNote,
                    nextPlan = nextPlan,
                    safetyNote = safetyNote,
                    status = status,
                    localPhotoUri = localPhotoUri
                )
            }
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = if (status == ReportStatus.SENT) {
                    "Laporan disimpan & ditandai Terkirim ke Owner."
                } else {
                    "Draf laporan berhasil disimpan."
                }
                onSuccess()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menyimpan laporan."
            }
        }
    }

    fun markReportAsSent(projectId: String, report: ProjectReport, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.markReportAsSent(projectId, report)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Laporan ditandai Terkirim ke Owner."
                onComplete()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal mengubah status laporan."
            }
        }
    }

    fun deleteReport(project: Project, report: ProjectReport, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteReport(project, report)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Laporan dihapus."
                onSuccess()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menghapus laporan."
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(fallbackMessage: String): StateFlow<UiState<T>> {
        return this
            .map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackMessage, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    private companion object {
        const val TAG = "LaporProVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
