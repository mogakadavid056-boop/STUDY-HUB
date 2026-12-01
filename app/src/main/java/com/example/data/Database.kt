package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.academic.AcademicHierarchyDao
import com.example.data.academic.AcademicLearningDao
import com.example.data.academic.AcademicProgrammeEntity
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.AcademicYearEntity
import com.example.data.academic.AssessmentAttemptEntity
import com.example.data.academic.AssessmentEntity
import com.example.data.academic.AssessmentQuestionEntity
import com.example.data.academic.DocumentPageEntity
import com.example.data.academic.LearningProgressEntity
import com.example.data.academic.RevisionCardEntity
import com.example.data.academic.SemesterEntity
import com.example.data.academic.StudyDatabaseMigrations
import com.example.data.academic.StudyDocumentEntity
import com.example.data.academic.StudyGoalEntity
import com.example.data.academic.StudySessionEntity
import com.example.data.academic.UnitTopicEntity

@Database(
    entities = [
        // Legacy entities preserved intact for backward compatibility
        Book::class,
        Page::class,
        Chapter::class,
        SavedQuestion::class,
        // Degree-wide academic hierarchy and learning entities
        AcademicProgrammeEntity::class,
        AcademicYearEntity::class,
        SemesterEntity::class,
        AcademicUnitEntity::class,
        UnitTopicEntity::class,
        StudyDocumentEntity::class,
        DocumentPageEntity::class,
        StudySessionEntity::class,
        LearningProgressEntity::class,
        AssessmentEntity::class,
        AssessmentQuestionEntity::class,
        AssessmentAttemptEntity::class,
        RevisionCardEntity::class,
        StudyGoalEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class StudyDatabase : RoomDatabase() {
    abstract fun studyDao(): StudyDao
    abstract fun academicHierarchyDao(): AcademicHierarchyDao
    abstract fun academicLearningDao(): AcademicLearningDao

    companion object {
        @Volatile
        private var INSTANCE: StudyDatabase? = null

        fun getDatabase(context: Context): StudyDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    StudyDatabase::class.java,
                    "study_hub_database"
                )
                    .addMigrations(StudyDatabaseMigrations.MIGRATION_1_2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
