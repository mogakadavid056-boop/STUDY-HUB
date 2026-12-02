package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.academic.AcademicRepository
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.StudySessionEntity
import com.example.data.academic.UnitTopicEntity
import com.example.data.config.AcademicConfigStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AcademicRepositoryTest {

    private lateinit var studyDb: StudyDatabase
    private lateinit var mediaDb: MediaDatabase
    private lateinit var configStore: AcademicConfigStore
    private lateinit var repository: AcademicRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        studyDb = Room.inMemoryDatabaseBuilder(context, StudyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        mediaDb = Room.inMemoryDatabaseBuilder(context, MediaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        configStore = AcademicConfigStore(context)
        repository = AcademicRepository(
            hierarchyDao = studyDb.academicHierarchyDao(),
            learningDao = studyDb.academicLearningDao(),
            studyDao = studyDb.studyDao(),
            mediaDao = mediaDb.mediaDao(),
            configStore = configStore
        )
    }

    @After
    fun teardown() {
        studyDb.close()
        mediaDb.close()
    }

    @Test
    fun `initial bootstrap configures Pwani University BSc Geography without fabricating units`() = runBlocking {
        val progId = repository.ensureInitialAcademicStructure()
        // Calling a second time must be idempotent
        val secondProgId = repository.ensureInitialAcademicStructure()
        assertEquals(progId, secondProgId)

        val programme = repository.activeProgramme.first()
        assertNotNull(programme)
        assertEquals("Pwani University, Kenya", programme?.institution)
        assertEquals("Bachelor of Science in Geography", programme?.name)
        assertEquals("BSc Geography", programme?.shortName)

        val years = repository.getYearsForProgramme(progId).first()
        assertEquals(4, years.size)
        assertEquals(listOf(1, 2, 3, 4), years.map { it.yearNumber })

        val totalSemesters = years.sumOf { year ->
            repository.getSemestersForYear(year.id).first().size
        }
        assertEquals(8, totalSemesters)

        // Critical rule: no invented units, assessments, or study goals
        assertTrue(repository.allUnits.first().isEmpty())
        assertTrue(repository.allAssessments.first().isEmpty())
        assertTrue(repository.allStudyGoals.first().isEmpty())
    }

    @Test
    fun `active year and semester switch persists across Room and DataStore`() = runBlocking {
        val progId = repository.ensureInitialAcademicStructure()
        repository.setActiveYearAndSemester(yearNumber = 2, semesterNumber = 2)

        val years = repository.getYearsForProgramme(progId).first()
        assertEquals(2, years.first { it.isCurrent }.yearNumber)

        val currentSem = repository.currentSemester.first()
        assertNotNull(currentSem)
        assertEquals(2, currentSem?.semesterNumber)

        val userConfig = repository.userConfig.first()
        assertEquals(2, userConfig.activeYearNumber)
        assertEquals(2, userConfig.activeSemesterNumber)
    }

    @Test
    fun `unit topic completion and study sessions compute genuine progress`() = runBlocking {
        repository.ensureInitialAcademicStructure()
        val semesterId = repository.currentSemester.first()!!.id

        val unitId = repository.saveUnit(
            AcademicUnitEntity(
                semesterId = semesterId,
                unitCode = "AGEG 204",
                officialTitle = "Climatology",
                lecturerName = "Verified Lecturer",
                isOfficialVerified = true
            )
        )

        val t1Id = repository.saveTopic(
            UnitTopicEntity(unitId = unitId, sequenceOrder = 1, title = "Atmospheric Circulation", isCompleted = true, masteryStatus = "MASTERED")
        )
        repository.saveTopic(
            UnitTopicEntity(unitId = unitId, sequenceOrder = 2, title = "Rainfall Regimes of East Africa", isCompleted = false)
        )
        // Subtopic under Topic 1 should not inflate top-level topic denominator unexpectedly
        repository.saveTopic(
            UnitTopicEntity(unitId = unitId, parentTopicId = t1Id, sequenceOrder = 1, title = "Hadley Cell")
        )

        repository.recordStudySession(
            StudySessionEntity(unitId = unitId, topicId = t1Id, activityType = "READING", durationSeconds = 900)
        )

        val unit = repository.getUnitById(unitId).first()
        assertEquals(50, unit?.progressPercent)

        val progress = studyDb.academicLearningDao().getProgressByScopeSync("UNIT:$unitId")
        assertNotNull(progress)
        assertEquals(50, progress?.completionPercent)
        assertEquals(900L, progress?.totalStudySeconds)
    }

    @Test
    fun `legacy book bridges non destructively into academic unit and study document`() = runBlocking {
        repository.ensureInitialAcademicStructure()
        val semesterId = repository.currentSemester.first()!!.id

        val legacyBookId = studyDb.studyDao().insertBook(
            Book(
                title = "Remote Sensing Basics",
                description = "GIS & Satellite Imagery",
                course = "AGEG 302",
                subject = "GIS",
                author = "Prof. Lecturer"
            )
        ).toInt()
        studyDb.studyDao().insertPage(
            Page(
                bookId = legacyBookId,
                pageNumber = 1,
                imageUri = "/tmp/rs_p1.jpg",
                title = "Spectral Bands",
                ocrText = "Visible and near-infrared reflectance",
                isBookmarked = true
            )
        )

        val bridgedUnitId = repository.bridgeLegacyBookToUnit(legacyBookId, semesterId, "AGEG 302")
        assertNotNull(bridgedUnitId)

        val unit = repository.getUnitById(bridgedUnitId!!).first()
        assertEquals("AGEG 302", unit?.unitCode)
        assertEquals(legacyBookId, unit?.legacyBookId)

        val docs = repository.getDocumentsForUnit(bridgedUnitId).first()
        assertEquals(1, docs.size)
        val docPages = repository.getPagesForDocument(docs[0].id).first()
        assertEquals(1, docPages.size)
        assertEquals("Visible and near-infrared reflectance", docPages[0].extractedText)

        // Legacy book remains intact
        assertNotNull(studyDb.studyDao().getBookByIdSync(legacyBookId))
    }

    @Test
    fun `findDuplicateDocument detects matching SHA256 within same unit cleanly`() = runBlocking {
        repository.ensureInitialAcademicStructure()
        val semesterId = repository.currentSemester.first()!!.id
        val unitId = repository.saveUnit(
            AcademicUnitEntity(semesterId = semesterId, unitCode = "AGEG 310", officialTitle = "Hydrology")
        )
        val bundle = com.example.data.documents.DocumentImportManager.importTextDocument(
            unitId = unitId,
            topicId = null,
            title = "Water Balance Lecture",
            rawText = "Precipitation = Runoff + Evapotranspiration + Change in Storage",
            documentType = "LECTURE_NOTES"
        )
        val docId = repository.saveStudyDocument(bundle.document, bundle.pages)
        assertTrue(docId > 0)

        val duplicate = repository.findDuplicateDocument(unitId, bundle.document.contentHash!!)
        assertNotNull(duplicate)
        assertEquals("Water Balance Lecture", duplicate?.title)
    }
}
