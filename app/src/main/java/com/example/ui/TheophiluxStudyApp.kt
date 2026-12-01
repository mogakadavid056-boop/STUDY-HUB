package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GeminiClient
import com.example.data.OpenRouterClient
import com.example.data.ai.AiRouter
import com.example.ui.components.PeriodSelectorDialog
import com.example.ui.navigation.StudyDestination
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AcademicViewModel

private data class PrimaryNavItem(
    val destination: StudyDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PRIMARY_NAV_ITEMS = listOf(
    PrimaryNavItem(StudyDestination.Home, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    PrimaryNavItem(StudyDestination.MyUnits, "My Units", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, "nav_my_units"),
    PrimaryNavItem(StudyDestination.AiTutor, "AI Tutor", Icons.Filled.Psychology, Icons.Outlined.Psychology, "nav_ai_tutor"),
    PrimaryNavItem(StudyDestination.Practice, "Practice", Icons.Filled.Quiz, Icons.Outlined.Quiz, "nav_practice"),
    PrimaryNavItem(StudyDestination.Profile, "Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

@Composable
fun TheophiluxStudyApp(
    academicViewModel: AcademicViewModel,
    legacyViewModel: StudyViewModel
) {
    val context = LocalContext.current

    val config by academicViewModel.userConfig.collectAsStateWithLifecycle()
    val currentSemester by academicViewModel.currentSemester.collectAsStateWithLifecycle()
    val semesterUnits by academicViewModel.currentSemesterUnits.collectAsStateWithLifecycle()
    val allUnits by academicViewModel.allUnits.collectAsStateWithLifecycle()
    val allDocuments by academicViewModel.allDocuments.collectAsStateWithLifecycle()
    val allAssessments by academicViewModel.allAssessments.collectAsStateWithLifecycle()
    val allAttempts by academicViewModel.allAttempts.collectAsStateWithLifecycle()
    val allGoals by academicViewModel.allStudyGoals.collectAsStateWithLifecycle()
    val allSessions by academicViewModel.allStudySessions.collectAsStateWithLifecycle()
    val dueCards by academicViewModel.dueRevisionCards.collectAsStateWithLifecycle()
    val mistakeCards by academicViewModel.mistakeRevisionCards.collectAsStateWithLifecycle()
    val allCards by academicViewModel.allRevisionCards.collectAsStateWithLifecycle()
    val streakSummary by academicViewModel.streakSummary.collectAsStateWithLifecycle()
    val legacyBooks by academicViewModel.allLegacyBooks.collectAsStateWithLifecycle()

    val selectedUnit by academicViewModel.selectedUnit.collectAsStateWithLifecycle()
    val selectedUnitTopics by academicViewModel.selectedUnitTopics.collectAsStateWithLifecycle()
    val selectedUnitDocuments by academicViewModel.selectedUnitDocuments.collectAsStateWithLifecycle()
    val selectedUnitAssessments by academicViewModel.selectedUnitAssessments.collectAsStateWithLifecycle()
    val selectedUnitMedia by academicViewModel.selectedUnitMediaResources.collectAsStateWithLifecycle()
    val isImporting by academicViewModel.isImportingDocument.collectAsStateWithLifecycle()

    val selectedDocument by academicViewModel.selectedDocument.collectAsStateWithLifecycle()
    val selectedDocumentPages by academicViewModel.selectedDocumentPages.collectAsStateWithLifecycle()
    val isOcrRunning by academicViewModel.isPageOcrRunning.collectAsStateWithLifecycle()
    val isPageAiLoading by academicViewModel.isPageAiLoading.collectAsStateWithLifecycle()
    val pageAiExplanation by academicViewModel.pageAiExplanation.collectAsStateWithLifecycle()

    val tutorUnitId by academicViewModel.tutorUnitId.collectAsStateWithLifecycle()
    val tutorMessages by academicViewModel.tutorMessages.collectAsStateWithLifecycle()
    val isTutorLoading by academicViewModel.isTutorLoading.collectAsStateWithLifecycle()

    val activeAssessment by academicViewModel.selectedAssessment.collectAsStateWithLifecycle()
    val activeQuestions by academicViewModel.activeAssessmentQuestions.collectAsStateWithLifecycle()
    val isGeneratingAssessment by academicViewModel.isGeneratingAssessment.collectAsStateWithLifecycle()
    val assessmentError by academicViewModel.assessmentError.collectAsStateWithLifecycle()

    val libraryQuery by academicViewModel.librarySearchQuery.collectAsStateWithLifecycle()
    val searchedDocuments by academicViewModel.searchedDocuments.collectAsStateWithLifecycle()

    var currentDestination by remember { mutableStateOf<StudyDestination>(StudyDestination.Home) }
    var previousPrimaryTab by remember { mutableStateOf<StudyDestination>(StudyDestination.Home) }
    var showPeriodDialog by remember { mutableStateOf(false) }
    var credentialsRevision by remember { mutableIntStateOf(0) }

    LaunchedEffect(config.aiProvider, config.activeGeminiModel, config.activeOpenRouterModel) {
        AiRouter.preferredProvider = config.aiProvider
        GeminiClient.activeModelId = config.activeGeminiModel
        OpenRouterClient.activeModelId = config.activeOpenRouterModel
    }

    fun navigateToPrimary(dest: StudyDestination) {
        academicViewModel.flushStudySessionTimer()
        previousPrimaryTab = dest
        currentDestination = dest
    }

    fun openUnit(unitId: Long) {
        academicViewModel.selectUnit(unitId)
        academicViewModel.startStudySessionTimer(unitId = unitId, activityType = "REVISION")
        currentDestination = StudyDestination.UnitWorkspace(unitId)
    }

    fun openDocument(docId: Long) {
        val doc = allDocuments.firstOrNull { it.id == docId }
        academicViewModel.selectDocument(docId)
        academicViewModel.startStudySessionTimer(unitId = doc?.unitId, documentId = docId, activityType = "READING")
        currentDestination = StudyDestination.DocumentReader(docId)
    }

    val isPrimaryScreen = currentDestination in listOf(
        StudyDestination.Home,
        StudyDestination.MyUnits,
        StudyDestination.AiTutor,
        StudyDestination.Practice,
        StudyDestination.Profile
    )

    BackHandler(enabled = !isPrimaryScreen) {
        when (val dest = currentDestination) {
            is StudyDestination.DocumentReader -> {
                academicViewModel.flushStudySessionTimer()
                val unitId = selectedDocument?.unitId
                currentDestination = if (unitId != null) {
                    StudyDestination.UnitWorkspace(unitId)
                } else {
                    previousPrimaryTab
                }
            }
            is StudyDestination.UnitWorkspace -> {
                academicViewModel.flushStudySessionTimer()
                currentDestination = StudyDestination.MyUnits
            }
            else -> {
                academicViewModel.flushStudySessionTimer()
                currentDestination = previousPrimaryTab
            }
        }
    }

    val unbridgedLegacyBooks = remember(legacyBooks, allUnits) {
        val bridgedIds = allUnits.mapNotNull { it.legacyBookId }.toSet()
        legacyBooks.filter { it.id !in bridgedIds }
    }

    val unitsById = remember(allUnits) { allUnits.associateBy { it.id } }

    MyApplicationTheme(darkTheme = config.darkThemeEnabled) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            if (currentDestination == StudyDestination.LegacyHub) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            TextButton(onClick = { currentDestination = previousPrimaryTab }) {
                                Text("← Back to Theophilux Study")
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            StudyHubApp(viewModel = legacyViewModel)
                        }
                    }
                }
            } else {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!useNavigationRail && isPrimaryScreen) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                PRIMARY_NAV_ITEMS.forEach { item ->
                                    val selected = currentDestination == item.destination
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToPrimary(item.destination) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label, maxLines = 1) },
                                        modifier = Modifier.testTag(item.testTag)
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
                        if (useNavigationRail && isPrimaryScreen) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                PRIMARY_NAV_ITEMS.forEach { item ->
                                    val selected = currentDestination == item.destination
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToPrimary(item.destination) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (val dest = currentDestination) {
                                StudyDestination.Home -> {
                                    HomeDashboardScreen(
                                        config = config,
                                        semesterUnits = semesterUnits,
                                        recentDocuments = allDocuments,
                                        studyGoals = allGoals,
                                        dueCardsCount = dueCards.size,
                                        streakSummary = streakSummary,
                                        unbridgedLegacyBooks = unbridgedLegacyBooks,
                                        onOpenPeriodSelector = { showPeriodDialog = true },
                                        onOpenUnit = { openUnit(it) },
                                        onOpenDocument = { openDocument(it) },
                                        onNavigateMyUnits = { navigateToPrimary(StudyDestination.MyUnits) },
                                        onNavigateRevision = { currentDestination = StudyDestination.RevisionHub },
                                        onNavigateLibrary = { currentDestination = StudyDestination.AcademicLibrary },
                                        onNavigatePlanner = { currentDestination = StudyDestination.TimetablePlanner },
                                        onNavigateAnalytics = { currentDestination = StudyDestination.ProgressAnalytics },
                                        onNavigateLegacyHub = { currentDestination = StudyDestination.LegacyHub },
                                        onBridgeLegacyBooks = {
                                            academicViewModel.bridgeAllLegacyBooks { count ->
                                                Toast.makeText(
                                                    context,
                                                    "Imported $count legacy notebook(s) into Year ${config.activeYearNumber}, Sem ${config.activeSemesterNumber}",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        onToggleGoal = { academicViewModel.toggleGoalCompleted(it) }
                                    )
                                }

                                StudyDestination.MyUnits -> {
                                    UnitsAndOutlineScreen(
                                        config = config,
                                        currentSemester = currentSemester,
                                        semesterUnits = semesterUnits,
                                        allUnits = allUnits,
                                        onOpenPeriodSelector = { showPeriodDialog = true },
                                        onOpenUnit = { openUnit(it) },
                                        onAddManualUnit = { unit ->
                                            academicViewModel.saveUnit(unit) { savedId ->
                                                openUnit(savedId)
                                            }
                                        },
                                        onImportCourseOutline = { semId, raw, code, title, lecturer ->
                                            academicViewModel.importCourseOutlineText(semId, raw, code, title, lecturer) { savedId ->
                                                openUnit(savedId)
                                            }
                                        },
                                        onDeleteUnit = { academicViewModel.deleteUnit(it) }
                                    )
                                }

                                StudyDestination.AiTutor -> {
                                    val hasActiveKey = remember(credentialsRevision, config.aiProvider) {
                                        AiRouter.hasConfiguredProvider()
                                    }
                                    val agentSummary = remember(
                                        credentialsRevision,
                                        config.aiProvider,
                                        config.activeOpenRouterModel,
                                        config.activeGeminiModel
                                    ) {
                                        AiRouter.activeAgentSummary()
                                    }
                                    AiTutorScreen(
                                        units = allUnits,
                                        selectedUnitId = tutorUnitId,
                                        messages = tutorMessages,
                                        isLoading = isTutorLoading,
                                        hasApiKey = hasActiveKey,
                                        activeAgentSummary = agentSummary,
                                        onSelectUnit = { academicViewModel.selectTutorUnit(it) },
                                        onAskQuestion = { prompt, mode -> academicViewModel.askTutor(prompt, mode) },
                                        onClearChat = { academicViewModel.clearTutorChat() },
                                        onOpenSettings = { navigateToPrimary(StudyDestination.Profile) }
                                    )
                                }

                                StudyDestination.Practice -> {
                                    PracticeAndSimulatorScreen(
                                        units = allUnits,
                                        assessments = allAssessments,
                                        attempts = allAttempts,
                                        activeAssessment = activeAssessment,
                                        activeQuestions = activeQuestions,
                                        isGenerating = isGeneratingAssessment,
                                        errorMessage = assessmentError,
                                        onSelectAssessment = { academicViewModel.selectAssessment(it) },
                                        onGenerateAssessment = { unit, kind, count, durationMin, diff ->
                                            academicViewModel.generatePracticeAssessment(unit, kind, count, durationMin, diff) {}
                                        },
                                        onCreateManualAssessment = { unit, title, kind, dur, prompt, scheme, marks ->
                                            academicViewModel.createManualAssessment(unit, title, kind, dur, prompt, scheme, marks)
                                        },
                                        onSubmitAttempt = { assessment, qs, answers, elapsed, cb ->
                                            academicViewModel.submitAssessmentAttempt(assessment, qs, answers, elapsed, cb)
                                        },
                                        onDeleteAssessment = { academicViewModel.deleteAssessment(it) }
                                    )
                                }

                                StudyDestination.Profile -> {
                                    ProfileSettingsScreen(
                                        config = config,
                                        credentialsRevision = credentialsRevision,
                                        onUpdateProfile = { name, reg -> academicViewModel.updateStudentProfile(name, reg) },
                                        onUpdateProgramme = { inst, code, name, short, yrs ->
                                            academicViewModel.updateProgrammeIdentity(inst, code, name, short, yrs)
                                        },
                                        onOpenPeriodSelector = { showPeriodDialog = true },
                                        onSetDailyTarget = { academicViewModel.setDailyTargetMinutes(it) },
                                        onToggleTheme = { academicViewModel.toggleTheme() },
                                        onSetAiProvider = { academicViewModel.setAiProvider(it) },
                                        onSetGeminiModel = { academicViewModel.setGeminiModel(it) },
                                        onSetOpenRouterModel = { academicViewModel.setOpenRouterModel(it) },
                                        onSaveCredentials = { gemKey, openRouterKey, supaUrl, supaKey ->
                                            legacyViewModel.saveCustomApiKey(context, gemKey)
                                            legacyViewModel.saveCustomOpenRouterKey(context, openRouterKey)
                                            legacyViewModel.saveSupabaseConfig(context, supaUrl, supaKey)
                                            credentialsRevision++
                                        },
                                        onSyncCloud = {
                                            academicViewModel.syncAllToSupabase(
                                                onSuccess = {
                                                    Toast.makeText(context, "Cloud sync completed!", Toast.LENGTH_SHORT).show()
                                                },
                                                onFailure = { err ->
                                                    Toast.makeText(context, "Sync failed: $err", Toast.LENGTH_LONG).show()
                                                }
                                            )
                                        },
                                        onOpenLegacyHub = { currentDestination = StudyDestination.LegacyHub }
                                    )
                                }

                                is StudyDestination.UnitWorkspace -> {
                                    LaunchedEffect(dest.unitId) {
                                        academicViewModel.selectUnit(dest.unitId)
                                    }
                                    UnitWorkspaceScreen(
                                        unit = selectedUnit,
                                        topics = selectedUnitTopics,
                                        documents = selectedUnitDocuments,
                                        assessments = selectedUnitAssessments,
                                        mediaResources = selectedUnitMedia,
                                        isImporting = isImporting,
                                        onBack = {
                                            academicViewModel.flushStudySessionTimer()
                                            currentDestination = StudyDestination.MyUnits
                                        },
                                        onOpenDocument = { openDocument(it) },
                                        onAddTopic = { parentId, title, notes ->
                                            selectedUnit?.let { u ->
                                                academicViewModel.saveTopic(u.id, parentId, title, notes)
                                            }
                                        },
                                        onToggleTopicCompleted = { academicViewModel.toggleTopicCompleted(it) },
                                        onUpdateTopicMastery = { topic, status ->
                                            academicViewModel.updateTopicMastery(topic, status)
                                        },
                                        onDeleteTopic = { academicViewModel.deleteTopic(it) },
                                        onImportPdf = { uri, title, docType, auth ->
                                            selectedUnit?.let { u ->
                                                academicViewModel.importPdfForUnit(context, u.id, uri, title, docType, auth, u.lecturerName)
                                            }
                                        },
                                        onImportScannedImages = { uris, title, docType, auth ->
                                            selectedUnit?.let { u ->
                                                academicViewModel.importScannedPagesForUnit(context, u.id, uris, title, docType, auth, u.lecturerName)
                                            }
                                        },
                                        onImportTextNote = { title, body, docType, auth ->
                                            selectedUnit?.let { u ->
                                                academicViewModel.importNoteTextForUnit(u.id, title, body, docType, auth, u.lecturerName)
                                            }
                                        },
                                        onDeleteDocument = { academicViewModel.deleteDocument(it) },
                                        onLaunchAssessment = { assessment ->
                                            academicViewModel.selectAssessment(assessment)
                                            currentDestination = StudyDestination.Practice
                                        },
                                        onGenerateAssessment = { kind, count, dur, diff ->
                                            selectedUnit?.let { u ->
                                                academicViewModel.generatePracticeAssessment(u, kind, count, dur, diff) {
                                                    currentDestination = StudyDestination.Practice
                                                }
                                            }
                                        },
                                        onOpenLegacyBook = { bookId ->
                                            val book = legacyBooks.firstOrNull { it.id == bookId }
                                            if (book != null) {
                                                legacyViewModel.selectBook(book)
                                                currentDestination = StudyDestination.LegacyHub
                                            }
                                        },
                                        onAskTutorAboutUnit = { unitId ->
                                            academicViewModel.selectTutorUnit(unitId)
                                            navigateToPrimary(StudyDestination.AiTutor)
                                        }
                                    )
                                }

                                is StudyDestination.DocumentReader -> {
                                    LaunchedEffect(dest.documentId) {
                                        academicViewModel.selectDocument(dest.documentId)
                                    }
                                    val docUnit = selectedDocument?.unitId?.let { unitsById[it] }
                                    DocumentReaderScreen(
                                        document = selectedDocument,
                                        pages = selectedDocumentPages,
                                        unit = docUnit,
                                        isOcrRunning = isOcrRunning,
                                        isAiLoading = isPageAiLoading,
                                        aiExplanation = pageAiExplanation,
                                        onBack = {
                                            academicViewModel.flushStudySessionTimer()
                                            val uId = selectedDocument?.unitId
                                            currentDestination = if (uId != null) {
                                                StudyDestination.UnitWorkspace(uId)
                                            } else {
                                                previousPrimaryTab
                                            }
                                        },
                                        onPageChanged = { pageNum ->
                                            selectedDocument?.let { academicViewModel.updateDocumentLastPage(it, pageNum) }
                                        },
                                        onRunOcr = { page -> academicViewModel.runOcrForDocumentPage(page) },
                                        onSaveNotesAndStatus = { page, notes, status, bookmarked ->
                                            val uId = selectedDocument?.unitId ?: 0L
                                            academicViewModel.updatePageNotesAndStatus(page, uId, notes, status, bookmarked)
                                        },
                                        onExplainPage = { page ->
                                            academicViewModel.explainDocumentPageWithAi(page, docUnit)
                                        }
                                    )
                                }

                                StudyDestination.RevisionHub -> {
                                    RevisionHubScreen(
                                        units = allUnits,
                                        dueCards = dueCards,
                                        mistakeCards = mistakeCards,
                                        allCards = allCards,
                                        onBack = { currentDestination = previousPrimaryTab },
                                        onReviewCard = { card, q -> academicViewModel.reviewCard(card, q) },
                                        onAddCard = { uId, front, back -> academicViewModel.addRevisionCard(uId, front, back) }
                                    )
                                }

                                StudyDestination.AcademicLibrary -> {
                                    AcademicLibraryScreen(
                                        query = libraryQuery,
                                        documents = searchedDocuments,
                                        unitsById = unitsById,
                                        onQueryChange = { academicViewModel.librarySearchQuery.value = it },
                                        onOpenDocument = { openDocument(it) },
                                        onBack = { currentDestination = previousPrimaryTab }
                                    )
                                }

                                StudyDestination.TimetablePlanner -> {
                                    TimetablePlannerScreen(
                                        units = allUnits,
                                        goals = allGoals,
                                        onAddGoal = { uId, title, desc, type, due ->
                                            academicViewModel.addStudyGoal(uId, title, desc, type, due)
                                        },
                                        onToggleGoal = { academicViewModel.toggleGoalCompleted(it) },
                                        onDeleteGoal = { academicViewModel.deleteGoal(it) },
                                        onBack = { currentDestination = previousPrimaryTab }
                                    )
                                }

                                StudyDestination.ProgressAnalytics -> {
                                    ProgressAnalyticsScreen(
                                        units = allUnits,
                                        sessions = allSessions,
                                        attempts = allAttempts,
                                        streakSummary = streakSummary,
                                        onBack = { currentDestination = previousPrimaryTab }
                                    )
                                }

                                StudyDestination.LegacyHub -> Unit
                            }
                        }
                    }
                }
            }

            if (showPeriodDialog) {
                PeriodSelectorDialog(
                    totalYears = config.totalYears,
                    activeYear = config.activeYearNumber,
                    activeSemester = config.activeSemesterNumber,
                    onSelectPeriod = { yr, sem ->
                        academicViewModel.setActiveYearAndSemester(yr, sem)
                    },
                    onDismiss = { showPeriodDialog = false }
                )
            }
        }
    }
}
