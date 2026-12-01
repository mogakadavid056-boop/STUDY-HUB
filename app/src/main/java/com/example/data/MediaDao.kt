package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {

    // --- Media Resources ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResource(resource: MediaResource): Long

    @Update
    suspend fun updateResource(resource: MediaResource)

    @Delete
    suspend fun deleteResource(resource: MediaResource)

    @Query("SELECT * FROM media_resources WHERE bookId = :bookId ORDER BY sortOrder ASC, id ASC")
    fun getResourcesForBook(bookId: Int): Flow<List<MediaResource>>

    @Query("SELECT * FROM media_resources WHERE bookId = :bookId ORDER BY sortOrder ASC, id ASC")
    suspend fun getResourcesForBookSync(bookId: Int): List<MediaResource>

    @Query("SELECT * FROM media_resources WHERE id = :id")
    suspend fun getResourceById(id: Int): MediaResource?

    @Query("SELECT * FROM media_resources WHERE unitId = :unitId ORDER BY sortOrder ASC, id ASC")
    fun getResourcesForUnit(unitId: Long): Flow<List<MediaResource>>

    @Query("SELECT * FROM media_resources")
    fun getAllResources(): Flow<List<MediaResource>>

    // --- Media Progress ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgress(progress: MediaProgress): Long

    @Query("SELECT * FROM media_progress WHERE resourceId = :resourceId")
    suspend fun getProgressForResource(resourceId: Int): MediaProgress?

    @Query("SELECT * FROM media_progress WHERE resourceId = :resourceId")
    fun getProgressForResourceFlow(resourceId: Int): Flow<MediaProgress?>

    @Query("SELECT * FROM media_progress")
    fun getAllProgress(): Flow<List<MediaProgress>>

    // Search everything across Title/Description/Type
    @Query("SELECT * FROM media_resources WHERE title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%'")
    fun searchMediaResources(query: String): Flow<List<MediaResource>>
}
