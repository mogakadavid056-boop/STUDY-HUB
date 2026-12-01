package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    // --- Books ---
    @Query("SELECT * FROM books ORDER BY dateCreated DESC")
    fun getAllBooks(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE id = :id")
    fun getBookById(id: Int): Flow<Book?>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getBookByIdSync(id: Int): Book?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: Book): Long

    @Update
    suspend fun updateBook(book: Book)

    @Delete
    suspend fun deleteBook(book: Book)

    // --- Pages ---
    @Query("SELECT * FROM pages WHERE bookId = :bookId ORDER BY pageNumber ASC")
    fun getPagesForBook(bookId: Int): Flow<List<Page>>

    @Query("SELECT * FROM pages WHERE bookId = :bookId ORDER BY pageNumber ASC")
    suspend fun getPagesForBookSync(bookId: Int): List<Page>

    @Query("SELECT * FROM pages WHERE id = :id")
    fun getPageById(id: Int): Flow<Page?>

    @Query("SELECT * FROM pages WHERE id = :id")
    suspend fun getPageByIdSync(id: Int): Page?

    @Query("SELECT * FROM pages WHERE bookId = :bookId AND pageNumber = :pageNumber LIMIT 1")
    suspend fun getPageByNumberSync(bookId: Int, pageNumber: Int): Page?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPage(page: Page): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPages(pages: List<Page>)

    @Update
    suspend fun updatePage(page: Page)

    @Delete
    suspend fun deletePage(page: Page)

    @Query("SELECT * FROM pages WHERE bookId = :bookId AND isBookmarked = 1")
    fun getBookmarkedPages(bookId: Int): Flow<List<Page>>

    @Query("SELECT * FROM pages WHERE isBookmarked = 1")
    fun getAllBookmarkedPages(): Flow<List<Page>>

    // --- Chapters ---
    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY startPageNumber ASC")
    fun getChaptersForBook(bookId: Int): Flow<List<Chapter>>

    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY startPageNumber ASC")
    suspend fun getChaptersForBookSync(bookId: Int): List<Chapter>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapter(chapter: Chapter): Long

    @Query("DELETE FROM chapters WHERE id = :id")
    suspend fun deleteChapter(id: Int)

    // --- Questions ---
    @Query("SELECT * FROM saved_questions WHERE bookId = :bookId")
    fun getQuestionsForBook(bookId: Int): Flow<List<SavedQuestion>>

    @Query("SELECT * FROM saved_questions WHERE bookId = :bookId")
    suspend fun getQuestionsForBookSync(bookId: Int): List<SavedQuestion>

    @Query("SELECT * FROM saved_questions WHERE pageId = :pageId")
    fun getQuestionsForPage(pageId: Int): Flow<List<SavedQuestion>>

    @Query("SELECT * FROM saved_questions WHERE pageId = :pageId")
    suspend fun getQuestionsForPageSync(pageId: Int): List<SavedQuestion>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestion(question: SavedQuestion): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestions(questions: List<SavedQuestion>)

    @Update
    suspend fun updateQuestion(question: SavedQuestion)

    @Query("DELETE FROM saved_questions WHERE bookId = :bookId")
    suspend fun clearQuestionsForBook(bookId: Int)

    // --- Search ---
    @Query("""
        SELECT * FROM pages 
        WHERE title LIKE '%' || :query || '%' 
        OR ocrText LIKE '%' || :query || '%' 
        OR personalNotes LIKE '%' || :query || '%'
    """)
    fun searchPages(query: String): Flow<List<Page>>

    @Query("""
        SELECT * FROM books 
        WHERE title LIKE '%' || :query || '%' 
        OR description LIKE '%' || :query || '%' 
        OR course LIKE '%' || :query || '%' 
        OR subject LIKE '%' || :query || '%'
    """)
    fun searchBooks(query: String): Flow<List<Book>>
}
