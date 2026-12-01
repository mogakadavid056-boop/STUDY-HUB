package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "media_resources",
    indices = [Index(value = ["unitId"])]
)
data class MediaResource(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String,
    val bookId: Int, // Associates media resource to a specific Topic/Book
    val type: String, // "Notes", "Audio", "Video", "YouTube", "PDF", "Document", "Image", "External"
    val fileUrl: String? = null, // Local stored file path
    val externalUrl: String? = null, // External resource link
    val youtubeVideoId: String? = null, // Extracted YouTube video ID
    val durationSeconds: Int = 0,
    val pageCount: Int = 0,
    val fileSize: Long = 0,
    val mimeType: String? = null,
    val sortOrder: Int = 0,
    val dateCreated: Long = System.currentTimeMillis(),
    val unitId: Long? = null,
    val topicId: Long? = null
)

@Entity(
    tableName = "media_progress",
    indices = [Index(value = ["resourceId"], unique = true)]
)
data class MediaProgress(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val resourceId: Int,
    val progressPercentage: Int = 0, // 0 to 100
    val lastPositionSeconds: Int = 0, // playback position in seconds
    val lastPage: Int = 1, // reading position in pages
    val isCompleted: Boolean = false,
    val lastAccessedAt: Long = System.currentTimeMillis()
)
