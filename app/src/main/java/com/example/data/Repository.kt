package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class StudyRepository(
    private val studyDao: StudyDao,
    private val mediaDao: MediaDao
) {

    // --- Study Books / Topics ---
    val allBooks: Flow<List<Book>> = studyDao.getAllBooks()
    val allBookmarkedPages: Flow<List<Page>> = studyDao.getAllBookmarkedPages()

    fun getBookById(id: Int): Flow<Book?> = studyDao.getBookById(id)
    suspend fun getBookByIdSync(id: Int): Book? = studyDao.getBookByIdSync(id)
    
    suspend fun insertBook(book: Book): Long = studyDao.insertBook(book)
    suspend fun updateBook(book: Book) = studyDao.updateBook(book)
    suspend fun deleteBook(book: Book) = studyDao.deleteBook(book)

    // --- Study Pages ---
    fun getPagesForBook(bookId: Int): Flow<List<Page>> = studyDao.getPagesForBook(bookId)
    suspend fun getPagesForBookSync(bookId: Int): List<Page> = studyDao.getPagesForBookSync(bookId)
    
    fun getPageById(id: Int): Flow<Page?> = studyDao.getPageById(id)
    suspend fun getPageByIdSync(id: Int): Page? = studyDao.getPageByIdSync(id)

    suspend fun insertPage(page: Page): Long = studyDao.insertPage(page)
    suspend fun insertPages(pages: List<Page>) = studyDao.insertPages(pages)
    suspend fun updatePage(page: Page) = studyDao.updatePage(page)
    suspend fun deletePage(page: Page) {
        try {
            val file = File(page.imageUri)
            if (file.exists()) {
                file.delete()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        studyDao.deletePage(page)
        renumberPages(page.bookId)
    }

    fun getBookmarkedPages(bookId: Int): Flow<List<Page>> = studyDao.getBookmarkedPages(bookId)

    // --- Chapter Markers ---
    fun getChaptersForBook(bookId: Int): Flow<List<Chapter>> = studyDao.getChaptersForBook(bookId)
    suspend fun getChaptersForBookSync(bookId: Int): List<Chapter> = studyDao.getChaptersForBookSync(bookId)
    suspend fun insertChapter(chapter: Chapter): Long = studyDao.insertChapter(chapter)
    suspend fun deleteChapter(id: Int) = studyDao.deleteChapter(id)

    // --- Saved Quizzes ---
    fun getQuestionsForBook(bookId: Int): Flow<List<SavedQuestion>> = studyDao.getQuestionsForBook(bookId)
    suspend fun getQuestionsForBookSync(bookId: Int): List<SavedQuestion> = studyDao.getQuestionsForBookSync(bookId)
    fun getQuestionsForPage(pageId: Int): Flow<List<SavedQuestion>> = studyDao.getQuestionsForPage(pageId)
    suspend fun getQuestionsForPageSync(pageId: Int): List<SavedQuestion> = studyDao.getQuestionsForPageSync(pageId)
    suspend fun insertQuestion(question: SavedQuestion): Long = studyDao.insertQuestion(question)
    suspend fun insertQuestions(questions: List<SavedQuestion>) = studyDao.insertQuestions(questions)
    suspend fun updateQuestion(question: SavedQuestion) = studyDao.updateQuestion(question)
    suspend fun clearQuestionsForBook(bookId: Int) = studyDao.clearQuestionsForBook(bookId)

    fun searchPages(query: String): Flow<List<Page>> = studyDao.searchPages(query)
    fun searchBooks(query: String): Flow<List<Book>> = studyDao.searchBooks(query)

    // --- Business Logic for Page Ordering & Renumbering ---
    suspend fun renumberPages(bookId: Int) {
        val pages = studyDao.getPagesForBookSync(bookId)
        val updatedPages = pages.mapIndexed { index, page ->
            page.copy(pageNumber = index + 1)
        }
        studyDao.insertPages(updatedPages)
        updateBookProgress(bookId)
    }

    suspend fun reorderPages(bookId: Int, pageIdsOrdered: List<Int>) {
        val pages = studyDao.getPagesForBookSync(bookId)
        val pagesMap = pages.associateBy { it.id }
        val updatedPages = mutableListOf<Page>()
        
        pageIdsOrdered.forEachIndexed { index, pageId ->
            val page = pagesMap[pageId]
            if (page != null) {
                updatedPages.add(page.copy(pageNumber = index + 1))
            }
        }
        
        val remainingIds = pagesMap.keys - pageIdsOrdered.toSet()
        var nextNumber = updatedPages.size + 1
        remainingIds.forEach { pageId ->
            val page = pagesMap[pageId]
            if (page != null) {
                updatedPages.add(page.copy(pageNumber = nextNumber++))
            }
        }

        studyDao.insertPages(updatedPages)
        updateBookProgress(bookId)
    }

    suspend fun movePage(pageId: Int, direction: Int) {
        val targetPage = studyDao.getPageByIdSync(pageId) ?: return
        val bookId = targetPage.bookId
        val pages = studyDao.getPagesForBookSync(bookId)
        val currentIndex = pages.indexOfFirst { it.id == pageId }
        if (currentIndex == -1) return
        
        val targetIndex = currentIndex + direction
        if (targetIndex < 0 || targetIndex >= pages.size) return
        
        val mutablePages = pages.toMutableList()
        val temp = mutablePages[currentIndex]
        mutablePages[currentIndex] = mutablePages[targetIndex]
        mutablePages[targetIndex] = temp
        
        val updatedPages = mutablePages.mapIndexed { index, p ->
            p.copy(pageNumber = index + 1)
        }
        studyDao.insertPages(updatedPages)
    }

    suspend fun updateBookProgress(bookId: Int) {
        val book = studyDao.getBookByIdSync(bookId) ?: return
        val pages = studyDao.getPagesForBookSync(bookId)
        if (pages.isEmpty()) {
            studyDao.updateBook(book.copy(completionProgress = 0))
            return
        }
        val progress = ((book.lastReadPageNumber.toFloat() / pages.size.toFloat()) * 100).toInt().coerceIn(0, 100)
        studyDao.updateBook(book.copy(completionProgress = progress))
    }

    suspend fun setPageLabel(pageId: Int, label: String) {
        val page = studyDao.getPageByIdSync(pageId) ?: return
        studyDao.updatePage(page.copy(title = label.ifBlank { null }))
    }

    suspend fun setPageNotes(pageId: Int, notes: String) {
        val page = studyDao.getPageByIdSync(pageId) ?: return
        studyDao.updatePage(page.copy(personalNotes = notes.ifBlank { null }))
    }

    // --- Media Resources Operations ---
    fun getResourcesForBook(bookId: Int): Flow<List<MediaResource>> = mediaDao.getResourcesForBook(bookId)
    suspend fun getResourcesForBookSync(bookId: Int): List<MediaResource> = mediaDao.getResourcesForBookSync(bookId)
    suspend fun getResourceById(id: Int): MediaResource? = mediaDao.getResourceById(id)
    fun getAllResources(): Flow<List<MediaResource>> = mediaDao.getAllResources()
    suspend fun insertResource(resource: MediaResource): Long = mediaDao.insertResource(resource)
    suspend fun updateResource(resource: MediaResource) = mediaDao.updateResource(resource)
    suspend fun deleteResource(resource: MediaResource) {
        try {
            resource.fileUrl?.let { path ->
                val file = File(path)
                if (file.exists()) {
                    file.delete()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        mediaDao.deleteResource(resource)
    }

    // --- Media Progress Operations ---
    suspend fun getProgressForResource(resourceId: Int): MediaProgress? = mediaDao.getProgressForResource(resourceId)
    fun getProgressForResourceFlow(resourceId: Int): Flow<MediaProgress?> = mediaDao.getProgressForResourceFlow(resourceId)
    fun getAllProgress(): Flow<List<MediaProgress>> = mediaDao.getAllProgress()
    suspend fun insertProgress(progress: MediaProgress): Long = mediaDao.insertProgress(progress)

    fun searchMediaResources(query: String): Flow<List<MediaResource>> = mediaDao.searchMediaResources(query)

    // --- File Storage Managers ---
    fun saveImageToInternalStorage(context: Context, uri: Uri): String? {
        return saveFileToInternalStorage(context, uri, "page", "jpg")
    }

    fun saveFileToInternalStorage(context: Context, uri: Uri, prefix: String, extension: String): String? {
        return try {
            val resolver = context.contentResolver
            val inputStream = resolver.openInputStream(uri) ?: return null
            val uniqueName = "${prefix}_${UUID.randomUUID()}.$extension"
            val file = File(context.filesDir, uniqueName)
            val outputStream = FileOutputStream(file)
            
            inputStream.use { input ->
                outputStream.use { output ->
                    input.copyTo(output)
                }
            }
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
