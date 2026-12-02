package com.example.data.academic

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.Book
import com.example.data.Page

@Entity(
    tableName = "academic_programmes",
    indices = [Index(value = ["code"])]
)
data class AcademicProgrammeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val name: String,
    val shortName: String,
    val institution: String,
    val facultyOrSchool: String = "",
    val totalYears: Int = 4,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "LOCAL",
    val remoteId: String? = null
)

@Entity(
    tableName = "academic_years",
    foreignKeys = [
        ForeignKey(
            entity = AcademicProgrammeEntity::class,
            parentColumns = ["id"],
            childColumns = ["programmeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["programmeId"]),
        Index(value = ["programmeId", "yearNumber"], unique = true)
    ]
)
data class AcademicYearEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programmeId: Long,
    val yearNumber: Int,
    val label: String,
    val academicCalendarYear: String = "",
    val isCurrent: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "academic_semesters",
    foreignKeys = [
        ForeignKey(
            entity = AcademicYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["academicYearId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["academicYearId"]),
        Index(value = ["academicYearId", "semesterNumber"], unique = true)
    ]
)
data class SemesterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val academicYearId: Long,
    val semesterNumber: Int,
    val name: String,
    val startDateEpochMs: Long? = null,
    val endDateEpochMs: Long? = null,
    val isCurrent: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "academic_units",
    foreignKeys = [
        ForeignKey(
            entity = SemesterEntity::class,
            parentColumns = ["id"],
            childColumns = ["semesterId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Book::class,
            parentColumns = ["id"],
            childColumns = ["legacyBookId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["semesterId"]),
        Index(value = ["unitCode"]),
        Index(value = ["legacyBookId"])
    ]
)
data class AcademicUnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long,
    val unitCode: String,
    val officialTitle: String,
    val description: String = "",
    val lecturerName: String = "",
    val lecturerContact: String = "",
    val creditHours: Double? = null,
    val learningOutcomes: String = "",
    val courseOutlineText: String = "",
    val syllabusSourceDocId: Long? = null,
    val isOfficialVerified: Boolean = false,
    val legacyBookId: Int? = null,
    val timetableSlot: String = "",
    val cat1DateEpochMs: Long? = null,
    val cat2DateEpochMs: Long? = null,
    val examDateEpochMs: Long? = null,
    val progressPercent: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "LOCAL",
    val remoteId: String? = null
)

@Entity(
    tableName = "unit_topics",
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
            childColumns = ["parentTopicId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["unitId"]),
        Index(value = ["parentTopicId"])
    ]
)
data class UnitTopicEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val parentTopicId: Long? = null, // null = Topic, non-null = Subtopic
    val sequenceOrder: Int = 1,
    val title: String,
    val officialOutlineNotes: String = "",
    val studentSummary: String = "",
    val masteryStatus: String = "NOT_STARTED", // NOT_STARTED, LEARNING, NEEDS_HELP, MASTERED
    val isCompleted: Boolean = false,
    val estimatedStudyMinutes: Int = 0,
    val sourceAuthority: String = "LECTURER_OFFICIAL",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_documents",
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
            entity = Book::class,
            parentColumns = ["id"],
            childColumns = ["legacyBookId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["unitId"]),
        Index(value = ["topicId"]),
        Index(value = ["documentType"]),
        Index(value = ["legacyBookId"]),
        Index(value = ["contentHash"])
    ]
)
data class StudyDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val topicId: Long? = null,
    val title: String,
    val documentType: String, // COURSE_OUTLINE, LECTURE_NOTES, LECTURE_SLIDES, SCANNED_PAGE_SET, PAST_PAPER, ASSIGNMENT, PRACTICAL_GUIDE, PERSONAL_NOTE, EXTERNAL_TEXT
    val sourceAuthority: String = "LECTURER_OFFICIAL",
    val lecturerOrAuthor: String = "",
    val filePath: String? = null,
    val mimeType: String? = null,
    val fileSizeBytes: Long = 0,
    val pageCount: Int = 0,
    val extractedFullText: String? = null,
    val ocrStatus: String = "NONE", // NONE, PENDING, COMPLETED, FAILED
    val isAvailableOffline: Boolean = true,
    val lastOpenedPage: Int = 1,
    val legacyBookId: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "LOCAL",
    val remoteId: String? = null,
    val contentHash: String? = null,
    val importStatus: String = "COMPLETED", // PENDING, PROCESSING, COMPLETED, FAILED
    val importError: String? = null
)

@Entity(
    tableName = "document_pages",
    foreignKeys = [
        ForeignKey(
            entity = StudyDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Page::class,
            parentColumns = ["id"],
            childColumns = ["legacyPageId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["documentId"]),
        Index(value = ["legacyPageId"])
    ]
)
data class DocumentPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val pageNumber: Int,
    val title: String? = null,
    val imagePath: String? = null,
    val extractedText: String? = null,
    val ocrConfidence: Float? = null,
    val personalNotes: String? = null,
    val studyStatus: String = "LEARNING", // LEARNING, NEEDS_HELP, UNDERSTAND
    val isBookmarked: Boolean = false,
    val legacyPageId: Int? = null,
    val updatedAt: Long = System.currentTimeMillis()
)
