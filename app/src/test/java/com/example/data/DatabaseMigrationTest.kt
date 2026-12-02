package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.academic.AcademicProgrammeEntity
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.AcademicYearEntity
import com.example.data.academic.AssessmentAttemptEntity
import com.example.data.academic.AssessmentEntity
import com.example.data.academic.AssessmentQuestionEntity
import com.example.data.academic.DocumentPageEntity
import com.example.data.academic.LearningProgressEntity
import com.example.data.academic.MediaDatabaseMigrations
import com.example.data.academic.RevisionCardEntity
import com.example.data.academic.SemesterEntity
import com.example.data.academic.StudyDatabaseMigrations
import com.example.data.academic.StudyDocumentEntity
import com.example.data.academic.StudyGoalEntity
import com.example.data.academic.StudySessionEntity
import com.example.data.academic.UnitTopicEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMigrationTest {

    @Test
    fun `studyDatabase migration 1 to 2 preserves legacy data and validates academic schema`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_study_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        createLegacyStudyDbV1(context, dbFile)

        val migratedDb = Room.databaseBuilder(context, StudyDatabase::class.java, dbFile.absolutePath)
            .addMigrations(StudyDatabaseMigrations.MIGRATION_1_2, StudyDatabaseMigrations.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        try {
            val studyDao = migratedDb.studyDao()
            val books = studyDao.getAllBooks().first()
            assertEquals(1, books.size)
            assertEquals("Geomorphology Field Notes", books[0].title)
            assertEquals("AGEG 201", books[0].course)

            val pages = studyDao.getPagesForBookSync(books[0].id)
            assertEquals(1, pages.size)
            assertEquals("Fluvial Landforms", pages[0].title)
            assertEquals("River erosion and deposition notes", pages[0].ocrText)

            val chapters = studyDao.getChaptersForBookSync(books[0].id)
            assertEquals(1, chapters.size)
            assertEquals("Drainage Basins", chapters[0].title)

            val questions = studyDao.getQuestionsForBookSync(books[0].id)
            assertEquals(1, questions.size)
            assertEquals("A", questions[0].correctOption)

            // Verify all academic tables accept reads & relational inserts cleanly including v3 hash columns
            val hierarchyDao = migratedDb.academicHierarchyDao()
            val learningDao = migratedDb.academicLearningDao()

            val progId = hierarchyDao.insertProgramme(
                AcademicProgrammeEntity(
                    code = "BSC_GEO",
                    name = "Bachelor of Science in Geography",
                    shortName = "BSc Geography",
                    institution = "Pwani University, Kenya"
                )
            )
            val yearId = hierarchyDao.insertYear(
                AcademicYearEntity(programmeId = progId, yearNumber = 1, label = "Year 1", isCurrent = true)
            )
            val semId = hierarchyDao.insertSemester(
                SemesterEntity(academicYearId = yearId, semesterNumber = 1, name = "Semester 1", isCurrent = true)
            )
            val unitId = hierarchyDao.insertUnit(
                AcademicUnitEntity(
                    semesterId = semId,
                    unitCode = "AGEG 101",
                    officialTitle = "Introduction to Physical Geography",
                    legacyBookId = books[0].id
                )
            )
            val topicId = hierarchyDao.insertTopic(
                UnitTopicEntity(unitId = unitId, title = "Lithosphere & Landforms", sequenceOrder = 1)
            )
            val docId = hierarchyDao.insertDocument(
                StudyDocumentEntity(
                    unitId = unitId,
                    topicId = topicId,
                    title = "Lecture 1 Notes",
                    documentType = "LECTURE_NOTES",
                    legacyBookId = books[0].id,
                    contentHash = "sha256_abc123",
                    importStatus = "COMPLETED"
                )
            )
            val docPageId = hierarchyDao.insertDocumentPage(
                DocumentPageEntity(documentId = docId, pageNumber = 1, legacyPageId = pages[0].id)
            )
            assertTrue(docPageId > 0)
            assertNotNull(hierarchyDao.findDocumentByHashSync(unitId, "sha256_abc123"))

            val sessionId = learningDao.insertStudySession(
                StudySessionEntity(unitId = unitId, topicId = topicId, documentId = docId, activityType = "READING", durationSeconds = 600)
            )
            val progressId = learningDao.upsertProgress(
                LearningProgressEntity(scopeKey = "UNIT:$unitId", unitId = unitId, completionPercent = 25)
            )
            val assessmentId = learningDao.insertAssessment(
                AssessmentEntity(unitId = unitId, topicId = topicId, title = "CAT 1 Drill", assessmentKind = "CAT_SIMULATION")
            )
            learningDao.insertAssessmentQuestions(
                listOf(
                    AssessmentQuestionEntity(
                        assessmentId = assessmentId,
                        sequenceOrder = 1,
                        questionType = "SHORT_ANSWER",
                        promptText = "Define hydraulic action.",
                        markingSchemeOrAnswer = "Force of moving water against river banks."
                    )
                )
            )
            val attemptId = learningDao.insertAttempt(
                AssessmentAttemptEntity(assessmentId = assessmentId, maxMarks = 1, awardedMarks = 1f)
            )
            val cardId = learningDao.insertRevisionCard(
                RevisionCardEntity(unitId = unitId, topicId = topicId, frontPrompt = "Attrition", backAnswer = "Collision of rock load")
            )
            val goalId = learningDao.insertStudyGoal(
                StudyGoalEntity(unitId = unitId, title = "Revise Fluvial Processes", goalType = "DAILY_TARGET", targetMinutesPerDay = 45)
            )

            assertTrue(sessionId > 0 && progressId > 0 && attemptId > 0 && cardId > 0 && goalId > 0)
            assertNotNull(hierarchyDao.getUnitByIdSync(unitId))
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `studyDatabase migration 2 to 3 preserves existing documents and initializes hash columns`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v2_v3_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // Create a v1 schema, migrate it to v2 cleanly, insert v2 document, then upgrade v2 -> v3
        createLegacyStudyDbV1(context, dbFile)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        if (oldVersion == 1 && newVersion == 2) {
                            StudyDatabaseMigrations.MIGRATION_1_2.migrate(db)
                        }
                    }
                })
                .build()
        )
        val writableV2 = helper.writableDatabase
        writableV2.execSQL(
            """
            INSERT INTO `academic_programmes` (`id`, `code`, `name`, `shortName`, `institution`, `facultyOrSchool`, `totalYears`, `isActive`, `createdAt`, `updatedAt`, `syncStatus`, `remoteId`)
            VALUES (1, 'BSC_GEO', 'Bachelor of Science in Geography', 'BSc Geography', 'Pwani University, Kenya', 'School of Humanities & Social Sciences', 4, 1, 1000, 1000, 'LOCAL', NULL)
            """.trimIndent()
        )
        writableV2.execSQL(
            """
            INSERT INTO `academic_years` (`id`, `programmeId`, `yearNumber`, `label`, `academicCalendarYear`, `isCurrent`, `createdAt`, `updatedAt`)
            VALUES (1, 1, 1, 'Year 1', '', 1, 1000, 1000)
            """.trimIndent()
        )
        writableV2.execSQL(
            """
            INSERT INTO `academic_semesters` (`id`, `academicYearId`, `semesterNumber`, `name`, `startDateEpochMs`, `endDateEpochMs`, `isCurrent`, `createdAt`, `updatedAt`)
            VALUES (1, 1, 1, 'Semester 1', NULL, NULL, 1, 1000, 1000)
            """.trimIndent()
        )
        writableV2.execSQL(
            """
            INSERT INTO `academic_units` (`id`, `semesterId`, `unitCode`, `officialTitle`, `description`, `lecturerName`, `lecturerContact`, `creditHours`, `learningOutcomes`, `courseOutlineText`, `syllabusSourceDocId`, `isOfficialVerified`, `legacyBookId`, `timetableSlot`, `cat1DateEpochMs`, `cat2DateEpochMs`, `examDateEpochMs`, `progressPercent`, `createdAt`, `updatedAt`, `syncStatus`, `remoteId`)
            VALUES (1, 1, 'AGEG 102', 'Human Geography', '', 'Dr. Test', '', 3.0, '', '', NULL, 1, NULL, '', NULL, NULL, NULL, 0, 1000, 1000, 'LOCAL', NULL)
            """.trimIndent()
        )
        writableV2.execSQL(
            """
            INSERT INTO `study_documents` (`id`, `unitId`, `topicId`, `title`, `documentType`, `sourceAuthority`, `lecturerOrAuthor`, `filePath`, `mimeType`, `fileSizeBytes`, `pageCount`, `extractedFullText`, `ocrStatus`, `isAvailableOffline`, `lastOpenedPage`, `legacyBookId`, `createdAt`, `updatedAt`, `syncStatus`, `remoteId`)
            VALUES (1, 1, NULL, 'Settlement Lecture 1', 'LECTURE_NOTES', 'LECTURER_OFFICIAL', 'Dr. Test', NULL, 'text/plain', 200, 1, 'Urban hierarchy models', 'COMPLETED', 1, 1, NULL, 1000, 1000, 'LOCAL', NULL)
            """.trimIndent()
        )
        writableV2.close()
        helper.close()

        val upgradedV3 = Room.databaseBuilder(context, StudyDatabase::class.java, dbFile.absolutePath)
            .addMigrations(StudyDatabaseMigrations.MIGRATION_1_2, StudyDatabaseMigrations.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val docs = upgradedV3.academicHierarchyDao().getDocumentsForUnit(1L).first()
            assertEquals(1, docs.size)
            assertEquals("Settlement Lecture 1", docs[0].title)
            assertEquals("COMPLETED", docs[0].importStatus)
            assertNull(docs[0].contentHash)
        } finally {
            upgradedV3.close()
            dbFile.delete()
        }
    }

    @Test
    fun `mediaDatabase migration 1 to 2 preserves existing media resources and progress`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_media_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        createLegacyMediaDbV1(context, dbFile)

        val migratedDb = Room.databaseBuilder(context, MediaDatabase::class.java, dbFile.absolutePath)
            .addMigrations(MediaDatabaseMigrations.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val mediaDao = migratedDb.mediaDao()
            val resources = mediaDao.getAllResources().first()
            assertEquals(1, resources.size)
            assertEquals("Fieldwork Briefing Audio", resources[0].title)
            assertNull(resources[0].unitId)
            assertNull(resources[0].topicId)

            val progress = mediaDao.getProgressForResource(resources[0].id)
            assertNotNull(progress)
            assertEquals(55, progress?.progressPercentage)
            assertEquals(330, progress?.lastPositionSeconds)

            mediaDao.updateResource(resources[0].copy(unitId = 10L, topicId = 2L))
            val updated = mediaDao.getResourceById(resources[0].id)
            assertEquals(10L, updated?.unitId)
            assertEquals(2L, updated?.topicId)
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun createLegacyStudyDbV1(context: Context, dbFile: File) {
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `books` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `description` TEXT NOT NULL,
                            `course` TEXT NOT NULL,
                            `subject` TEXT NOT NULL,
                            `coverImageUri` TEXT,
                            `author` TEXT NOT NULL,
                            `dateCreated` INTEGER NOT NULL,
                            `completionProgress` INTEGER NOT NULL,
                            `lastReadPageNumber` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `pages` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `bookId` INTEGER NOT NULL,
                            `pageNumber` INTEGER NOT NULL,
                            `imageUri` TEXT NOT NULL,
                            `title` TEXT,
                            `ocrText` TEXT,
                            `isBookmarked` INTEGER NOT NULL,
                            `personalNotes` TEXT,
                            FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_pages_bookId` ON `pages` (`bookId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `chapters` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `bookId` INTEGER NOT NULL,
                            `title` TEXT NOT NULL,
                            `startPageNumber` INTEGER NOT NULL,
                            FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_chapters_bookId` ON `chapters` (`bookId`)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `saved_questions` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `bookId` INTEGER NOT NULL,
                            `pageId` INTEGER,
                            `questionText` TEXT NOT NULL,
                            `optionA` TEXT NOT NULL,
                            `optionB` TEXT NOT NULL,
                            `optionC` TEXT NOT NULL,
                            `optionD` TEXT NOT NULL,
                            `correctOption` TEXT NOT NULL,
                            `difficulty` TEXT NOT NULL,
                            `userAnswer` TEXT,
                            FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_questions_bookId` ON `saved_questions` (`bookId`)")

                    db.execSQL(
                        """
                        INSERT INTO `books` (`id`, `title`, `description`, `course`, `subject`, `coverImageUri`, `author`, `dateCreated`, `completionProgress`, `lastReadPageNumber`)
                        VALUES (1, 'Geomorphology Field Notes', 'River basin processes', 'AGEG 201', 'Physical Geography', NULL, 'Dr. Lecturer', 1700000000000, 50, 1)
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO `pages` (`id`, `bookId`, `pageNumber`, `imageUri`, `title`, `ocrText`, `isBookmarked`, `personalNotes`)
                        VALUES (10, 1, 1, '/tmp/page1.jpg', 'Fluvial Landforms', 'River erosion and deposition notes', 1, '[STATUS:UNDERSTAND]\nKey exam section')
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO `chapters` (`id`, `bookId`, `title`, `startPageNumber`)
                        VALUES (1, 1, 'Drainage Basins', 1)
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO `saved_questions` (`id`, `bookId`, `pageId`, `questionText`, `optionA`, `optionB`, `optionC`, `optionD`, `correctOption`, `difficulty`, `userAnswer`)
                        VALUES (1, 1, 10, 'Which process involves rock-on-rock collision?', 'Attrition', 'Solution', 'Suspension', 'Saltation', 'A', 'Medium', 'A')
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        helper.writableDatabase.close()
        helper.close()
    }

    private fun createLegacyMediaDbV1(context: Context, dbFile: File) {
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `media_resources` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `description` TEXT NOT NULL,
                            `bookId` INTEGER NOT NULL,
                            `type` TEXT NOT NULL,
                            `fileUrl` TEXT,
                            `externalUrl` TEXT,
                            `youtubeVideoId` TEXT,
                            `durationSeconds` INTEGER NOT NULL,
                            `pageCount` INTEGER NOT NULL,
                            `fileSize` INTEGER NOT NULL,
                            `mimeType` TEXT,
                            `sortOrder` INTEGER NOT NULL,
                            `dateCreated` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `media_progress` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `resourceId` INTEGER NOT NULL,
                            `progressPercentage` INTEGER NOT NULL,
                            `lastPositionSeconds` INTEGER NOT NULL,
                            `lastPage` INTEGER NOT NULL,
                            `isCompleted` INTEGER NOT NULL,
                            `lastAccessedAt` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_media_progress_resourceId` ON `media_progress` (`resourceId`)")

                    db.execSQL(
                        """
                        INSERT INTO `media_resources` (`id`, `title`, `description`, `bookId`, `type`, `fileUrl`, `externalUrl`, `youtubeVideoId`, `durationSeconds`, `pageCount`, `fileSize`, `mimeType`, `sortOrder`, `dateCreated`)
                        VALUES (5, 'Fieldwork Briefing Audio', 'Coastal survey prep', 1, 'Audio', '/tmp/audio.mp3', NULL, NULL, 600, 0, 1024, 'audio/mpeg', 1, 1700000000000)
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO `media_progress` (`id`, `resourceId`, `progressPercentage`, `lastPositionSeconds`, `lastPage`, `isCompleted`, `lastAccessedAt`)
                        VALUES (1, 5, 55, 330, 1, 0, 1700000005000)
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        helper.writableDatabase.close()
        helper.close()
    }
}
