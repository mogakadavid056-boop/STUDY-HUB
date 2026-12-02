package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.Book
import com.example.data.GeminiClient
import com.example.data.MediaProgress
import com.example.data.MediaResource
import com.example.data.OpenRouterClient
import com.example.data.StudyRepository
import com.example.data.SupabaseClient
import com.example.data.academic.*
import com.example.data.ai.AcademicAiService
import com.example.data.ai.AiOperationResult
import com.example.data.ai.AiRouter
import com.example.data.config.AcademicConfigStore
import com.example.data.config.AcademicUserConfig
import com.example.data.config.AiConfig
import com.example.data.diagnostics.CrashDiagnostics
import com.example.data.documents.DocumentImportManager
import com.example.data.documents.DocumentImportOutcome
import com.example.data.revision.RevisionPlanner
import com.example.data.revision.Sm2SpacedRepetition
import com.example.data.revision.TodayRevisionTask
import com.example.data.syllabus.CourseOutlineParser
import com.example.media.YouTubeUrlParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.UUID

data class TutorChatItem(
    val sender: String, // "Student" or "Tutor"
    val text: String,
    val unitCode: String? = null,
    val isMissingKeyNotice: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class StudyStreakSummary(
    val streakDays: Int = 0,
    val todayMinutes: Int = 0,
    val weeklyMinutes: Int = 0
)

enum class ImportJobStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    DUPLICATE,
    FAILED
}

data class DocumentImportJobState(
    val jobId: String = UUID.randomUUID().toString(),
    val unitId: Long,
    val fileName: String,
    val docType: String,
    val authority: String,
    val lecturer: String,
    val sourceUri: Uri?,
    val status: ImportJobStatus = ImportJobStatus.PENDING,
    val errorMessage: String? = null,
    val savedDocumentId: Long? = null
)

class AcademicViewModel(
    private val academicRepository: AcademicRepository,
    private val legacyRepository: StudyRepository,
    private val configStore: AcademicConfigStore
) : ViewModel() {

    val userConfig: StateFlow<AcademicUserConfig> = academicRepository.userConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AcademicUserConfig())

    val activeProgramme: StateFlow<AcademicProgrammeEntity?> = academicRepository.activeProgramme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currentSemester: StateFlow<SemesterEntity?> = academicRepository.currentSemester
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val programmeYears: StateFlow<List<AcademicYearEntity>> = activeProgramme
        .flatMapLatest { prog ->
            if (prog == null) flowOf(emptyList()) else academicRepository.getYearsForProgramme(prog.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeYearSemesters: StateFlow<List<SemesterEntity>> = combine(programmeYears, userConfig) { years, cfg ->
        years.firstOrNull { it.yearNumber == cfg.activeYearNumber }
    }.flatMapLatest { year ->
        if (year == null) flowOf(emptyList()) else academicRepository.getSemestersForYear(year.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allUnits: StateFlow<List<AcademicUnitEntity>> = academicRepository.allUnits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentSemesterUnits: StateFlow<List<AcademicUnitEntity>> = currentSemester
        .flatMapLatest { sem ->
            if (sem == null) flowOf(emptyList()) else academicRepository.getUnitsForSemester(sem.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDocuments: StateFlow<List<StudyDocumentEntity>> = academicRepository.allDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAssessments: StateFlow<List<AssessmentEntity>> = academicRepository.allAssessments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAttempts: StateFlow<List<AssessmentAttemptEntity>> = academicRepository.allAttempts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRevisionCards: StateFlow<List<RevisionCardEntity>> = academicRepository.allRevisionCards
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dueRevisionCards: StateFlow<List<RevisionCardEntity>> = academicRepository.getDueRevisionCards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mistakeRevisionCards: StateFlow<List<RevisionCardEntity>> = academicRepository.getMistakeRevisionCards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStudyGoals: StateFlow<List<StudyGoalEntity>> = academicRepository.allStudyGoals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStudySessions: StateFlow<List<StudySessionEntity>> = academicRepository.allStudySessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLegacyBooks: StateFlow<List<Book>> = academicRepository.allLegacyBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMediaResources: StateFlow<List<MediaResource>> = legacyRepository.getAllResources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMediaProgress: StateFlow<List<MediaProgress>> = legacyRepository.getAllProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mediaProgressMap: StateFlow<Map<Int, MediaProgress>> = allMediaProgress
        .map { list -> list.associateBy { it.resourceId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val streakSummary: StateFlow<StudyStreakSummary> = allStudySessions
        .map { sessions -> computeStreakSummary(sessions) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyStreakSummary())

    // --- Selected Unit Workspace ---
    private val _selectedUnitId = MutableStateFlow<Long?>(null)
    val selectedUnitId: StateFlow<Long?> = _selectedUnitId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedUnit: StateFlow<AcademicUnitEntity?> = _selectedUnitId
        .flatMapLatest { id -> if (id == null) flowOf(null) else academicRepository.getUnitById(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedUnitTopics: StateFlow<List<UnitTopicEntity>> = _selectedUnitId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else academicRepository.getAllTopicsForUnit(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedUnitDocuments: StateFlow<List<StudyDocumentEntity>> = _selectedUnitId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else academicRepository.getDocumentsForUnit(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedUnitAssessments: StateFlow<List<AssessmentEntity>> = _selectedUnitId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else academicRepository.getAssessmentsForUnit(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedUnitMediaResources: StateFlow<List<MediaResource>> = _selectedUnitId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else academicRepository.getResourcesForUnit(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTopics: StateFlow<List<UnitTopicEntity>> = academicRepository.allTopics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Automatic Daily Revision Plan derived cleanly from real weak areas, due cards, docs & media
    val todayRevisionPlan: StateFlow<List<TodayRevisionTask>> = combine(
        currentSemesterUnits,
        allTopics,
        dueRevisionCards,
        allDocuments,
        allMediaResources,
        allMediaProgress
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val units = arr[0] as List<AcademicUnitEntity>
        @Suppress("UNCHECKED_CAST")
        val topics = arr[1] as List<UnitTopicEntity>
        @Suppress("UNCHECKED_CAST")
        val due = arr[2] as List<RevisionCardEntity>
        @Suppress("UNCHECKED_CAST")
        val docs = arr[3] as List<StudyDocumentEntity>
        @Suppress("UNCHECKED_CAST")
        val media = arr[4] as List<MediaResource>
        @Suppress("UNCHECKED_CAST")
        val mediaProg = arr[5] as List<MediaProgress>
        RevisionPlanner.buildDailyPlan(
            units = units,
            topics = topics,
            dueCards = due,
            documents = docs,
            mediaResources = media,
            mediaProgress = mediaProg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Selected Document Reader ---
    private val _selectedDocumentId = MutableStateFlow<Long?>(null)
    val selectedDocumentId: StateFlow<Long?> = _selectedDocumentId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedDocument: StateFlow<StudyDocumentEntity?> = _selectedDocumentId
        .flatMapLatest { id -> if (id == null) flowOf(null) else academicRepository.getDocumentById(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedDocumentPages: StateFlow<List<DocumentPageEntity>> = _selectedDocumentId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else academicRepository.getPagesForDocument(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Document Import & Batch Queue Status ---
    private val _isImportingDocument = MutableStateFlow(false)
    val isImportingDocument: StateFlow<Boolean> = _isImportingDocument.asStateFlow()

    private val _importJobs = MutableStateFlow<List<DocumentImportJobState>>(emptyList())
    val importJobs: StateFlow<List<DocumentImportJobState>> = _importJobs.asStateFlow()

    private val _isPageOcrRunning = MutableStateFlow(false)
    val isPageOcrRunning: StateFlow<Boolean> = _isPageOcrRunning.asStateFlow()

    private val _pageAiExplanation = MutableStateFlow<String?>(null)
    val pageAiExplanation: StateFlow<String?> = _pageAiExplanation.asStateFlow()

    private val _isPageAiLoading = MutableStateFlow(false)
    val isPageAiLoading: StateFlow<Boolean> = _isPageAiLoading.asStateFlow()

    // --- Grounded AI Tutor (with cancellation support) ---
    private val _tutorUnitId = MutableStateFlow<Long?>(null)
    val tutorUnitId: StateFlow<Long?> = _tutorUnitId.asStateFlow()

    private val _tutorMessages = MutableStateFlow<List<TutorChatItem>>(emptyList())
    val tutorMessages: StateFlow<List<TutorChatItem>> = _tutorMessages.asStateFlow()

    private val _isTutorLoading = MutableStateFlow(false)
    val isTutorLoading: StateFlow<Boolean> = _isTutorLoading.asStateFlow()

    private var activeTutorJob: Job? = null
    private var activePageAiJob: Job? = null

    // --- Practice / Assessment Simulator ---
    private val _selectedAssessment = MutableStateFlow<AssessmentEntity?>(null)
    val selectedAssessment: StateFlow<AssessmentEntity?> = _selectedAssessment.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeAssessmentQuestions: StateFlow<List<AssessmentQuestionEntity>> = _selectedAssessment
        .flatMapLatest { assessment ->
            if (assessment == null) flowOf(emptyList())
            else academicRepository.getQuestionsForAssessment(assessment.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isGeneratingAssessment = MutableStateFlow(false)
    val isGeneratingAssessment: StateFlow<Boolean> = _isGeneratingAssessment.asStateFlow()

    private val _assessmentError = MutableStateFlow<String?>(null)
    val assessmentError: StateFlow<String?> = _assessmentError.asStateFlow()

    // --- Debounced Library Search ---
    val librarySearchQuery = MutableStateFlow("")

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val searchedDocuments: StateFlow<List<StudyDocumentEntity>> = librarySearchQuery
        .map { it.trim() }
        .debounce(300)
        .distinctUntilChanged()
        .flatMapLatest { q ->
            if (q.isBlank()) academicRepository.allDocuments else academicRepository.searchDocuments(q)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Study Session Timer ---
    private var activeSessionStartEpochMs: Long? = null
    private var activeSessionUnitId: Long? = null
    private var activeSessionDocId: Long? = null
    private var activeSessionType: String = "READING"

    fun startStudySessionTimer(unitId: Long?, documentId: Long? = null, activityType: String = "READING") {
        if (activeSessionStartEpochMs != null) {
            flushStudySessionTimer()
        }
        activeSessionStartEpochMs = System.currentTimeMillis()
        activeSessionUnitId = unitId
        activeSessionDocId = documentId
        activeSessionType = activityType
    }

    fun flushStudySessionTimer() {
        val started = activeSessionStartEpochMs ?: return
        val now = System.currentTimeMillis()
        val elapsedSeconds = ((now - started) / 1000L).coerceAtLeast(0L)
        val unitId = activeSessionUnitId
        val docId = activeSessionDocId
        val type = activeSessionType
        activeSessionStartEpochMs = null
        activeSessionUnitId = null
        activeSessionDocId = null
        if (elapsedSeconds >= 15L) {
            viewModelScope.launch {
                academicRepository.recordStudySession(
                    StudySessionEntity(
                        unitId = unitId,
                        documentId = docId,
                        activityType = type,
                        startedAt = started,
                        endedAt = now,
                        durationSeconds = elapsedSeconds
                    )
                )
            }
        }
    }

    fun selectUnit(unitId: Long?) {
        _selectedUnitId.value = unitId
        if (unitId != null && _tutorUnitId.value == null) {
            _tutorUnitId.value = unitId
        }
    }

    fun selectDocument(documentId: Long?) {
        activePageAiJob?.cancel()
        _selectedDocumentId.value = documentId
        _pageAiExplanation.value = null
        _isPageAiLoading.value = false
    }

    fun setActiveYearAndSemester(yearNumber: Int, semesterNumber: Int) {
        viewModelScope.launch {
            academicRepository.setActiveYearAndSemester(yearNumber, semesterNumber)
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            configStore.setDarkThemeEnabled(!userConfig.value.darkThemeEnabled)
        }
    }

    fun updateStudentProfile(displayName: String, regNumber: String) {
        viewModelScope.launch {
            configStore.updateStudentProfile(displayName, regNumber)
        }
    }

    fun updateProgrammeIdentity(
        institution: String,
        code: String,
        name: String,
        shortName: String,
        totalYears: Int
    ) {
        viewModelScope.launch {
            configStore.updateProgrammeIdentity(institution, code, name, shortName, totalYears)
            academicRepository.ensureInitialAcademicStructure()
        }
    }

    fun setDailyTargetMinutes(minutes: Int) {
        viewModelScope.launch {
            configStore.setDailyStudyTargetMinutes(minutes)
        }
    }

    fun setAiProvider(provider: String) {
        val normalized = provider.trim().ifBlank { AiConfig.Provider.AUTO }
        AiRouter.preferredProvider = normalized
        viewModelScope.launch {
            configStore.setAiProvider(normalized)
        }
    }

    fun setAiResponseMode(mode: AiConfig.ResponseMode) {
        AiRouter.activeResponseMode = mode
        viewModelScope.launch {
            configStore.setAiResponseMode(mode)
        }
    }

    fun setGeminiModel(modelId: String) {
        val normalized = modelId.trim().ifBlank { AiConfig.DEFAULT_GEMINI_MODEL }
        GeminiClient.activeModelId = normalized
        viewModelScope.launch {
            configStore.setActiveGeminiModel(normalized)
        }
    }

    fun setOpenRouterModel(modelId: String) {
        val normalized = modelId.trim().ifBlank { AiConfig.DEFAULT_OPENROUTER_MODEL }
        OpenRouterClient.activeModelId = normalized
        viewModelScope.launch {
            configStore.setActiveOpenRouterModel(normalized)
        }
    }

    // --- Units & Course Outline Import ---

    fun saveUnit(unit: AcademicUnitEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = academicRepository.saveUnit(unit)
            _selectedUnitId.value = id
            onSaved(id)
        }
    }

    fun importCourseOutlineText(
        semesterId: Long,
        rawOutlineText: String,
        fallbackUnitCode: String = "",
        fallbackTitle: String = "",
        fallbackLecturer: String = "",
        onComplete: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val parsed = CourseOutlineParser.parse(rawOutlineText)
            val resolvedCode = parsed.unitCode.ifBlank { fallbackUnitCode.trim().uppercase() }
            val resolvedTitle = parsed.officialTitle.ifBlank { fallbackTitle.trim() }
            if (resolvedCode.isBlank() && resolvedTitle.isBlank()) return@launch

            val unitId = academicRepository.saveUnit(
                AcademicUnitEntity(
                    semesterId = semesterId,
                    unitCode = resolvedCode.ifBlank { "UNIT" },
                    officialTitle = resolvedTitle.ifBlank { resolvedCode },
                    description = parsed.description,
                    lecturerName = parsed.lecturerName.ifBlank { fallbackLecturer.trim() },
                    lecturerContact = parsed.lecturerContact,
                    creditHours = parsed.creditHours,
                    learningOutcomes = parsed.learningOutcomes,
                    courseOutlineText = rawOutlineText.trim(),
                    isOfficialVerified = true
                )
            )
            val topics = CourseOutlineParser.toTopicEntities(unitId, parsed)
            if (topics.isNotEmpty()) {
                academicRepository.insertTopicsBatch(unitId, topics)
            }
            val bundle = DocumentImportManager.importTextDocument(
                unitId = unitId,
                topicId = null,
                title = "${resolvedCode.ifBlank { resolvedTitle }} — Official Course Outline",
                rawText = rawOutlineText,
                documentType = "COURSE_OUTLINE",
                sourceAuthority = AiConfig.SourceAuthority.UNIVERSITY_OFFICIAL,
                lecturerOrAuthor = parsed.lecturerName.ifBlank { fallbackLecturer }
            )
            academicRepository.saveStudyDocument(bundle.document, bundle.pages)
            _selectedUnitId.value = unitId
            onComplete(unitId)
        }
    }

    fun deleteUnit(unit: AcademicUnitEntity) {
        viewModelScope.launch {
            academicRepository.deleteUnit(unit)
            if (_selectedUnitId.value == unit.id) _selectedUnitId.value = null
        }
    }

    fun saveTopic(
        unitId: Long,
        parentTopicId: Long?,
        title: String,
        outlineNotes: String,
        sourceAuthority: String = AiConfig.SourceAuthority.LECTURER_OFFICIAL
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val nextSeq = selectedUnitTopics.value.count { it.parentTopicId == parentTopicId } + 1
            academicRepository.saveTopic(
                UnitTopicEntity(
                    unitId = unitId,
                    parentTopicId = parentTopicId,
                    sequenceOrder = nextSeq,
                    title = title.trim(),
                    officialOutlineNotes = outlineNotes.trim(),
                    sourceAuthority = sourceAuthority
                )
            )
        }
    }

    fun toggleTopicCompleted(topic: UnitTopicEntity) {
        viewModelScope.launch {
            val nextCompleted = !topic.isCompleted
            val nextMastery = if (nextCompleted) "MASTERED" else "LEARNING"
            academicRepository.saveTopic(
                topic.copy(isCompleted = nextCompleted, masteryStatus = nextMastery)
            )
        }
    }

    fun updateTopicMastery(topic: UnitTopicEntity, status: String) {
        viewModelScope.launch {
            academicRepository.saveTopic(
                topic.copy(masteryStatus = status, isCompleted = status == "MASTERED")
            )
        }
    }

    fun deleteTopic(topic: UnitTopicEntity) {
        viewModelScope.launch { academicRepository.deleteTopic(topic) }
    }

    // --- Centralized Multi-Format Document Import & Status Tracking ---

    fun importDocumentsBatch(
        context: Context,
        unitId: Long,
        uris: List<Uri>,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String
    ) {
        if (uris.isEmpty()) return
        val newJobs = uris.map { uri ->
            DocumentImportJobState(
                unitId = unitId,
                fileName = DocumentImportManager.resolveDisplayName(context, uri),
                docType = documentType,
                authority = sourceAuthority,
                lecturer = lecturerOrAuthor,
                sourceUri = uri,
                status = ImportJobStatus.PENDING
            )
        }
        _importJobs.update { (newJobs + it).take(20) }
        viewModelScope.launch {
            _isImportingDocument.value = true
            try {
                for (job in newJobs) {
                    processImportJob(context, job, customTitle = "")
                }
            } finally {
                _isImportingDocument.value = false
            }
        }
    }

    fun retryImportJob(context: Context, jobId: String) {
        val job = _importJobs.value.firstOrNull { it.jobId == jobId } ?: return
        viewModelScope.launch {
            _isImportingDocument.value = true
            try {
                processImportJob(context, job, customTitle = "")
            } finally {
                _isImportingDocument.value = false
            }
        }
    }

    fun clearCompletedImportJobs() {
        _importJobs.update { list ->
            list.filter { it.status == ImportJobStatus.PENDING || it.status == ImportJobStatus.PROCESSING }
        }
    }

    private suspend fun processImportJob(
        context: Context,
        job: DocumentImportJobState,
        customTitle: String
    ): Long? {
        val uri = job.sourceUri ?: return null
        updateJobStatus(job.jobId, ImportJobStatus.PROCESSING)
        return when (
            val outcome = DocumentImportManager.importAnyDocumentUri(
                context = context,
                unitId = job.unitId,
                topicId = null,
                uri = uri,
                title = customTitle,
                documentType = job.docType,
                sourceAuthority = job.authority,
                lecturerOrAuthor = job.lecturer
            )
        ) {
            is DocumentImportOutcome.Success -> {
                val hash = outcome.bundle.document.contentHash
                val duplicate = hash?.let { academicRepository.findDuplicateDocument(job.unitId, it) }
                if (duplicate != null) {
                    updateJobStatus(
                        job.jobId,
                        ImportJobStatus.DUPLICATE,
                        errorMessage = "Matches existing '${duplicate.title}'",
                        savedDocId = duplicate.id
                    )
                    duplicate.id
                } else {
                    val savedId = academicRepository.saveStudyDocument(outcome.bundle.document, outcome.bundle.pages)
                    updateJobStatus(job.jobId, ImportJobStatus.COMPLETED, savedDocId = savedId)
                    savedId
                }
            }
            is DocumentImportOutcome.Failed -> {
                updateJobStatus(job.jobId, ImportJobStatus.FAILED, errorMessage = outcome.reason)
                null
            }
        }
    }

    private fun updateJobStatus(
        jobId: String,
        status: ImportJobStatus,
        errorMessage: String? = null,
        savedDocId: Long? = null
    ) {
        _importJobs.update { list ->
            list.map { item ->
                if (item.jobId == jobId) {
                    item.copy(status = status, errorMessage = errorMessage, savedDocumentId = savedDocId)
                } else item
            }
        }
    }

    fun importAnyFileForUnit(
        context: Context,
        unitId: Long,
        uri: Uri,
        title: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String,
        onComplete: (Long?) -> Unit = {}
    ) {
        val job = DocumentImportJobState(
            unitId = unitId,
            fileName = DocumentImportManager.resolveDisplayName(context, uri),
            docType = documentType,
            authority = sourceAuthority,
            lecturer = lecturerOrAuthor,
            sourceUri = uri,
            status = ImportJobStatus.PENDING
        )
        _importJobs.update { (listOf(job) + it).take(20) }
        viewModelScope.launch {
            _isImportingDocument.value = true
            try {
                val savedId = processImportJob(context, job, customTitle = title)
                onComplete(savedId)
            } finally {
                _isImportingDocument.value = false
            }
        }
    }

    fun importPdfForUnit(
        context: Context,
        unitId: Long,
        uri: Uri,
        title: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String,
        onComplete: (Long?) -> Unit = {}
    ) = importAnyFileForUnit(context, unitId, uri, title, documentType, sourceAuthority, lecturerOrAuthor, onComplete)

    fun importScannedPagesForUnit(
        context: Context,
        unitId: Long,
        uris: List<Uri>,
        title: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String,
        onComplete: (Long?) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isImportingDocument.value = true
            try {
                val bundle = DocumentImportManager.importScannedImagePages(
                    context = context,
                    unitId = unitId,
                    topicId = null,
                    uris = uris,
                    title = title,
                    documentType = documentType,
                    sourceAuthority = sourceAuthority,
                    lecturerOrAuthor = lecturerOrAuthor
                )
                val savedId = bundle?.let { academicRepository.saveStudyDocument(it.document, it.pages) }
                onComplete(savedId)
            } finally {
                _isImportingDocument.value = false
            }
        }
    }

    fun importNoteTextForUnit(
        unitId: Long,
        title: String,
        rawText: String,
        documentType: String,
        sourceAuthority: String,
        lecturerOrAuthor: String
    ) {
        if (rawText.isBlank()) return
        viewModelScope.launch {
            val bundle = DocumentImportManager.importTextDocument(
                unitId = unitId,
                topicId = null,
                title = title,
                rawText = rawText,
                documentType = documentType,
                sourceAuthority = sourceAuthority,
                lecturerOrAuthor = lecturerOrAuthor
            )
            academicRepository.saveStudyDocument(bundle.document, bundle.pages)
        }
    }

    // --- Direct Unit Multimedia (YouTube, Video, Audio) ---

    fun addUnitMediaResource(
        context: Context,
        unitId: Long,
        title: String,
        description: String,
        type: String,
        externalUrl: String? = null,
        fileUri: Uri? = null,
        topicId: Long? = null
    ) {
        viewModelScope.launch {
            val savedPath = if (fileUri != null) {
                copyMediaFileInternal(context, fileUri, type)
            } else null

            val parsedYt = if (type == "YouTube") YouTubeUrlParser.parse(externalUrl) else null
            val unit = allUnits.value.firstOrNull { it.id == unitId }
            val resource = MediaResource(
                title = title.trim().ifBlank { "$type Lesson" },
                description = description.trim(),
                bookId = unit?.legacyBookId ?: 0,
                type = type,
                fileUrl = savedPath,
                externalUrl = externalUrl?.trim()?.takeIf { it.isNotBlank() },
                youtubeVideoId = parsedYt?.videoId,
                unitId = unitId,
                topicId = topicId
            )
            legacyRepository.insertResource(resource)
        }
    }

    private suspend fun copyMediaFileInternal(context: Context, uri: Uri, type: String): String? =
        withContext(Dispatchers.IO) {
            try {
                val ext = when (type) {
                    "Audio" -> "m4a"
                    "Video" -> "mp4"
                    else -> "bin"
                }
                val dir = File(context.filesDir, "unit_media").apply { mkdirs() }
                val target = File(dir, "media_${UUID.randomUUID()}.$ext")
                context.contentResolver.openInputStream(uri)?.use { src ->
                    FileOutputStream(target).use { dst -> src.copyTo(dst) }
                } ?: return@withContext null
                target.absolutePath
            } catch (e: Exception) {
                CrashDiagnostics.record("MEDIA_PLAYER", "Failed copying unit media file", severity = "WARN", throwable = e)
                null
            }
        }

    fun updateUnitMediaProgress(resourceId: Int, progressPercentage: Int, positionSeconds: Int) {
        viewModelScope.launch {
            val pct = progressPercentage.coerceIn(0, 100)
            val existing = legacyRepository.getProgressForResource(resourceId)
            val isCompletedNow = pct >= 90
            val updated = if (existing != null) {
                existing.copy(
                    progressPercentage = pct,
                    lastPositionSeconds = positionSeconds.coerceAtLeast(0),
                    isCompleted = existing.isCompleted || isCompletedNow,
                    lastAccessedAt = System.currentTimeMillis()
                )
            } else {
                MediaProgress(
                    resourceId = resourceId,
                    progressPercentage = pct,
                    lastPositionSeconds = positionSeconds.coerceAtLeast(0),
                    isCompleted = isCompletedNow
                )
            }
            legacyRepository.insertProgress(updated)
        }
    }

    fun deleteUnitMediaResource(resource: MediaResource) {
        viewModelScope.launch {
            legacyRepository.deleteResource(resource)
        }
    }

    fun updateDocumentLastPage(doc: StudyDocumentEntity, pageNumber: Int) {
        viewModelScope.launch {
            academicRepository.saveStudyDocument(doc.copy(lastOpenedPage = pageNumber))
        }
    }

    fun deleteDocument(doc: StudyDocumentEntity) {
        viewModelScope.launch {
            academicRepository.deleteDocument(doc)
            if (_selectedDocumentId.value == doc.id) _selectedDocumentId.value = null
        }
    }

    fun runOcrForDocumentPage(page: DocumentPageEntity) {
        val path = page.imagePath ?: return
        if (_isPageOcrRunning.value) return
        viewModelScope.launch {
            _isPageOcrRunning.value = true
            try {
                val text = AiRouter.performOcr(path)
                if (!text.startsWith("[")) {
                    academicRepository.updateDocumentPage(page.copy(extractedText = text, ocrConfidence = 0.9f))
                    selectedDocument.value?.let { doc ->
                        val combined = selectedDocumentPages.value
                            .map { if (it.id == page.id) text else it.extractedText.orEmpty() }
                            .filter { it.isNotBlank() }
                            .joinToString("\n\n")
                        academicRepository.saveStudyDocument(
                            doc.copy(extractedFullText = combined.ifBlank { null }, ocrStatus = "COMPLETED")
                        )
                    }
                }
            } finally {
                _isPageOcrRunning.value = false
            }
        }
    }

    fun updatePageNotesAndStatus(
        page: DocumentPageEntity,
        unitId: Long,
        notes: String,
        status: String,
        bookmarked: Boolean
    ) {
        viewModelScope.launch {
            academicRepository.updateDocumentPage(
                page.copy(
                    personalNotes = notes.trim().ifBlank { null },
                    studyStatus = status,
                    isBookmarked = bookmarked
                )
            )
            if (status == "NEEDS_HELP") {
                val prompt = "Review Page ${page.pageNumber}: ${page.title ?: "Study Note"}"
                val back = page.extractedText?.take(500)
                    ?: notes.takeIf { it.isNotBlank() }
                    ?: "Open the document page and review your lecturer's explanation."
                academicRepository.saveRevisionCard(
                    RevisionCardEntity(
                        unitId = unitId,
                        frontPrompt = prompt,
                        backAnswer = back,
                        cardType = "MISTAKE_NOTE",
                        sourceDocumentId = page.documentId,
                        sourcePageNumber = page.pageNumber,
                        sourceAuthority = AiConfig.SourceAuthority.LECTURER_OFFICIAL,
                        mistakeCount = 1
                    )
                )
            }
        }
    }

    fun explainDocumentPageWithAi(page: DocumentPageEntity, unit: AcademicUnitEntity?) {
        activePageAiJob?.cancel()
        activePageAiJob = viewModelScope.launch {
            _isPageAiLoading.value = true
            _pageAiExplanation.value = null
            try {
                var sourceText = page.extractedText.orEmpty()
                if (sourceText.isBlank() && !page.imagePath.isNullOrBlank()) {
                    val ocr = AiRouter.performOcr(page.imagePath)
                    if (!ocr.startsWith("[")) {
                        sourceText = ocr
                        academicRepository.updateDocumentPage(page.copy(extractedText = ocr))
                    }
                }
                val result = AcademicAiService.askGroundedTutor(
                    studentPrompt = "Explain Page ${page.pageNumber} clearly for exam revision, defining key terms and summarizing takeaways.",
                    unit = unit,
                    topics = unit?.let { selectedUnitTopics.value } ?: emptyList(),
                    documents = unit?.let { selectedUnitDocuments.value } ?: emptyList(),
                    focusedDocumentText = sourceText.ifBlank { page.personalNotes },
                    mode = "EXPLAIN"
                )
                _pageAiExplanation.value = when (result) {
                    is AiOperationResult.Success -> result.value
                    AiOperationResult.MissingApiKey ->
                        "No AI key is configured. Add OPENROUTER_API_KEY or GEMINI_API_KEY in AI Studio Secrets or Profile > API & Cloud."
                    is AiOperationResult.Error -> "Could not explain this page: ${result.message}"
                }
            } catch (_: CancellationException) {
                // Request cleanly cancelled when user navigated away
            } finally {
                _isPageAiLoading.value = false
            }
        }
    }

    // --- Grounded AI Tutor Tab (13 Study Actions + Cancellation) ---

    fun selectTutorUnit(unitId: Long?) {
        if (_tutorUnitId.value != unitId && _isTutorLoading.value) {
            cancelTutorRequest()
        }
        _tutorUnitId.value = unitId
    }

    fun cancelTutorRequest() {
        activeTutorJob?.cancel()
        activeTutorJob = null
        _isTutorLoading.value = false
    }

    fun askTutor(questionText: String, mode: String = "EXPLAIN") {
        val cleanPrompt = questionText.trim()
        if (cleanPrompt.isBlank()) return
        activeTutorJob?.cancel()

        val activeUnit = allUnits.value.firstOrNull { it.id == _tutorUnitId.value }
        _tutorMessages.update {
            it + TutorChatItem(sender = "Student", text = cleanPrompt, unitCode = activeUnit?.unitCode)
        }
        _isTutorLoading.value = true

        activeTutorJob = viewModelScope.launch {
            try {
                val topics = if (activeUnit != null) {
                    academicRepository.getAllTopicsForUnit(activeUnit.id).first()
                } else emptyList()
                val docs = if (activeUnit != null) {
                    academicRepository.getDocumentsForUnit(activeUnit.id).first()
                } else emptyList()
                val pagesByDocId = docs.take(5).associate { doc ->
                    doc.id to academicRepository.getPagesForDocument(doc.id).first()
                }

                if (mode == "GENERATE_FLASHCARDS") {
                    val fcResult = AcademicAiService.generateFlashcards(
                        unit = activeUnit,
                        topics = topics,
                        documents = docs,
                        focusPrompt = cleanPrompt,
                        count = 5,
                        pagesByDocId = pagesByDocId
                    )
                    val reply = when (fcResult) {
                        is AiOperationResult.Success -> {
                            val targetUnitId = activeUnit?.id
                            if (targetUnitId != null) {
                                fcResult.value.forEach { card ->
                                    academicRepository.saveRevisionCard(
                                        RevisionCardEntity(
                                            unitId = targetUnitId,
                                            frontPrompt = card.frontPrompt,
                                            backAnswer = card.backAnswer,
                                            cardType = "AI_FLASHCARD",
                                            sourceAuthority = if (card.sourceCitation.isNotBlank()) AiConfig.SourceAuthority.LECTURER_OFFICIAL else AiConfig.SourceAuthority.AI_SUPPLEMENTARY
                                        )
                                    )
                                }
                            }
                            val bullets = fcResult.value.mapIndexed { idx, c ->
                                "${idx + 1}. **${c.frontPrompt}**\n   Answer: ${c.backAnswer}"
                            }.joinToString("\n\n")
                            TutorChatItem(
                                sender = "Tutor",
                                text = "Generated ${fcResult.value.size} revision flashcards" +
                                    (if (targetUnitId != null) " and saved them to your SM-2 Revision Hub:\n\n" else ":\n\n") +
                                    bullets,
                                unitCode = activeUnit?.unitCode
                            )
                        }
                        AiOperationResult.MissingApiKey -> TutorChatItem(
                            sender = "Tutor",
                            text = "No AI key is active. Add OPENROUTER_API_KEY or GEMINI_API_KEY in AI Studio Secrets or Profile > API & Cloud.",
                            isMissingKeyNotice = true
                        )
                        is AiOperationResult.Error -> TutorChatItem(
                            sender = "Tutor",
                            text = "Flashcard error: ${fcResult.message}"
                        )
                    }
                    _tutorMessages.update { it + reply }
                    return@launch
                }

                val res = AcademicAiService.askGroundedTutor(
                    studentPrompt = cleanPrompt,
                    unit = activeUnit,
                    topics = topics,
                    documents = docs,
                    mode = mode,
                    pagesByDocId = pagesByDocId
                )
                val replyItem = when (res) {
                    is AiOperationResult.Success -> TutorChatItem(
                        sender = "Tutor",
                        text = res.value,
                        unitCode = activeUnit?.unitCode
                    )
                    AiOperationResult.MissingApiKey -> TutorChatItem(
                        sender = "Tutor",
                        text = "No AI key is active. Add OPENROUTER_API_KEY or GEMINI_API_KEY in AI Studio Secrets or Profile > API & Cloud to activate grounded tutoring.",
                        isMissingKeyNotice = true
                    )
                    is AiOperationResult.Error -> TutorChatItem(
                        sender = "Tutor",
                        text = "Tutor error: ${res.message}"
                    )
                }
                _tutorMessages.update { it + replyItem }
            } catch (_: CancellationException) {
                // Request cleanly cancelled by user
            } finally {
                _isTutorLoading.value = false
                activeTutorJob = null
            }
        }
    }

    fun clearTutorChat() {
        cancelTutorRequest()
        _tutorMessages.value = emptyList()
    }

    // --- CAT & Exam Practice Engine ---

    fun selectAssessment(assessment: AssessmentEntity?) {
        _selectedAssessment.value = assessment
    }

    fun generatePracticeAssessment(
        unit: AcademicUnitEntity,
        assessmentKind: String,
        questionCount: Int,
        durationMinutes: Int,
        difficulty: String,
        onCreated: (AssessmentEntity) -> Unit
    ) {
        if (_isGeneratingAssessment.value) return
        _isGeneratingAssessment.value = true
        _assessmentError.value = null
        viewModelScope.launch {
            try {
                val topics = academicRepository.getAllTopicsForUnit(unit.id).first()
                val docs = academicRepository.getDocumentsForUnit(unit.id).first()
                val res = AcademicAiService.generateAssessmentQuestions(
                    unit = unit,
                    topics = topics,
                    documents = docs,
                    assessmentKind = assessmentKind,
                    questionCount = questionCount,
                    difficulty = difficulty
                )
                when (res) {
                    is AiOperationResult.Success -> {
                        val totalMarks = res.value.sumOf { it.maxMarks }.coerceAtLeast(1)
                        val label = when (assessmentKind) {
                            "CAT_SIMULATION" -> "CAT Simulation"
                            "MOCK_EXAM" -> "Mock Examination"
                            "PRACTICAL_EXERCISE" -> "Practical Drill"
                            else -> "Topic Quiz"
                        }
                        val assessment = AssessmentEntity(
                            unitId = unit.id,
                            title = "${unit.unitCode}: $label ($difficulty)",
                            assessmentKind = assessmentKind,
                            durationMinutes = durationMinutes,
                            totalMarks = totalMarks,
                            sourceAuthority = AiConfig.SourceAuthority.AI_SUPPLEMENTARY
                        )
                        val id = academicRepository.saveAssessmentWithQuestions(assessment, res.value)
                        val saved = assessment.copy(id = id)
                        _selectedAssessment.value = saved
                        onCreated(saved)
                    }
                    AiOperationResult.MissingApiKey -> {
                        _assessmentError.value = "Configure OPENROUTER_API_KEY or GEMINI_API_KEY in Profile > API & Cloud or AI Studio Secrets to generate syllabus-grounded assessments."
                    }
                    is AiOperationResult.Error -> {
                        _assessmentError.value = res.message
                    }
                }
            } finally {
                _isGeneratingAssessment.value = false
            }
        }
    }

    fun createManualAssessment(
        unit: AcademicUnitEntity,
        title: String,
        kind: String,
        durationMinutes: Int,
        questionPrompt: String,
        markingScheme: String,
        maxMarks: Int
    ) {
        if (title.isBlank() || questionPrompt.isBlank()) return
        viewModelScope.launch {
            val assessment = AssessmentEntity(
                unitId = unit.id,
                title = title.trim(),
                assessmentKind = kind,
                durationMinutes = durationMinutes.coerceIn(5, 180),
                totalMarks = maxMarks.coerceAtLeast(1),
                sourceAuthority = AiConfig.SourceAuthority.LECTURER_OFFICIAL
            )
            val question = AssessmentQuestionEntity(
                assessmentId = 0L,
                sequenceOrder = 1,
                questionType = "STRUCTURED",
                promptText = questionPrompt.trim(),
                markingSchemeOrAnswer = markingScheme.trim(),
                maxMarks = maxMarks.coerceAtLeast(1)
            )
            academicRepository.saveAssessmentWithQuestions(assessment, listOf(question))
        }
    }

    fun deleteAssessment(assessment: AssessmentEntity) {
        viewModelScope.launch {
            academicRepository.deleteAssessment(assessment)
            if (_selectedAssessment.value?.id == assessment.id) {
                _selectedAssessment.value = null
            }
        }
    }

    fun submitAssessmentAttempt(
        assessment: AssessmentEntity,
        questions: List<AssessmentQuestionEntity>,
        answersMap: Map<Long, String>,
        elapsedSeconds: Long,
        onComplete: (AssessmentAttemptEntity) -> Unit
    ) {
        viewModelScope.launch {
            var totalAwarded = 0f
            var totalMax = 0
            var usedAiProvisional = false
            val feedbackLines = mutableListOf<String>()

            for (q in questions) {
                totalMax += q.maxMarks
                val studentAnswer = answersMap[q.id].orEmpty().trim()
                if (q.questionType == "MCQ" || q.questionType == "TRUE_FALSE") {
                    val isCorrect = studentAnswer.isNotEmpty() && (
                        studentAnswer.equals(q.markingSchemeOrAnswer.trim(), ignoreCase = true) ||
                            q.markingSchemeOrAnswer.trim().startsWith(studentAnswer, ignoreCase = true)
                        )
                    if (isCorrect) {
                        totalAwarded += q.maxMarks.toFloat()
                    } else {
                        academicRepository.saveRevisionCard(
                            Sm2SpacedRepetition.createMistakeCardFromQuestion(
                                unitId = assessment.unitId,
                                topicId = assessment.topicId,
                                question = q
                            )
                        )
                        feedbackLines.add("Q${q.sequenceOrder}: Expected '${q.markingSchemeOrAnswer}'")
                    }
                } else if (studentAnswer.isNotBlank() && AiRouter.hasConfiguredProvider()) {
                    usedAiProvisional = true
                    when (val graded = AcademicAiService.gradeOpenEndedAnswer(q, studentAnswer)) {
                        is AiOperationResult.Success -> {
                            totalAwarded += graded.value.awardedMarks
                            feedbackLines.add("Q${q.sequenceOrder} (${graded.value.awardedMarks}/${q.maxMarks}): ${graded.value.feedback}")
                            if (graded.value.awardedMarks < q.maxMarks * 0.6f) {
                                academicRepository.saveRevisionCard(
                                    Sm2SpacedRepetition.createMistakeCardFromQuestion(
                                        unitId = assessment.unitId,
                                        topicId = assessment.topicId,
                                        question = q
                                    )
                                )
                            }
                        }
                        else -> {
                            feedbackLines.add("Q${q.sequenceOrder}: Compare with marking scheme: ${q.markingSchemeOrAnswer}")
                        }
                    }
                } else {
                    feedbackLines.add("Q${q.sequenceOrder} (Self-check vs Marking Scheme): ${q.markingSchemeOrAnswer}")
                }
            }

            val answersJson = answersMap.entries.joinToString(prefix = "{", postfix = "}") { (k, v) ->
                "\"$k\":\"${v.replace("\"", "\\\"")}\""
            }
            val attempt = AssessmentAttemptEntity(
                assessmentId = assessment.id,
                completedAt = System.currentTimeMillis(),
                elapsedSeconds = elapsedSeconds,
                answersJson = answersJson,
                awardedMarks = totalAwarded,
                maxMarks = totalMax.coerceAtLeast(1),
                isProvisionalAiGrade = usedAiProvisional,
                feedbackSummary = feedbackLines.joinToString("\n")
            )
            val id = academicRepository.recordAssessmentAttempt(assessment.unitId, attempt)
            onComplete(attempt.copy(id = id))
        }
    }

    // --- Revision Cards & Goals ---

    fun addRevisionCard(unitId: Long, front: String, back: String, cardType: String = "FLASHCARD") {
        if (front.isBlank() || back.isBlank()) return
        viewModelScope.launch {
            academicRepository.saveRevisionCard(
                RevisionCardEntity(
                    unitId = unitId,
                    frontPrompt = front.trim(),
                    backAnswer = back.trim(),
                    cardType = cardType
                )
            )
        }
    }

    fun reviewCard(card: RevisionCardEntity, quality: Int) {
        viewModelScope.launch {
            val updated = Sm2SpacedRepetition.review(card, quality)
            academicRepository.updateRevisionCard(updated)
        }
    }

    fun addStudyGoal(
        unitId: Long?,
        title: String,
        description: String,
        goalType: String,
        dueAtEpochMs: Long?
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            academicRepository.saveStudyGoal(
                StudyGoalEntity(
                    unitId = unitId,
                    title = title.trim(),
                    description = description.trim(),
                    goalType = goalType,
                    dueAtEpochMs = dueAtEpochMs
                )
            )
        }
    }

    fun toggleGoalCompleted(goal: StudyGoalEntity) {
        viewModelScope.launch {
            academicRepository.updateStudyGoal(goal.copy(isCompleted = !goal.isCompleted))
        }
    }

    fun deleteGoal(goal: StudyGoalEntity) {
        viewModelScope.launch { academicRepository.deleteStudyGoal(goal) }
    }

    // --- Legacy Migration Bridge ---

    fun bridgeLegacyBook(bookId: Int, onDone: (Long?) -> Unit = {}) {
        viewModelScope.launch {
            val semId = currentSemester.value?.id ?: return@launch onDone(null)
            val unitId = academicRepository.bridgeLegacyBookToUnit(bookId, semId)
            onDone(unitId)
        }
    }

    fun bridgeAllLegacyBooks(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val semId = currentSemester.value?.id ?: return@launch onDone(0)
            val count = academicRepository.bridgeAllLegacyBooksToSemester(semId)
            onDone(count)
        }
    }

    // --- Cloud Sync (Supabase expanded) ---

    fun syncAllToSupabase(onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        viewModelScope.launch {
            if (!SupabaseClient.isConfigured()) {
                onFailure("Supabase URL and Anon Key are not configured.")
                return@launch
            }
            val service = SupabaseClient.getService() ?: run {
                onFailure("Invalid Supabase URL.")
                return@launch
            }
            val apiKey = SupabaseClient.anonKey.orEmpty()
            val bearer = "Bearer $apiKey"
            try {
                val units = allUnits.value
                val docs = allDocuments.value
                val goals = allStudyGoals.value
                val books = legacyRepository.allBooks.first()
                val media = legacyRepository.getAllResources().first()

                if (books.isNotEmpty()) service.upsertBooks(apiKey, bearer, books = books)
                if (media.isNotEmpty()) service.upsertMediaResources(apiKey, bearer, resources = media)
                if (units.isNotEmpty()) service.upsertAcademicUnits(apiKey, bearer, units = units)
                if (docs.isNotEmpty()) service.upsertStudyDocuments(apiKey, bearer, documents = docs)
                if (goals.isNotEmpty()) service.upsertStudyGoals(apiKey, bearer, goals = goals)
                onSuccess()
            } catch (e: Exception) {
                CrashDiagnostics.record("SYNC", "Supabase sync failed", severity = "WARN", throwable = e)
                onFailure(e.localizedMessage ?: "Cloud sync failed.")
            }
        }
    }

    companion object {
        fun computeStreakSummary(
            sessions: List<StudySessionEntity>,
            nowEpochMs: Long = System.currentTimeMillis()
        ): StudyStreakSummary {
            if (sessions.isEmpty()) return StudyStreakSummary()
            val cal = Calendar.getInstance()
            fun dayKey(epochMs: Long): Long {
                cal.timeInMillis = epochMs
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                return cal.timeInMillis
            }

            val todayKey = dayKey(nowEpochMs)
            val weekStart = todayKey - 6L * 24L * 60L * 60L * 1000L

            val todayMinutes = (sessions.filter { dayKey(it.startedAt) == todayKey }
                .sumOf { it.durationSeconds } / 60L).toInt()
            val weeklyMinutes = (sessions.filter { it.startedAt >= weekStart }
                .sumOf { it.durationSeconds } / 60L).toInt()

            val studiedDays = sessions.map { dayKey(it.startedAt) }.toSet()
            var streak = 0
            var cursor = if (studiedDays.contains(todayKey)) todayKey else todayKey - 24L * 60L * 60L * 1000L
            while (studiedDays.contains(cursor)) {
                streak++
                cursor -= 24L * 60L * 60L * 1000L
            }

            return StudyStreakSummary(
                streakDays = streak,
                todayMinutes = todayMinutes,
                weeklyMinutes = weeklyMinutes
            )
        }
    }
}

class AcademicViewModelFactory(
    private val academicRepository: AcademicRepository,
    private val legacyRepository: StudyRepository,
    private val configStore: AcademicConfigStore
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AcademicViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AcademicViewModel(academicRepository, legacyRepository, configStore) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
