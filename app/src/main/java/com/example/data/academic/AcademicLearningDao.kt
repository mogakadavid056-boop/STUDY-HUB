package com.example.data.academic

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AcademicLearningDao {

    // --- Study Sessions ---
    @Query("SELECT * FROM study_sessions ORDER BY startedAt DESC")
    fun getAllStudySessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE unitId = :unitId ORDER BY startedAt DESC")
    fun getSessionsForUnit(unitId: Long): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE startedAt >= :sinceEpochMs ORDER BY startedAt DESC")
    fun getSessionsSince(sinceEpochMs: Long): Flow<List<StudySessionEntity>>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE startedAt >= :sinceEpochMs")
    fun getTotalStudySecondsSince(sinceEpochMs: Long): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudySession(session: StudySessionEntity): Long

    @Update
    suspend fun updateStudySession(session: StudySessionEntity)

    // --- Learning Progress ---
    @Query("SELECT * FROM learning_progress WHERE scopeKey = :scopeKey LIMIT 1")
    suspend fun getProgressByScopeSync(scopeKey: String): LearningProgressEntity?

    @Query("SELECT * FROM learning_progress WHERE unitId = :unitId")
    fun getProgressForUnit(unitId: Long): Flow<List<LearningProgressEntity>>

    @Query("SELECT * FROM learning_progress WHERE topicId IS NULL")
    fun getAllUnitLevelProgress(): Flow<List<LearningProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: LearningProgressEntity): Long

    // --- Assessments ---
    @Query("SELECT * FROM assessments WHERE unitId = :unitId ORDER BY createdAt DESC")
    fun getAssessmentsForUnit(unitId: Long): Flow<List<AssessmentEntity>>

    @Query("SELECT * FROM assessments ORDER BY createdAt DESC")
    fun getAllAssessments(): Flow<List<AssessmentEntity>>

    @Query("SELECT COUNT(*) FROM assessments")
    suspend fun countAssessmentsSync(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssessment(assessment: AssessmentEntity): Long

    @Delete
    suspend fun deleteAssessment(assessment: AssessmentEntity)

    // --- Assessment Questions ---
    @Query("SELECT * FROM assessment_questions WHERE assessmentId = :assessmentId ORDER BY sequenceOrder ASC, id ASC")
    fun getQuestionsForAssessment(assessmentId: Long): Flow<List<AssessmentQuestionEntity>>

    @Query("SELECT * FROM assessment_questions WHERE assessmentId = :assessmentId ORDER BY sequenceOrder ASC, id ASC")
    suspend fun getQuestionsForAssessmentSync(assessmentId: Long): List<AssessmentQuestionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssessmentQuestions(questions: List<AssessmentQuestionEntity>)

    // --- Assessment Attempts ---
    @Query("SELECT * FROM assessment_attempts WHERE assessmentId = :assessmentId ORDER BY startedAt DESC")
    fun getAttemptsForAssessment(assessmentId: Long): Flow<List<AssessmentAttemptEntity>>

    @Query("SELECT * FROM assessment_attempts ORDER BY startedAt DESC")
    fun getAllAttempts(): Flow<List<AssessmentAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: AssessmentAttemptEntity): Long

    @Update
    suspend fun updateAttempt(attempt: AssessmentAttemptEntity)

    // --- Revision Cards ---
    @Query("SELECT * FROM revision_cards ORDER BY nextReviewAt ASC")
    fun getAllRevisionCards(): Flow<List<RevisionCardEntity>>

    @Query("SELECT * FROM revision_cards WHERE unitId = :unitId ORDER BY nextReviewAt ASC")
    fun getRevisionCardsForUnit(unitId: Long): Flow<List<RevisionCardEntity>>

    @Query("SELECT * FROM revision_cards WHERE nextReviewAt <= :nowEpochMs ORDER BY nextReviewAt ASC")
    fun getDueRevisionCards(nowEpochMs: Long): Flow<List<RevisionCardEntity>>

    @Query("SELECT * FROM revision_cards WHERE mistakeCount > 0 ORDER BY mistakeCount DESC, nextReviewAt ASC")
    fun getMistakeRevisionCards(): Flow<List<RevisionCardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevisionCard(card: RevisionCardEntity): Long

    @Update
    suspend fun updateRevisionCard(card: RevisionCardEntity)

    @Delete
    suspend fun deleteRevisionCard(card: RevisionCardEntity)

    // --- Study Goals & Deadlines ---
    @Query("SELECT * FROM study_goals ORDER BY isCompleted ASC, COALESCE(dueAtEpochMs, 9223372036854775807) ASC, id DESC")
    fun getAllStudyGoals(): Flow<List<StudyGoalEntity>>

    @Query("SELECT * FROM study_goals WHERE unitId = :unitId ORDER BY isCompleted ASC, COALESCE(dueAtEpochMs, 9223372036854775807) ASC")
    fun getGoalsForUnit(unitId: Long): Flow<List<StudyGoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyGoal(goal: StudyGoalEntity): Long

    @Update
    suspend fun updateStudyGoal(goal: StudyGoalEntity)

    @Delete
    suspend fun deleteStudyGoal(goal: StudyGoalEntity)
}
