package com.example.data.academic

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "study_sessions",
    foreignKeys = [
        ForeignKey(
            entity = AcademicUnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = UnitTopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = StudyDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["unitId"]),
        Index(value = ["topicId"]),
        Index(value = ["documentId"]),
        Index(value = ["startedAt"])
    ]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long? = null,
    val topicId: Long? = null,
    val documentId: Long? = null,
    val activityType: String, // READING, REVISION, AI_TUTOR, PRACTICE_CAT, PRACTICAL, AUDIO_VIDEO
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
    val durationSeconds: Long = 0,
    val pagesCovered: Int = 0,
    val notesRecorded: String? = null
)

@Entity(
    tableName = "learning_progress",
    foreignKeys = [
        ForeignKey(
            entity = AcademicUnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UnitTopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["scopeKey"], unique = true),
        Index(value = ["unitId"]),
        Index(value = ["topicId"])
    ]
)
data class LearningProgressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scopeKey: String, // e.g. "UNIT:1" or "TOPIC:12"
    val unitId: Long,
    val topicId: Long? = null,
    val completionPercent: Int = 0,
    val masteryScorePercent: Int = 0,
    val totalStudySeconds: Long = 0,
    val assessmentsCompleted: Int = 0,
    val averageAssessmentScore: Float? = null,
    val lastStudiedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "assessments",
    foreignKeys = [
        ForeignKey(
            entity = AcademicUnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UnitTopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["unitId"]),
        Index(value = ["topicId"]),
        Index(value = ["assessmentKind"])
    ]
)
data class AssessmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val topicId: Long? = null,
    val title: String,
    val assessmentKind: String, // TOPIC_QUIZ, CAT_SIMULATION, MOCK_EXAM, PRACTICAL_EXERCISE, PAST_PAPER_DRILL
    val durationMinutes: Int = 30,
    val totalMarks: Int = 30,
    val sourceAuthority: String = "AI_GENERATED_FROM_LECTURER_NOTES",
    val sourceDocumentIdsCsv: String = "",
    val scheduledDateEpochMs: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "assessment_questions",
    foreignKeys = [
        ForeignKey(
            entity = AssessmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["assessmentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["assessmentId"])]
)
data class AssessmentQuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assessmentId: Long,
    val sequenceOrder: Int = 1,
    val questionType: String, // MCQ, TRUE_FALSE, SHORT_ANSWER, STRUCTURED, ESSAY, PRACTICAL
    val promptText: String,
    val optionsJson: String? = null,
    val markingSchemeOrAnswer: String = "",
    val maxMarks: Int = 1,
    val difficulty: String = "Medium",
    val sourceDocumentId: Long? = null,
    val sourcePageNumber: Int? = null,
    val sourceQuote: String? = null
)

@Entity(
    tableName = "assessment_attempts",
    foreignKeys = [
        ForeignKey(
            entity = AssessmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["assessmentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["assessmentId"]),
        Index(value = ["completedAt"])
    ]
)
data class AssessmentAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assessmentId: Long,
    val startedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val elapsedSeconds: Long = 0,
    val answersJson: String = "{}",
    val awardedMarks: Float? = null,
    val maxMarks: Int = 0,
    val isProvisionalAiGrade: Boolean = false,
    val feedbackSummary: String? = null
)

@Entity(
    tableName = "revision_cards",
    foreignKeys = [
        ForeignKey(
            entity = AcademicUnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UnitTopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = StudyDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceDocumentId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["unitId"]),
        Index(value = ["topicId"]),
        Index(value = ["sourceDocumentId"]),
        Index(value = ["nextReviewAt"])
    ]
)
data class RevisionCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val topicId: Long? = null,
    val frontPrompt: String,
    val backAnswer: String,
    val cardType: String = "FLASHCARD", // FLASHCARD, ACTIVE_RECALL, MISTAKE_NOTE, DIAGRAM_RECALL, FIELDWORK_TERM
    val sourceDocumentId: Long? = null,
    val sourcePageNumber: Int? = null,
    val sourceAuthority: String = "LECTURER_OFFICIAL",
    val easeFactor: Float = 2.5f,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val mistakeCount: Int = 0,
    val lastReviewedAt: Long? = null,
    val nextReviewAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_goals",
    foreignKeys = [
        ForeignKey(
            entity = AcademicUnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["unitId"]),
        Index(value = ["dueAtEpochMs"]),
        Index(value = ["goalType"])
    ]
)
data class StudyGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long? = null,
    val title: String,
    val description: String = "",
    val goalType: String, // DAILY_TARGET, WEEKLY_TARGET, CAT_DEADLINE, EXAM_DEADLINE, ASSIGNMENT_DEADLINE, TIMETABLE_BLOCK
    val targetMinutesPerDay: Int? = null,
    val completedMinutesToday: Int = 0,
    val dueAtEpochMs: Long? = null,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
