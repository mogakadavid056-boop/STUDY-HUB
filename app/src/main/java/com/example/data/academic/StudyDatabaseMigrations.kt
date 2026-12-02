package com.example.data.academic

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Versioned SQLite migrations for StudyDatabase.
 * Never drops or clears legacy tables (`books`, `pages`, `chapters`, `saved_questions`).
 */
object StudyDatabaseMigrations {

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // 1. academic_programmes
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `academic_programmes` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `code` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `shortName` TEXT NOT NULL,
                    `institution` TEXT NOT NULL,
                    `facultyOrSchool` TEXT NOT NULL,
                    `totalYears` INTEGER NOT NULL,
                    `isActive` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `syncStatus` TEXT NOT NULL,
                    `remoteId` TEXT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_academic_programmes_code` ON `academic_programmes` (`code`)")

            // 2. academic_years
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `academic_years` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `programmeId` INTEGER NOT NULL,
                    `yearNumber` INTEGER NOT NULL,
                    `label` TEXT NOT NULL,
                    `academicCalendarYear` TEXT NOT NULL,
                    `isCurrent` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    FOREIGN KEY(`programmeId`) REFERENCES `academic_programmes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_academic_years_programmeId` ON `academic_years` (`programmeId`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_academic_years_programmeId_yearNumber` ON `academic_years` (`programmeId`, `yearNumber`)")

            // 3. academic_semesters
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `academic_semesters` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `academicYearId` INTEGER NOT NULL,
                    `semesterNumber` INTEGER NOT NULL,
                    `name` TEXT NOT NULL,
                    `startDateEpochMs` INTEGER,
                    `endDateEpochMs` INTEGER,
                    `isCurrent` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    FOREIGN KEY(`academicYearId`) REFERENCES `academic_years`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_academic_semesters_academicYearId` ON `academic_semesters` (`academicYearId`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_academic_semesters_academicYearId_semesterNumber` ON `academic_semesters` (`academicYearId`, `semesterNumber`)")

            // 4. academic_units
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `academic_units` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `semesterId` INTEGER NOT NULL,
                    `unitCode` TEXT NOT NULL,
                    `officialTitle` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `lecturerName` TEXT NOT NULL,
                    `lecturerContact` TEXT NOT NULL,
                    `creditHours` REAL,
                    `learningOutcomes` TEXT NOT NULL,
                    `courseOutlineText` TEXT NOT NULL,
                    `syllabusSourceDocId` INTEGER,
                    `isOfficialVerified` INTEGER NOT NULL,
                    `legacyBookId` INTEGER,
                    `timetableSlot` TEXT NOT NULL,
                    `cat1DateEpochMs` INTEGER,
                    `cat2DateEpochMs` INTEGER,
                    `examDateEpochMs` INTEGER,
                    `progressPercent` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `syncStatus` TEXT NOT NULL,
                    `remoteId` TEXT,
                    FOREIGN KEY(`semesterId`) REFERENCES `academic_semesters`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`legacyBookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_academic_units_semesterId` ON `academic_units` (`semesterId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_academic_units_unitCode` ON `academic_units` (`unitCode`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_academic_units_legacyBookId` ON `academic_units` (`legacyBookId`)")

            // 5. unit_topics
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `unit_topics` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `unitId` INTEGER NOT NULL,
                    `parentTopicId` INTEGER,
                    `sequenceOrder` INTEGER NOT NULL,
                    `title` TEXT NOT NULL,
                    `officialOutlineNotes` TEXT NOT NULL,
                    `studentSummary` TEXT NOT NULL,
                    `masteryStatus` TEXT NOT NULL,
                    `isCompleted` INTEGER NOT NULL,
                    `estimatedStudyMinutes` INTEGER NOT NULL,
                    `sourceAuthority` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    FOREIGN KEY(`unitId`) REFERENCES `academic_units`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`parentTopicId`) REFERENCES `unit_topics`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_unit_topics_unitId` ON `unit_topics` (`unitId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_unit_topics_parentTopicId` ON `unit_topics` (`parentTopicId`)")

            // 6. study_documents
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `study_documents` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `unitId` INTEGER NOT NULL,
                    `topicId` INTEGER,
                    `title` TEXT NOT NULL,
                    `documentType` TEXT NOT NULL,
                    `sourceAuthority` TEXT NOT NULL,
                    `lecturerOrAuthor` TEXT NOT NULL,
                    `filePath` TEXT,
                    `mimeType` TEXT,
                    `fileSizeBytes` INTEGER NOT NULL,
                    `pageCount` INTEGER NOT NULL,
                    `extractedFullText` TEXT,
                    `ocrStatus` TEXT NOT NULL,
                    `isAvailableOffline` INTEGER NOT NULL,
                    `lastOpenedPage` INTEGER NOT NULL,
                    `legacyBookId` INTEGER,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `syncStatus` TEXT NOT NULL,
                    `remoteId` TEXT,
                    FOREIGN KEY(`unitId`) REFERENCES `academic_units`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`topicId`) REFERENCES `unit_topics`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                    FOREIGN KEY(`legacyBookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_documents_unitId` ON `study_documents` (`unitId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_documents_topicId` ON `study_documents` (`topicId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_documents_documentType` ON `study_documents` (`documentType`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_documents_legacyBookId` ON `study_documents` (`legacyBookId`)")

            // 7. document_pages
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `document_pages` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `documentId` INTEGER NOT NULL,
                    `pageNumber` INTEGER NOT NULL,
                    `title` TEXT,
                    `imagePath` TEXT,
                    `extractedText` TEXT,
                    `ocrConfidence` REAL,
                    `personalNotes` TEXT,
                    `studyStatus` TEXT NOT NULL,
                    `isBookmarked` INTEGER NOT NULL,
                    `legacyPageId` INTEGER,
                    `updatedAt` INTEGER NOT NULL,
                    FOREIGN KEY(`documentId`) REFERENCES `study_documents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`legacyPageId`) REFERENCES `pages`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_pages_documentId` ON `document_pages` (`documentId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_pages_legacyPageId` ON `document_pages` (`legacyPageId`)")

            // 8. study_sessions
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `study_sessions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `unitId` INTEGER,
                    `topicId` INTEGER,
                    `documentId` INTEGER,
                    `activityType` TEXT NOT NULL,
                    `startedAt` INTEGER NOT NULL,
                    `endedAt` INTEGER,
                    `durationSeconds` INTEGER NOT NULL,
                    `pagesCovered` INTEGER NOT NULL,
                    `notesRecorded` TEXT,
                    FOREIGN KEY(`unitId`) REFERENCES `academic_units`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                    FOREIGN KEY(`topicId`) REFERENCES `unit_topics`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                    FOREIGN KEY(`documentId`) REFERENCES `study_documents`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_unitId` ON `study_sessions` (`unitId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_topicId` ON `study_sessions` (`topicId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_documentId` ON `study_sessions` (`documentId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_sessions_startedAt` ON `study_sessions` (`startedAt`)")

            // 9. learning_progress
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `learning_progress` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `scopeKey` TEXT NOT NULL,
                    `unitId` INTEGER NOT NULL,
                    `topicId` INTEGER,
                    `completionPercent` INTEGER NOT NULL,
                    `masteryScorePercent` INTEGER NOT NULL,
                    `totalStudySeconds` INTEGER NOT NULL,
                    `assessmentsCompleted` INTEGER NOT NULL,
                    `averageAssessmentScore` REAL,
                    `lastStudiedAt` INTEGER,
                    `updatedAt` INTEGER NOT NULL,
                    FOREIGN KEY(`unitId`) REFERENCES `academic_units`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`topicId`) REFERENCES `unit_topics`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_learning_progress_scopeKey` ON `learning_progress` (`scopeKey`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_progress_unitId` ON `learning_progress` (`unitId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_progress_topicId` ON `learning_progress` (`topicId`)")

            // 10. assessments
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `assessments` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `unitId` INTEGER NOT NULL,
                    `topicId` INTEGER,
                    `title` TEXT NOT NULL,
                    `assessmentKind` TEXT NOT NULL,
                    `durationMinutes` INTEGER NOT NULL,
                    `totalMarks` INTEGER NOT NULL,
                    `sourceAuthority` TEXT NOT NULL,
                    `sourceDocumentIdsCsv` TEXT NOT NULL,
                    `scheduledDateEpochMs` INTEGER,
                    `createdAt` INTEGER NOT NULL,
                    FOREIGN KEY(`unitId`) REFERENCES `academic_units`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`topicId`) REFERENCES `unit_topics`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_assessments_unitId` ON `assessments` (`unitId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_assessments_topicId` ON `assessments` (`topicId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_assessments_assessmentKind` ON `assessments` (`assessmentKind`)")

            // 11. assessment_questions
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `assessment_questions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `assessmentId` INTEGER NOT NULL,
                    `sequenceOrder` INTEGER NOT NULL,
                    `questionType` TEXT NOT NULL,
                    `promptText` TEXT NOT NULL,
                    `optionsJson` TEXT,
                    `markingSchemeOrAnswer` TEXT NOT NULL,
                    `maxMarks` INTEGER NOT NULL,
                    `difficulty` TEXT NOT NULL,
                    `sourceDocumentId` INTEGER,
                    `sourcePageNumber` INTEGER,
                    `sourceQuote` TEXT,
                    FOREIGN KEY(`assessmentId`) REFERENCES `assessments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_assessment_questions_assessmentId` ON `assessment_questions` (`assessmentId`)")

            // 12. assessment_attempts
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `assessment_attempts` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `assessmentId` INTEGER NOT NULL,
                    `startedAt` INTEGER NOT NULL,
                    `completedAt` INTEGER,
                    `elapsedSeconds` INTEGER NOT NULL,
                    `answersJson` TEXT NOT NULL,
                    `awardedMarks` REAL,
                    `maxMarks` INTEGER NOT NULL,
                    `isProvisionalAiGrade` INTEGER NOT NULL,
                    `feedbackSummary` TEXT,
                    FOREIGN KEY(`assessmentId`) REFERENCES `assessments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_assessment_attempts_assessmentId` ON `assessment_attempts` (`assessmentId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_assessment_attempts_completedAt` ON `assessment_attempts` (`completedAt`)")

            // 13. revision_cards
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `revision_cards` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `unitId` INTEGER NOT NULL,
                    `topicId` INTEGER,
                    `frontPrompt` TEXT NOT NULL,
                    `backAnswer` TEXT NOT NULL,
                    `cardType` TEXT NOT NULL,
                    `sourceDocumentId` INTEGER,
                    `sourcePageNumber` INTEGER,
                    `sourceAuthority` TEXT NOT NULL,
                    `easeFactor` REAL NOT NULL,
                    `intervalDays` INTEGER NOT NULL,
                    `repetitions` INTEGER NOT NULL,
                    `mistakeCount` INTEGER NOT NULL,
                    `lastReviewedAt` INTEGER,
                    `nextReviewAt` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    FOREIGN KEY(`unitId`) REFERENCES `academic_units`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`topicId`) REFERENCES `unit_topics`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                    FOREIGN KEY(`sourceDocumentId`) REFERENCES `study_documents`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_revision_cards_unitId` ON `revision_cards` (`unitId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_revision_cards_topicId` ON `revision_cards` (`topicId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_revision_cards_sourceDocumentId` ON `revision_cards` (`sourceDocumentId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_revision_cards_nextReviewAt` ON `revision_cards` (`nextReviewAt`)")

            // 14. study_goals
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `study_goals` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `unitId` INTEGER,
                    `title` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `goalType` TEXT NOT NULL,
                    `targetMinutesPerDay` INTEGER,
                    `completedMinutesToday` INTEGER NOT NULL,
                    `dueAtEpochMs` INTEGER,
                    `isCompleted` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    FOREIGN KEY(`unitId`) REFERENCES `academic_units`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_goals_unitId` ON `study_goals` (`unitId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_goals_dueAtEpochMs` ON `study_goals` (`dueAtEpochMs`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_goals_goalType` ON `study_goals` (`goalType`)")
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `study_documents` ADD COLUMN `contentHash` TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE `study_documents` ADD COLUMN `importStatus` TEXT NOT NULL DEFAULT 'COMPLETED'")
            db.execSQL("ALTER TABLE `study_documents` ADD COLUMN `importError` TEXT DEFAULT NULL")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_documents_contentHash` ON `study_documents` (`contentHash`)")
        }
    }
}
