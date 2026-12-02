package com.example.data.academic

import com.example.data.MediaDao
import com.example.data.MediaResource
import com.example.data.StudyDao
import com.example.data.config.AcademicConfigStore
import com.example.data.config.AcademicDefaults
import com.example.data.config.AcademicUserConfig
import com.example.data.config.AiConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Coordinates the degree-wide BSc Geography academic hierarchy, configurable academic periods,
 * non-destructive legacy Book/Page bridging, and genuine study/assessment tracking.
 */
class AcademicRepository(
    private val hierarchyDao: AcademicHierarchyDao,
    private val learningDao: AcademicLearningDao,
    private val studyDao: StudyDao,
    private val mediaDao: MediaDao,
    private val configStore: AcademicConfigStore
) {

    val userConfig: Flow<AcademicUserConfig> = configStore.configFlow
    val activeProgramme: Flow<AcademicProgrammeEntity?> = hierarchyDao.getActiveProgramme()
    val currentSemester: Flow<SemesterEntity?> = hierarchyDao.getCurrentSemester()
    val allUnits: Flow<List<AcademicUnitEntity>> = hierarchyDao.getAllUnits()
    val allTopics: Flow<List<UnitTopicEntity>> = hierarchyDao.getAllTopics()
    val allDocuments: Flow<List<StudyDocumentEntity>> = hierarchyDao.getAllDocuments()
    val allAssessments: Flow<List<AssessmentEntity>> = learningDao.getAllAssessments()
    val allAttempts: Flow<List<AssessmentAttemptEntity>> = learningDao.getAllAttempts()
    val allRevisionCards: Flow<List<RevisionCardEntity>> = learningDao.getAllRevisionCards()
    val allStudyGoals: Flow<List<StudyGoalEntity>> = learningDao.getAllStudyGoals()
    val allStudySessions: Flow<List<StudySessionEntity>> = learningDao.getAllStudySessions()
    val allLegacyBooks = studyDao.getAllBooks()

    fun getYearsForProgramme(programmeId: Long): Flow<List<AcademicYearEntity>> =
        hierarchyDao.getYearsForProgramme(programmeId)

    fun getSemestersForYear(yearId: Long): Flow<List<SemesterEntity>> =
        hierarchyDao.getSemestersForYear(yearId)

    fun getUnitsForSemester(semesterId: Long): Flow<List<AcademicUnitEntity>> =
        hierarchyDao.getUnitsForSemester(semesterId)

    fun getUnitById(unitId: Long): Flow<AcademicUnitEntity?> =
        hierarchyDao.getUnitById(unitId)

    fun getTopLevelTopicsForUnit(unitId: Long): Flow<List<UnitTopicEntity>> =
        hierarchyDao.getTopLevelTopicsForUnit(unitId)

    fun getAllTopicsForUnit(unitId: Long): Flow<List<UnitTopicEntity>> =
        hierarchyDao.getAllTopicsForUnit(unitId)

    fun getSubtopicsForTopic(parentTopicId: Long): Flow<List<UnitTopicEntity>> =
        hierarchyDao.getSubtopicsForTopic(parentTopicId)

    fun getDocumentsForUnit(unitId: Long): Flow<List<StudyDocumentEntity>> =
        hierarchyDao.getDocumentsForUnit(unitId)

    fun getDocumentById(documentId: Long): Flow<StudyDocumentEntity?> =
        hierarchyDao.getDocumentById(documentId)

    fun getPagesForDocument(documentId: Long): Flow<List<DocumentPageEntity>> =
        hierarchyDao.getPagesForDocument(documentId)

    fun searchDocuments(query: String): Flow<List<StudyDocumentEntity>> =
        hierarchyDao.searchDocuments(query)

    fun getAssessmentsForUnit(unitId: Long): Flow<List<AssessmentEntity>> =
        learningDao.getAssessmentsForUnit(unitId)

    fun getQuestionsForAssessment(assessmentId: Long): Flow<List<AssessmentQuestionEntity>> =
        learningDao.getQuestionsForAssessment(assessmentId)

    fun getAttemptsForAssessment(assessmentId: Long): Flow<List<AssessmentAttemptEntity>> =
        learningDao.getAttemptsForAssessment(assessmentId)

    fun getResourcesForUnit(unitId: Long): Flow<List<MediaResource>> =
        mediaDao.getResourcesForUnit(unitId)

    fun getDueRevisionCards(nowEpochMs: Long = System.currentTimeMillis()): Flow<List<RevisionCardEntity>> =
        learningDao.getDueRevisionCards(nowEpochMs)

    fun getMistakeRevisionCards(): Flow<List<RevisionCardEntity>> =
        learningDao.getMistakeRevisionCards()

    fun getTotalStudySecondsSince(sinceEpochMs: Long): Flow<Long> =
        learningDao.getTotalStudySecondsSince(sinceEpochMs)

    /**
     * Seeds ONLY the configurable BSc Geography (Pwani University, Kenya) programme shell
     * and Year 1..N / Semester 1..2 structure if no programme exists yet.
     * Never fabricates registered units, lecturers, syllabi, exam dates, or marks.
     */
    suspend fun ensureInitialAcademicStructure(): Long {
        val existing = hierarchyDao.getActiveProgrammeSync()
        if (existing != null) {
            return existing.id
        }

        val config = configStore.configFlow.first()
        val now = System.currentTimeMillis()
        val programmeId = hierarchyDao.insertProgramme(
            AcademicProgrammeEntity(
                code = config.programmeCode.ifBlank { AcademicDefaults.PROGRAMME_CODE },
                name = config.programmeName.ifBlank { AcademicDefaults.PROGRAMME_NAME },
                shortName = config.programmeShortName.ifBlank { AcademicDefaults.PROGRAMME_SHORT_NAME },
                institution = config.institutionName.ifBlank { AcademicDefaults.INSTITUTION_NAME },
                totalYears = config.totalYears.coerceIn(1, 6),
                isActive = true,
                createdAt = now,
                updatedAt = now
            )
        )

        val totalYears = config.totalYears.coerceIn(1, 6)
        val activeYear = config.activeYearNumber.coerceIn(1, totalYears)
        val activeSem = config.activeSemesterNumber.coerceIn(1, AcademicDefaults.DEFAULT_SEMESTERS_PER_YEAR)

        for (yearNum in 1..totalYears) {
            val isCurrentYear = (yearNum == activeYear)
            val yearId = hierarchyDao.insertYear(
                AcademicYearEntity(
                    programmeId = programmeId,
                    yearNumber = yearNum,
                    label = "Year $yearNum",
                    isCurrent = isCurrentYear,
                    createdAt = now,
                    updatedAt = now
                )
            )
            for (semNum in 1..AcademicDefaults.DEFAULT_SEMESTERS_PER_YEAR) {
                hierarchyDao.insertSemester(
                    SemesterEntity(
                        academicYearId = yearId,
                        semesterNumber = semNum,
                        name = "Semester $semNum",
                        isCurrent = isCurrentYear && (semNum == activeSem),
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
        return programmeId
    }

    suspend fun setActiveYearAndSemester(yearNumber: Int, semesterNumber: Int) {
        val programme = hierarchyDao.getActiveProgrammeSync() ?: return
        val years = hierarchyDao.getYearsForProgrammeSync(programme.id)
        val targetYear = years.firstOrNull { it.yearNumber == yearNumber } ?: return
        hierarchyDao.markCurrentYear(programme.id, yearNumber)

        val semesters = hierarchyDao.getSemestersForYearSync(targetYear.id)
        val targetSemester = semesters.firstOrNull { it.semesterNumber == semesterNumber } ?: return
        hierarchyDao.markCurrentSemesterById(targetSemester.id)
        configStore.setActiveAcademicPeriod(yearNumber, semesterNumber)
    }

    suspend fun addAcademicYear(programmeId: Long, yearNumber: Int, label: String, calendarYear: String = ""): Long {
        val now = System.currentTimeMillis()
        return hierarchyDao.insertYear(
            AcademicYearEntity(
                programmeId = programmeId,
                yearNumber = yearNumber,
                label = label.ifBlank { "Year $yearNumber" },
                academicCalendarYear = calendarYear.trim(),
                isCurrent = false,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun addSemesterToYear(yearId: Long, semesterNumber: Int, name: String): Long {
        val now = System.currentTimeMillis()
        return hierarchyDao.insertSemester(
            SemesterEntity(
                academicYearId = yearId,
                semesterNumber = semesterNumber,
                name = name.ifBlank { "Semester $semesterNumber" },
                isCurrent = false,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun saveUnit(unit: AcademicUnitEntity): Long {
        val now = System.currentTimeMillis()
        return if (unit.id == 0L) {
            hierarchyDao.insertUnit(unit.copy(createdAt = now, updatedAt = now))
        } else {
            hierarchyDao.updateUnit(unit.copy(updatedAt = now))
            unit.id
        }
    }

    suspend fun deleteUnit(unit: AcademicUnitEntity) = hierarchyDao.deleteUnit(unit)

    suspend fun saveTopic(topic: UnitTopicEntity): Long {
        val now = System.currentTimeMillis()
        val savedId = if (topic.id == 0L) {
            hierarchyDao.insertTopic(topic.copy(createdAt = now, updatedAt = now))
        } else {
            hierarchyDao.updateTopic(topic.copy(updatedAt = now))
            topic.id
        }
        recomputeUnitProgress(topic.unitId)
        return savedId
    }

    suspend fun deleteTopic(topic: UnitTopicEntity) {
        hierarchyDao.deleteTopic(topic)
        recomputeUnitProgress(topic.unitId)
    }

    suspend fun insertTopicsBatch(unitId: Long, topics: List<UnitTopicEntity>) {
        if (topics.isEmpty()) return
        hierarchyDao.insertTopics(topics)
        recomputeUnitProgress(unitId)
    }

    suspend fun findDuplicateDocument(unitId: Long, contentHash: String): StudyDocumentEntity? =
        hierarchyDao.findDocumentByHashSync(unitId, contentHash)

    suspend fun saveStudyDocument(document: StudyDocumentEntity, pages: List<DocumentPageEntity> = emptyList()): Long {
        val now = System.currentTimeMillis()
        val docId = if (document.id == 0L) {
            hierarchyDao.insertDocument(document.copy(pageCount = if (pages.isNotEmpty()) pages.size else document.pageCount, createdAt = now, updatedAt = now))
        } else {
            hierarchyDao.updateDocument(document.copy(updatedAt = now))
            document.id
        }
        if (pages.isNotEmpty()) {
            val boundPages = pages.mapIndexed { idx, page ->
                page.copy(
                    documentId = docId,
                    pageNumber = if (page.pageNumber <= 0) idx + 1 else page.pageNumber,
                    updatedAt = now
                )
            }
            hierarchyDao.insertDocumentPages(boundPages)
        }
        return docId
    }

    suspend fun deleteDocument(document: StudyDocumentEntity) = hierarchyDao.deleteDocument(document)

    suspend fun updateDocumentPage(page: DocumentPageEntity) {
        hierarchyDao.updateDocumentPage(page.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun recordStudySession(session: StudySessionEntity): Long {
        val id = learningDao.insertStudySession(session)
        session.unitId?.let { recomputeUnitProgress(it) }
        return id
    }

    suspend fun recomputeUnitProgress(unitId: Long) {
        val unit = hierarchyDao.getUnitByIdSync(unitId) ?: return
        val topics = hierarchyDao.getTopLevelTopicsForUnit(unitId).first()
        val completionPercent = if (topics.isEmpty()) {
            0
        } else {
            val completedCount = topics.count { it.isCompleted || it.masteryStatus == "MASTERED" }
            ((completedCount.toFloat() / topics.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
        }

        val sessions = learningDao.getSessionsForUnit(unitId).first()
        val totalSeconds = sessions.sumOf { it.durationSeconds }
        val lastStudiedAt = sessions.maxOfOrNull { it.endedAt ?: it.startedAt }

        val unitAssessments = learningDao.getAssessmentsForUnit(unitId).first()
        val completedAttempts = unitAssessments.flatMap { assessment ->
            learningDao.getAttemptsForAssessment(assessment.id).first()
        }.filter { it.completedAt != null && it.maxMarks > 0 && it.awardedMarks != null }

        val avgScorePercent = if (completedAttempts.isNotEmpty()) {
            completedAttempts.map { ((it.awardedMarks ?: 0f) / it.maxMarks.toFloat()) * 100f }.average().toFloat()
        } else null

        val existingProgress = learningDao.getProgressByScopeSync("UNIT:$unitId")
        val now = System.currentTimeMillis()
        learningDao.upsertProgress(
            LearningProgressEntity(
                id = existingProgress?.id ?: 0L,
                scopeKey = "UNIT:$unitId",
                unitId = unitId,
                topicId = null,
                completionPercent = completionPercent,
                masteryScorePercent = avgScorePercent?.toInt()?.coerceIn(0, 100) ?: completionPercent,
                totalStudySeconds = totalSeconds,
                assessmentsCompleted = completedAttempts.size,
                averageAssessmentScore = avgScorePercent,
                lastStudiedAt = lastStudiedAt,
                updatedAt = now
            )
        )
        hierarchyDao.updateUnit(unit.copy(progressPercent = completionPercent, updatedAt = now))
    }

    suspend fun saveRevisionCard(card: RevisionCardEntity): Long = learningDao.insertRevisionCard(card)

    suspend fun updateRevisionCard(card: RevisionCardEntity) = learningDao.updateRevisionCard(card)

    suspend fun deleteRevisionCard(card: RevisionCardEntity) = learningDao.deleteRevisionCard(card)

    suspend fun saveStudyGoal(goal: StudyGoalEntity): Long = learningDao.insertStudyGoal(goal)

    suspend fun updateStudyGoal(goal: StudyGoalEntity) =
        learningDao.updateStudyGoal(goal.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteStudyGoal(goal: StudyGoalEntity) = learningDao.deleteStudyGoal(goal)

    suspend fun saveAssessmentWithQuestions(
        assessment: AssessmentEntity,
        questions: List<AssessmentQuestionEntity>
    ): Long {
        val assessmentId = learningDao.insertAssessment(assessment)
        if (questions.isNotEmpty()) {
            learningDao.insertAssessmentQuestions(
                questions.mapIndexed { idx, q ->
                    q.copy(
                        assessmentId = assessmentId,
                        sequenceOrder = if (q.sequenceOrder <= 0) idx + 1 else q.sequenceOrder
                    )
                }
            )
        }
        return assessmentId
    }

    suspend fun deleteAssessment(assessment: AssessmentEntity) = learningDao.deleteAssessment(assessment)

    suspend fun recordAssessmentAttempt(unitId: Long, attempt: AssessmentAttemptEntity): Long {
        val attemptId = learningDao.insertAttempt(attempt)
        recomputeUnitProgress(unitId)
        return attemptId
    }

    suspend fun linkMediaResourceToUnit(resource: MediaResource, unitId: Long, topicId: Long? = null) {
        mediaDao.updateResource(resource.copy(unitId = unitId, topicId = topicId))
    }

    suspend fun bridgeAllLegacyBooksToSemester(targetSemesterId: Long): Int {
        val legacyBooks = studyDao.getAllBooks().first()
        var bridgedCount = 0
        legacyBooks.forEach { book ->
            val existing = hierarchyDao.getUnitByLegacyBookIdSync(book.id)
            if (existing == null) {
                val created = bridgeLegacyBookToUnit(book.id, targetSemesterId)
                if (created != null) bridgedCount++
            }
        }
        return bridgedCount
    }

    /**
     * Non-destructively bridges an existing legacy Book (and its scanned Pages) into an
     * AcademicUnitEntity + StudyDocumentEntity + DocumentPageEntity entries.
     * Legacy rows in `books` and `pages` remain untouched.
     */
    suspend fun bridgeLegacyBookToUnit(
        bookId: Int,
        targetSemesterId: Long,
        unitCode: String = ""
    ): Long? {
        val existingUnit = hierarchyDao.getUnitByLegacyBookIdSync(bookId)
        if (existingUnit != null) {
            return existingUnit.id
        }

        val book = studyDao.getBookByIdSync(bookId) ?: return null
        val legacyPages = studyDao.getPagesForBookSync(bookId)
        val now = System.currentTimeMillis()

        val resolvedCode = unitCode.trim().ifBlank {
            book.course.trim().takeIf { it.isNotEmpty() } ?: "LEGACY-$bookId"
        }

        val unitId = hierarchyDao.insertUnit(
            AcademicUnitEntity(
                semesterId = targetSemesterId,
                unitCode = resolvedCode,
                officialTitle = book.title,
                description = book.description,
                lecturerName = book.author,
                isOfficialVerified = false,
                legacyBookId = book.id,
                progressPercent = 0,
                createdAt = book.dateCreated,
                updatedAt = now
            )
        )

        val documentId = hierarchyDao.insertDocument(
            StudyDocumentEntity(
                unitId = unitId,
                title = book.title,
                documentType = "SCANNED_PAGE_SET",
                sourceAuthority = AiConfig.SourceAuthority.STUDENT_PERSONAL,
                lecturerOrAuthor = book.author,
                pageCount = legacyPages.size,
                extractedFullText = legacyPages.mapNotNull { it.ocrText?.takeIf(String::isNotBlank) }
                    .joinToString("\n\n")
                    .ifBlank { null },
                ocrStatus = if (legacyPages.any { !it.ocrText.isNullOrBlank() }) "COMPLETED" else "NONE",
                isAvailableOffline = true,
                lastOpenedPage = book.lastReadPageNumber,
                legacyBookId = book.id,
                createdAt = book.dateCreated,
                updatedAt = now
            )
        )

        if (legacyPages.isNotEmpty()) {
            val mappedPages = legacyPages.map { page ->
                DocumentPageEntity(
                    documentId = documentId,
                    pageNumber = page.pageNumber,
                    title = page.title,
                    imagePath = page.imageUri,
                    extractedText = page.ocrText,
                    personalNotes = page.personalNotes,
                    studyStatus = when {
                        page.personalNotes?.startsWith("[STATUS:HELP]") == true -> "NEEDS_HELP"
                        page.personalNotes?.startsWith("[STATUS:UNDERSTAND]") == true -> "UNDERSTAND"
                        else -> "LEARNING"
                    },
                    isBookmarked = page.isBookmarked,
                    legacyPageId = page.id,
                    updatedAt = now
                )
            }
            hierarchyDao.insertDocumentPages(mappedPages)
        }

        val mediaResources = mediaDao.getResourcesForBookSync(book.id)
        mediaResources.forEach { res ->
            if (res.unitId == null) {
                mediaDao.updateResource(res.copy(unitId = unitId))
            }
        }

        return unitId
    }
}
