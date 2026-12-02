package com.example.data.academic

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AcademicHierarchyDao {

    // --- Programmes ---
    @Query("SELECT * FROM academic_programmes ORDER BY isActive DESC, id ASC")
    fun getAllProgrammes(): Flow<List<AcademicProgrammeEntity>>

    @Query("SELECT * FROM academic_programmes WHERE isActive = 1 LIMIT 1")
    fun getActiveProgramme(): Flow<AcademicProgrammeEntity?>

    @Query("SELECT * FROM academic_programmes WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveProgrammeSync(): AcademicProgrammeEntity?

    @Query("SELECT COUNT(*) FROM academic_programmes")
    suspend fun countProgrammesSync(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgramme(programme: AcademicProgrammeEntity): Long

    @Update
    suspend fun updateProgramme(programme: AcademicProgrammeEntity)

    // --- Academic Years ---
    @Query("SELECT * FROM academic_years WHERE programmeId = :programmeId ORDER BY yearNumber ASC")
    fun getYearsForProgramme(programmeId: Long): Flow<List<AcademicYearEntity>>

    @Query("SELECT * FROM academic_years WHERE programmeId = :programmeId ORDER BY yearNumber ASC")
    suspend fun getYearsForProgrammeSync(programmeId: Long): List<AcademicYearEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertYear(year: AcademicYearEntity): Long

    @Update
    suspend fun updateYear(year: AcademicYearEntity)

    @Query("UPDATE academic_years SET isCurrent = (yearNumber = :yearNumber) WHERE programmeId = :programmeId")
    suspend fun markCurrentYear(programmeId: Long, yearNumber: Int)

    // --- Semesters ---
    @Query("SELECT * FROM academic_semesters WHERE academicYearId = :yearId ORDER BY semesterNumber ASC")
    fun getSemestersForYear(yearId: Long): Flow<List<SemesterEntity>>

    @Query("SELECT * FROM academic_semesters WHERE academicYearId = :yearId ORDER BY semesterNumber ASC")
    suspend fun getSemestersForYearSync(yearId: Long): List<SemesterEntity>

    @Query("SELECT * FROM academic_semesters WHERE isCurrent = 1 LIMIT 1")
    fun getCurrentSemester(): Flow<SemesterEntity?>

    @Query("SELECT * FROM academic_semesters WHERE isCurrent = 1 LIMIT 1")
    suspend fun getCurrentSemesterSync(): SemesterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSemester(semester: SemesterEntity): Long

    @Update
    suspend fun updateSemester(semester: SemesterEntity)

    @Query("UPDATE academic_semesters SET isCurrent = (id = :semesterId)")
    suspend fun markCurrentSemesterById(semesterId: Long)

    // --- Academic Units ---
    @Query("SELECT * FROM academic_units WHERE semesterId = :semesterId ORDER BY unitCode ASC, officialTitle ASC")
    fun getUnitsForSemester(semesterId: Long): Flow<List<AcademicUnitEntity>>

    @Query("SELECT * FROM academic_units ORDER BY unitCode ASC, officialTitle ASC")
    fun getAllUnits(): Flow<List<AcademicUnitEntity>>

    @Query("SELECT * FROM academic_units WHERE id = :unitId")
    fun getUnitById(unitId: Long): Flow<AcademicUnitEntity?>

    @Query("SELECT * FROM academic_units WHERE id = :unitId")
    suspend fun getUnitByIdSync(unitId: Long): AcademicUnitEntity?

    @Query("SELECT * FROM academic_units WHERE legacyBookId = :bookId LIMIT 1")
    suspend fun getUnitByLegacyBookIdSync(bookId: Int): AcademicUnitEntity?

    @Query("SELECT COUNT(*) FROM academic_units")
    suspend fun countUnitsSync(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnit(unit: AcademicUnitEntity): Long

    @Update
    suspend fun updateUnit(unit: AcademicUnitEntity)

    @Delete
    suspend fun deleteUnit(unit: AcademicUnitEntity)

    // --- Topics & Subtopics ---
    @Query("SELECT * FROM unit_topics WHERE unitId = :unitId AND parentTopicId IS NULL ORDER BY sequenceOrder ASC, id ASC")
    fun getTopLevelTopicsForUnit(unitId: Long): Flow<List<UnitTopicEntity>>

    @Query("SELECT * FROM unit_topics ORDER BY unitId ASC, sequenceOrder ASC, id ASC")
    fun getAllTopics(): Flow<List<UnitTopicEntity>>

    @Query("SELECT * FROM unit_topics WHERE unitId = :unitId ORDER BY sequenceOrder ASC, id ASC")
    fun getAllTopicsForUnit(unitId: Long): Flow<List<UnitTopicEntity>>

    @Query("SELECT * FROM unit_topics WHERE parentTopicId = :parentTopicId ORDER BY sequenceOrder ASC, id ASC")
    fun getSubtopicsForTopic(parentTopicId: Long): Flow<List<UnitTopicEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopic(topic: UnitTopicEntity): Long

    @Update
    suspend fun updateTopic(topic: UnitTopicEntity)

    @Delete
    suspend fun deleteTopic(topic: UnitTopicEntity)

    // --- Study Documents ---
    @Query("SELECT * FROM study_documents WHERE unitId = :unitId ORDER BY updatedAt DESC, id DESC")
    fun getDocumentsForUnit(unitId: Long): Flow<List<StudyDocumentEntity>>

    @Query("SELECT * FROM study_documents ORDER BY updatedAt DESC, id DESC")
    fun getAllDocuments(): Flow<List<StudyDocumentEntity>>

    @Query("SELECT * FROM study_documents WHERE id = :documentId")
    fun getDocumentById(documentId: Long): Flow<StudyDocumentEntity?>

    @Query("SELECT * FROM study_documents WHERE id = :documentId")
    suspend fun getDocumentByIdSync(documentId: Long): StudyDocumentEntity?

    @Query("SELECT * FROM study_documents WHERE legacyBookId = :bookId LIMIT 1")
    suspend fun getDocumentByLegacyBookIdSync(bookId: Int): StudyDocumentEntity?

    @Query("SELECT * FROM study_documents WHERE unitId = :unitId AND contentHash = :hash LIMIT 1")
    suspend fun findDocumentByHashSync(unitId: Long, hash: String): StudyDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: StudyDocumentEntity): Long

    @Update
    suspend fun updateDocument(document: StudyDocumentEntity)

    @Delete
    suspend fun deleteDocument(document: StudyDocumentEntity)

    @Query("""
        SELECT * FROM study_documents
        WHERE title LIKE '%' || :query || '%'
           OR extractedFullText LIKE '%' || :query || '%'
           OR lecturerOrAuthor LIKE '%' || :query || '%'
        ORDER BY updatedAt DESC
    """)
    fun searchDocuments(query: String): Flow<List<StudyDocumentEntity>>

    @Query("SELECT * FROM unit_topics WHERE unitId = :unitId ORDER BY sequenceOrder ASC, id ASC")
    suspend fun getAllTopicsForUnitSync(unitId: Long): List<UnitTopicEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopics(topics: List<UnitTopicEntity>)

    // --- Document Pages ---
    @Query("SELECT * FROM document_pages WHERE documentId = :documentId ORDER BY pageNumber ASC")
    fun getPagesForDocument(documentId: Long): Flow<List<DocumentPageEntity>>

    @Query("SELECT * FROM document_pages WHERE documentId = :documentId ORDER BY pageNumber ASC")
    suspend fun getPagesForDocumentSync(documentId: Long): List<DocumentPageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocumentPage(page: DocumentPageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocumentPages(pages: List<DocumentPageEntity>)

    @Update
    suspend fun updateDocumentPage(page: DocumentPageEntity)

    @Delete
    suspend fun deleteDocumentPage(page: DocumentPageEntity)
}
