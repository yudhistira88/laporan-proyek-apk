package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.ProjectRepository
import com.example.model.ReportType
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProjectDetailScreen
import com.example.ui.screens.ProjectFormScreen
import com.example.ui.screens.ReportDetailScreen
import com.example.ui.screens.ReportEditorScreen
import com.example.ui.theme.LaporProTheme
import com.example.viewmodel.LaporProViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_HOME = "home"
const val ROUTE_PROJECT_FORM = "project_form?projectId={projectId}"
const val ROUTE_PROJECT_DETAIL = "project_detail/{projectId}"
const val ROUTE_REPORT_EDITOR = "report_editor/{projectId}?type={type}&reportId={reportId}"
const val ROUTE_REPORT_DETAIL = "report_detail/{projectId}/{reportId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LaporProTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedApp(user = user)
        }
    }
}

@Composable
private fun AuthenticatedApp(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: LaporProViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LaporProViewModel(
                    repository = ProjectRepository(db),
                    currentUserId = user.uid,
                    currentUserEmail = user.email,
                    emailVerified = user.isEmailVerified,
                    currentUserName = user.displayName ?: user.email ?: "Kontraktor"
                )
            }
        }
    )

    val contractorProjectsState by viewModel.contractorProjectsState.collectAsStateWithLifecycle()
    val ownerProjectsState by viewModel.ownerProjectsState.collectAsStateWithLifecycle()
    val allReportsState by viewModel.allReportsState.collectAsStateWithLifecycle()
    val selectedProjectReportsState by viewModel.selectedProjectReportsState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val contractorProjects = (contractorProjectsState as? UiState.Success)?.data.orEmpty()
    val ownerProjects = (ownerProjectsState as? UiState.Success)?.data.orEmpty()
    val allKnownProjects = contractorProjects + ownerProjects
    val selectedProjectReports = (selectedProjectReportsState as? UiState.Success)?.data.orEmpty()
    val allContractorReports = (allReportsState as? UiState.Success)?.data.orEmpty()

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            HomeScreen(
                userName = viewModel.currentUserName,
                userEmail = viewModel.currentUserEmail,
                contractorProjectsState = contractorProjectsState,
                ownerProjectsState = ownerProjectsState,
                allReportsState = allReportsState,
                snackbarHostState = snackbarHostState,
                onOpenProject = { project ->
                    viewModel.selectProject(project)
                    navController.navigate("project_detail/${project.id}")
                },
                onCreateProjectClick = {
                    navController.navigate("project_form")
                },
                onCreateReportForProject = { project ->
                    viewModel.selectProject(project)
                    navController.navigate("report_editor/${project.id}?type=${ReportType.DAILY.name}")
                },
                onOpenReport = { report, project ->
                    if (project != null) {
                        viewModel.selectProject(project)
                    }
                    navController.navigate("report_detail/${report.projectId}/${report.id}")
                },
                onSignOutClick = {
                    signOut(credentialManager = credentialManager, scope = scope)
                }
            )
        }

        composable(
            route = ROUTE_PROJECT_FORM,
            arguments = listOf(
                navArgument("projectId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId")
            val existingProject = projectId?.let { id -> contractorProjects.firstOrNull { it.id == id } }
            ProjectFormScreen(
                existingProject = existingProject,
                defaultContractorName = viewModel.currentUserName,
                isBusy = isBusy,
                onBack = { navController.popBackStack() },
                onSave = { contractorName, name, clientName, ownerEmail, location, contractValue, overallProgress, plannedProgress, status, startDate, targetEndDate ->
                    if (existingProject == null) {
                        viewModel.createProject(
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
                            targetEndDate = targetEndDate,
                            onSuccess = { navController.popBackStack() }
                        )
                    } else {
                        viewModel.updateProject(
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
                            targetEndDate = targetEndDate,
                            onSuccess = { navController.popBackStack() }
                        )
                    }
                }
            )
        }

        composable(
            route = ROUTE_PROJECT_DETAIL,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId").orEmpty()
            val project = allKnownProjects.firstOrNull { it.id == projectId }
            if (project != null) {
                LaunchedEffect(project.id) {
                    viewModel.selectProject(project)
                }
                val isOwnerView = project.userId != viewModel.currentUserId
                ProjectDetailScreen(
                    project = project,
                    isOwnerView = isOwnerView,
                    reportsState = selectedProjectReportsState,
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() },
                    onEditProject = {
                        navController.navigate("project_form?projectId=${project.id}")
                    },
                    onDeleteProject = {
                        viewModel.deleteProject(project) {
                            navController.popBackStack(ROUTE_HOME, inclusive = false)
                        }
                    },
                    onCreateReport = { type ->
                        navController.navigate("report_editor/${project.id}?type=${type.name}")
                    },
                    onOpenReport = { report ->
                        navController.navigate("report_detail/${project.id}/${report.id}")
                    }
                )
            }
        }

        composable(
            route = ROUTE_REPORT_EDITOR,
            arguments = listOf(
                navArgument("projectId") { type = NavType.StringType },
                navArgument("type") {
                    type = NavType.StringType
                    defaultValue = ReportType.DAILY.name
                },
                navArgument("reportId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId").orEmpty()
            val typeRaw = entry.arguments?.getString("type").orEmpty()
            val reportId = entry.arguments?.getString("reportId")
            val project = contractorProjects.firstOrNull { it.id == projectId }
            val editingReport = reportId?.let { id ->
                selectedProjectReports.firstOrNull { it.id == id }
                    ?: allContractorReports.firstOrNull { it.id == id }
            }
            if (project != null) {
                ReportEditorScreen(
                    project = project,
                    initialType = ReportType.fromRaw(typeRaw),
                    editingReport = editingReport,
                    isBusy = isBusy,
                    onBack = { navController.popBackStack() },
                    onSave = { reportType, periodLabel, reportDate, weather, workerCount, progressPercent, plannedPercent, costSpent, workSummary, materialsNote, issuesNote, nextPlan, safetyNote, status, localPhotoUri ->
                        viewModel.saveReport(
                            project = project,
                            editingReport = editingReport,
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
                            localPhotoUri = localPhotoUri,
                            onSuccess = { navController.popBackStack() }
                        )
                    }
                )
            }
        }

        composable(
            route = ROUTE_REPORT_DETAIL,
            arguments = listOf(
                navArgument("projectId") { type = NavType.StringType },
                navArgument("reportId") { type = NavType.StringType }
            )
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId").orEmpty()
            val reportId = entry.arguments?.getString("reportId").orEmpty()
            val project = allKnownProjects.firstOrNull { it.id == projectId }
            val report = selectedProjectReports.firstOrNull { it.id == reportId }
                ?: allContractorReports.firstOrNull { it.id == reportId }

            if (report != null) {
                val isOwnerView = report.userId != viewModel.currentUserId
                ReportDetailScreen(
                    project = project,
                    report = report,
                    isOwnerView = isOwnerView,
                    isBusy = isBusy,
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() },
                    onEditDraft = {
                        navController.navigate(
                            "report_editor/$projectId?type=${report.reportType}&reportId=${report.id}"
                        )
                    },
                    onMarkAsSent = {
                        viewModel.markReportAsSent(projectId, report)
                    },
                    onDeleteReport = {
                        if (project != null) {
                            viewModel.deleteReport(project, report) {
                                navController.popBackStack()
                            }
                        }
                    },
                    onNotify = { msg -> viewModel.showMessage(msg) }
                )
            }
        }
    }
}
