package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

data class ChatMessage(
    val sender: String, // "Tutor" or "Student"
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

class StudyViewModel(private val repository: StudyRepository) : ViewModel() {

    // --- State Streams ---

    val books: StateFlow<List<Book>> = repository.allBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBookmarkedPages: StateFlow<List<Page>> = repository.allBookmarkedPages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedBook = MutableStateFlow<Book?>(null)
    val selectedBook: StateFlow<Book?> = _selectedBook.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedBookPages: StateFlow<List<Page>> = _selectedBook
        .flatMapLatest { book ->
            if (book != null) repository.getPagesForBook(book.id)
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedBookChapters: StateFlow<List<Chapter>> = _selectedBook
        .flatMapLatest { book ->
            if (book != null) repository.getChaptersForBook(book.id)
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedBookResources: StateFlow<List<MediaResource>> = _selectedBook
        .flatMapLatest { book ->
            if (book != null) repository.getResourcesForBook(book.id)
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMediaProgress: StateFlow<List<MediaProgress>> = repository.getAllProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Search ---
    val searchQuery = MutableStateFlow("")
    
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val searchResultsPages: StateFlow<List<Page>> = searchQuery
        .debounce(300)
        .flatMapLatest { query ->
            if (query.isBlank()) flowOf(emptyList())
            else repository.searchPages(query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val searchResultsBooks: StateFlow<List<Book>> = searchQuery
        .debounce(300)
        .flatMapLatest { query ->
            if (query.isBlank()) flowOf(emptyList())
            else repository.searchBooks(query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val searchResultsMedia: StateFlow<List<MediaResource>> = searchQuery
        .debounce(300)
        .flatMapLatest { query ->
            if (query.isBlank()) flowOf(emptyList())
            else repository.searchMediaResources(query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Active Page State ---
    private val _currentPageIndex = MutableStateFlow(0)
    val currentPageIndex: StateFlow<Int> = _currentPageIndex.asStateFlow()

    // --- AI Feature States ---
    private val _currentOcrText = MutableStateFlow<String?>(null)
    val currentOcrText: StateFlow<String?> = _currentOcrText.asStateFlow()

    private val _isOcrLoading = MutableStateFlow(false)
    val isOcrLoading: StateFlow<Boolean> = _isOcrLoading.asStateFlow()

    private val _currentExplanation = MutableStateFlow<String?>(null)
    val currentExplanation: StateFlow<String?> = _currentExplanation.asStateFlow()

    private val _isExplanationLoading = MutableStateFlow(false)
    val isExplanationLoading: StateFlow<Boolean> = _isExplanationLoading.asStateFlow()

    private val _currentDiagram = MutableStateFlow<String?>(null)
    val currentDiagram: StateFlow<String?> = _currentDiagram.asStateFlow()

    private val _isDiagramLoading = MutableStateFlow(false)
    val isDiagramLoading: StateFlow<Boolean> = _isDiagramLoading.asStateFlow()

    // --- Quizzes ---
    private val _quizQuestions = MutableStateFlow<List<SavedQuestion>>(emptyList())
    val quizQuestions: StateFlow<List<SavedQuestion>> = _quizQuestions.asStateFlow()

    private val _isQuizLoading = MutableStateFlow(false)
    val isQuizLoading: StateFlow<Boolean> = _isQuizLoading.asStateFlow()

    private val _quizCurrentScore = MutableStateFlow(0)
    val quizCurrentScore: StateFlow<Int> = _quizCurrentScore.asStateFlow()

    private val _quizFinished = MutableStateFlow(false)
    val quizFinished: StateFlow<Boolean> = _quizFinished.asStateFlow()

    // --- Uploading UI States ---
    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private val _uploadProgress = MutableStateFlow(0f)
    val uploadProgress: StateFlow<Float> = _uploadProgress.asStateFlow()

    private val _uploadingCountMessage = MutableStateFlow("")
    val uploadingCountMessage: StateFlow<String> = _uploadingCountMessage.asStateFlow()

    // --- Settings & Adaptive Custom Preferences ---
    val animationsEnabled = MutableStateFlow(true)
    val isContentManagementMode = MutableStateFlow(true) 
    val isDarkMode = MutableStateFlow(true) // Dynamic Light/Dark mode state

    // --- Study With Me Tutor Session States ---
    private val _studyWithMeMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val studyWithMeMessages: StateFlow<List<ChatMessage>> = _studyWithMeMessages.asStateFlow()

    private val _isStudyWithMeLoading = MutableStateFlow(false)
    val isStudyWithMeLoading: StateFlow<Boolean> = _isStudyWithMeLoading.asStateFlow()

    // --- High Performance Memory Cache Layers ---
    val cachedExplanations = mutableMapOf<Int, String>()
    val cachedDiagrams = mutableMapOf<Int, String>()
    val cachedQuizzes = mutableMapOf<Int, List<SavedQuestion>>()

    // --- Operations ---

    fun toggleTheme() {
        isDarkMode.value = !isDarkMode.value
    }

    fun selectBook(book: Book?) {
        _selectedBook.value = book
        if (book != null) {
            _currentPageIndex.value = (book.lastReadPageNumber - 1).coerceAtLeast(0)
            resetAiStates()
            // Quietly trigger background OCR for first page if needed
            viewModelScope.launch {
                val pages = repository.getPagesForBookSync(book.id)
                val targetIdx = (book.lastReadPageNumber - 1).coerceAtLeast(0)
                if (targetIdx in pages.indices) {
                    preloadOcrQuietly(pages[targetIdx])
                }
            }
        }
    }

    fun selectPageIndex(index: Int) {
        _currentPageIndex.value = index
        resetAiStates()
        
        // Update last read page number in DB
        viewModelScope.launch {
            val book = _selectedBook.value ?: return@launch
            val updatedBook = book.copy(lastReadPageNumber = index + 1)
            repository.updateBook(updatedBook)
            repository.updateBookProgress(book.id)
            _selectedBook.value = updatedBook

            // Background preloading of adjacent pages (OCR parsing)
            val pages = selectedBookPages.value
            if (pages.isNotEmpty()) {
                // Preload Next Page (Current Index + 1)
                val nextIdx = index + 1
                if (nextIdx in pages.indices) {
                    preloadOcrQuietly(pages[nextIdx])
                }
                // Preload Previous Page (Current Index - 1)
                val prevIdx = index - 1
                if (prevIdx in pages.indices) {
                    preloadOcrQuietly(pages[prevIdx])
                }
            }
        }
    }

    private suspend fun preloadOcrQuietly(page: Page) {
        if (!page.ocrText.isNullOrBlank()) return
        viewModelScope.launch {
            val extracted = GeminiClient.performOcr(page.imageUri)
            if (extracted.isNotBlank() && !extracted.startsWith("[")) {
                repository.updatePage(page.copy(ocrText = extracted))
            }
        }
    }

    private fun resetAiStates() {
        _currentOcrText.value = null
        _currentExplanation.value = null
        _currentDiagram.value = null
        _quizQuestions.value = emptyList()
        _quizCurrentScore.value = 0
        _quizFinished.value = false
        _studyWithMeMessages.value = emptyList()
        _isStudyWithMeLoading.value = false
    }

    // --- Create Book ---
    fun createBook(
        title: String,
        description: String,
        course: String,
        subject: String,
        author: String,
        onComplete: (Int) -> Unit
    ) {
        viewModelScope.launch {
            val book = Book(
                title = title.ifBlank { "Untitled Book" },
                description = description.ifBlank { "No description provided." },
                course = course.ifBlank { "General Course" },
                subject = subject.ifBlank { "General Subject" },
                author = author.ifBlank { "Anonymous Author" }
            )
            val newId = repository.insertBook(book)
            onComplete(newId.toInt())
        }
    }

    // --- Upload Pages ---
    fun uploadPages(context: Context, bookId: Int, uris: List<Uri>, autoSort: Boolean = true) {
        viewModelScope.launch {
            _isUploading.value = true
            _uploadProgress.value = 0f
            
            val total = uris.size
            if (total == 0) {
                _isUploading.value = false
                return@launch
            }

            val existingPages = repository.getPagesForBookSync(bookId)
            val startPageNumber = existingPages.size + 1

            data class UriWithMeta(val uri: Uri, val fileName: String, val numericalValue: Int)

            val uriMetas = uris.map { uri ->
                val name = getFileNameFromUri(context, uri) ?: "page_${System.currentTimeMillis()}"
                val numVal = extractNumberFromFilename(name)
                UriWithMeta(uri, name, numVal)
            }

            val sortedMetas = if (autoSort) {
                uriMetas.sortedWith(compareBy<UriWithMeta> { it.numericalValue }.thenBy { it.fileName })
            } else {
                uriMetas
            }

            val savedPages = mutableListOf<Page>()

            for (index in sortedMetas.indices) {
                _uploadingCountMessage.value = "${index + 1} / $total pages added..."
                _uploadProgress.value = (index + 1).toFloat() / total.toFloat()

                val item = sortedMetas[index]
                val localPath = repository.saveImageToInternalStorage(context, item.uri)
                if (localPath != null) {
                    val pNum = startPageNumber + index
                    val cleanLabel = item.fileName
                        .substringBeforeLast(".")
                        .replace("-", " ")
                        .replace("_", " ")
                        .trim()
                        .capitalizeWords()

                    val newPage = Page(
                        bookId = bookId,
                        pageNumber = pNum,
                        imageUri = localPath,
                        title = cleanLabel
                    )
                    savedPages.add(newPage)
                }
            }

            if (savedPages.isNotEmpty()) {
                repository.insertPages(savedPages)
                repository.updateBookProgress(bookId)
                if (existingPages.isEmpty()) {
                    val firstInserted = savedPages.first()
                    triggerOcrForPage(firstInserted)
                }
            }

            _isUploading.value = false
            _uploadProgress.value = 1f
        }
    }

    private fun getFileNameFromUri(context: Context, uri: Uri): String? {
        return try {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val index = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (index != -1) it.getString(index) else null
                } else null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun extractNumberFromFilename(filename: String): Int {
        val clean = filename.substringBeforeLast(".")
        val matchResult = Regex("\\d+").findAll(clean).lastOrNull()
        return matchResult?.value?.toIntOrNull() ?: 999999
    }

    private fun String.capitalizeWords(): String = split(" ").joinToString(" ") { word ->
        word.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    // --- Page Operations ---

    fun toggleBookmark(page: Page) {
        viewModelScope.launch {
            val updated = page.copy(isBookmarked = !page.isBookmarked)
            repository.updatePage(updated)
        }
    }

    fun saveNotes(page: Page, notes: String) {
        viewModelScope.launch {
            val currentStatus = getPageStudyStatus(page)
            val tag = when (currentStatus) {
                "Need Help" -> "[STATUS:HELP]"
                "Understand" -> "[STATUS:UNDERSTAND]"
                else -> "[STATUS:LEARNING]"
            }
            repository.setPageNotes(page.id, "$tag\n${notes.trim()}")
        }
    }

    fun renamePage(page: Page, newLabel: String) {
        viewModelScope.launch {
            repository.setPageLabel(page.id, newLabel)
        }
    }

    fun deletePage(page: Page) {
        viewModelScope.launch {
            repository.deletePage(page)
            val currentPages = selectedBookPages.value
            if (_currentPageIndex.value >= currentPages.size - 1) {
                _currentPageIndex.value = (currentPages.size - 2).coerceAtLeast(0)
            }
        }
    }

    fun reorderPages(bookId: Int, orderedPageIds: List<Int>) {
        viewModelScope.launch {
            repository.reorderPages(bookId, orderedPageIds)
        }
    }

    fun movePageUp(page: Page) {
        viewModelScope.launch {
            repository.movePage(page.id, -1)
        }
    }

    fun movePageDown(page: Page) {
        viewModelScope.launch {
            repository.movePage(page.id, 1)
        }
    }

    fun autoSortPagesAlphabetically(bookId: Int) {
        viewModelScope.launch {
            val pages = repository.getPagesForBookSync(bookId)
            val sorted = pages.sortedWith(compareBy<Page> { extractNumberFromFilename(it.title ?: "") }.thenBy { it.title ?: "" })
            repository.reorderPages(bookId, sorted.map { it.id })
        }
    }

    // --- Page Study Status Helpers (No Room migration / Full backward compatibility) ---

    fun getPageStudyStatus(page: Page): String {
        val notes = page.personalNotes ?: return "Learning"
        return when {
            notes.startsWith("[STATUS:HELP]") -> "Need Help"
            notes.startsWith("[STATUS:UNDERSTAND]") -> "Understand"
            notes.startsWith("[STATUS:LEARNING]") -> "Learning"
            else -> "Learning"
        }
    }

    fun getPageCleanNotes(page: Page): String {
        val notes = page.personalNotes ?: return ""
        return when {
            notes.startsWith("[STATUS:HELP]") -> notes.removePrefix("[STATUS:HELP]").trim()
            notes.startsWith("[STATUS:UNDERSTAND]") -> notes.removePrefix("[STATUS:UNDERSTAND]").trim()
            notes.startsWith("[STATUS:LEARNING]") -> notes.removePrefix("[STATUS:LEARNING]").trim()
            else -> notes
        }
    }

    fun updatePageStudyStatus(page: Page, status: String) {
        viewModelScope.launch {
            val cleanNotes = getPageCleanNotes(page)
            val tag = when (status) {
                "Need Help" -> "[STATUS:HELP]"
                "Understand" -> "[STATUS:UNDERSTAND]"
                else -> "[STATUS:LEARNING]"
            }
            val updated = page.copy(personalNotes = "$tag\n$cleanNotes")
            repository.updatePage(updated)
        }
    }

    // --- Chapters ---
    fun addChapter(bookId: Int, title: String, startPage: Int) {
        viewModelScope.launch {
            repository.insertChapter(Chapter(bookId = bookId, title = title, startPageNumber = startPage))
        }
    }

    fun deleteChapter(id: Int) {
        viewModelScope.launch {
            repository.deleteChapter(id)
        }
    }

    // --- AI Interaction Triggers with Caching ---

    fun triggerOcrForPage(page: Page) {
        if (_isOcrLoading.value) return
        _isOcrLoading.value = true
        viewModelScope.launch {
            if (!page.ocrText.isNullOrBlank()) {
                _currentOcrText.value = page.ocrText
                _isOcrLoading.value = false
                return@launch
            }

            val extracted = GeminiClient.performOcr(page.imageUri)
            _currentOcrText.value = extracted

            val updated = page.copy(ocrText = extracted)
            repository.updatePage(updated)
            _isOcrLoading.value = false
        }
    }

    fun triggerExplanation(page: Page) {
        // Serve instantly if cached in memory
        val cached = cachedExplanations[page.id]
        if (cached != null) {
            _currentExplanation.value = cached
            _isExplanationLoading.value = false
            return
        }

        if (_isExplanationLoading.value) return
        _isExplanationLoading.value = true
        _currentExplanation.value = null

        viewModelScope.launch {
            var text = page.ocrText
            if (text.isNullOrBlank() || text.startsWith("[API Key") || text.startsWith("[OCR failed")) {
                text = GeminiClient.performOcr(page.imageUri)
                val updatedPage = page.copy(ocrText = text)
                repository.updatePage(updatedPage)
                _currentOcrText.value = text
            }

            if (text.isNotBlank() && !text.startsWith("[Error") && !text.startsWith("[API")) {
                val explanation = GeminiClient.explainPage(text)
                cachedExplanations[page.id] = explanation
                _currentExplanation.value = explanation
            } else {
                _currentExplanation.value = "Unable to generate explanation. Check your API key."
            }
            _isExplanationLoading.value = false
        }
    }

    fun triggerDiagram(page: Page) {
        // Serve instantly if cached in memory
        val cached = cachedDiagrams[page.id]
        if (cached != null) {
            _currentDiagram.value = cached
            _isDiagramLoading.value = false
            return
        }

        if (_isDiagramLoading.value) return
        _isDiagramLoading.value = true
        _currentDiagram.value = null

        viewModelScope.launch {
            var text = page.ocrText
            if (text.isNullOrBlank() || text.startsWith("[API") || text.startsWith("[OCR failed")) {
                text = GeminiClient.performOcr(page.imageUri)
                val updatedPage = page.copy(ocrText = text)
                repository.updatePage(updatedPage)
                _currentOcrText.value = text
            }

            if (text.isNotBlank() && !text.startsWith("[Error") && !text.startsWith("[API")) {
                val diag = GeminiClient.generateDiagram(text)
                cachedDiagrams[page.id] = diag
                _currentDiagram.value = diag
            } else {
                _currentDiagram.value = "Unable to generate diagram. Check your API key."
            }
            _isDiagramLoading.value = false
        }
    }

    fun triggerQuiz(page: Page, difficulty: String = "Medium") {
        // Serve instantly if cached in memory
        val memCached = cachedQuizzes[page.id]
        if (memCached != null) {
            _quizQuestions.value = memCached
            _isQuizLoading.value = false
            return
        }

        if (_isQuizLoading.value) return
        _isQuizLoading.value = true
        _quizQuestions.value = emptyList()
        _quizCurrentScore.value = 0
        _quizFinished.value = false

        viewModelScope.launch {
            val cached = repository.getQuestionsForPageSync(page.id)
            if (cached.isNotEmpty()) {
                cachedQuizzes[page.id] = cached
                _quizQuestions.value = cached
                _isQuizLoading.value = false
                return@launch
            }

            var text = page.ocrText
            if (text.isNullOrBlank() || text.startsWith("[API") || text.startsWith("[OCR failed")) {
                text = GeminiClient.performOcr(page.imageUri)
                val updatedPage = page.copy(ocrText = text)
                repository.updatePage(updatedPage)
                _currentOcrText.value = text
            }

            if (text.isNotBlank() && !text.startsWith("[Error") && !text.startsWith("[API")) {
                val generated = GeminiClient.generateQuestions(text, difficulty)
                if (generated.isNotEmpty()) {
                    val entityQuestions = generated.map {
                        SavedQuestion(
                            bookId = page.bookId,
                            pageId = page.id,
                            questionText = it.questionText,
                            optionA = it.optionA,
                            optionB = it.optionB,
                            optionC = it.optionC,
                            optionD = it.optionD,
                            correctOption = it.correctOption,
                            difficulty = it.difficulty
                        )
                    }
                    repository.insertQuestions(entityQuestions)
                    cachedQuizzes[page.id] = entityQuestions
                    _quizQuestions.value = entityQuestions
                } else {
                    generateLocalFallbackQuestions(page)
                }
            } else {
                generateLocalFallbackQuestions(page)
            }
            _isQuizLoading.value = false
        }
    }

    private suspend fun generateLocalFallbackQuestions(page: Page) {
        val title = page.title ?: "this topic"
        val fallback = listOf(
            SavedQuestion(
                bookId = page.bookId,
                pageId = page.id,
                questionText = "Which of the following best describes the core concept discussed in '$title'?",
                optionA = "A general method of structuring dynamic and scalable layouts",
                optionB = "A static representation of hardcoded mock states",
                optionC = "An outdated practice not recommended in Material 3",
                optionD = "A network layer exclusively designed for high-end database servers",
                correctOption = "A"
            ),
            SavedQuestion(
                bookId = page.bookId,
                pageId = page.id,
                questionText = "When reviewing student material in the Theophilux Study Hub, how are page sequences maintained?",
                optionA = "They are randomly shuffled on every click",
                optionB = "They are dynamically tracked via physical sensor loops",
                optionC = "They are indexed automatically by filename with drag and drop manual adjustments",
                optionD = "They are permanently burned into the pixel matrices of original images",
                correctOption = "C"
            ),
            SavedQuestion(
                bookId = page.bookId,
                pageId = page.id,
                questionText = "What is a main purpose of performing OCR / Text Recognition on uploaded pages?",
                optionA = "To delete the original uploaded image file automatically",
                optionB = "To support search, summaries, explains, and smart quizzing layers",
                optionC = "To rotate the display layout by exactly 180 degrees",
                optionD = "To upload the notes publicly to external social media feeds",
                correctOption = "B"
            )
        )
        repository.insertQuestions(fallback)
        cachedQuizzes[page.id] = fallback
        _quizQuestions.value = fallback
    }

    fun submitQuizAnswer(questionIndex: Int, answer: String) {
        val currentList = _quizQuestions.value.toMutableList()
        if (questionIndex >= 0 && questionIndex < currentList.size) {
            val q = currentList[questionIndex]
            val updated = q.copy(userAnswer = answer)
            currentList[questionIndex] = updated
            _quizQuestions.value = currentList

            viewModelScope.launch {
                repository.updateQuestion(updated)
            }
        }
    }

    fun finishQuiz() {
        val currentList = _quizQuestions.value
        var correctCount = 0
        currentList.forEach { q ->
            if (q.userAnswer == q.correctOption) {
                correctCount++
            }
        }
        _quizCurrentScore.value = correctCount
        _quizFinished.value = true
    }

    fun resetQuiz() {
        viewModelScope.launch {
            val bookId = _selectedBook.value?.id ?: return@launch
            val currentPageId = selectedBookPages.value.getOrNull(_currentPageIndex.value)?.id
            
            val cleared = _quizQuestions.value.map { it.copy(userAnswer = null) }
            _quizQuestions.value = cleared
            _quizCurrentScore.value = 0
            _quizFinished.value = false
            
            cleared.forEach { repository.updateQuestion(it) }
        }
    }

    // --- "Study With Me" Chat Tutor Logic ---

    fun startStudyWithMe(page: Page) {
        _studyWithMeMessages.value = emptyList()
        _isStudyWithMeLoading.value = true
        viewModelScope.launch {
            // Guarantee we have OCR first
            var text = page.ocrText
            if (text.isNullOrBlank() || text.startsWith("[")) {
                text = GeminiClient.performOcr(page.imageUri)
                repository.updatePage(page.copy(ocrText = text))
            }

            val introMsg = if (!text.isNullOrBlank() && !text.startsWith("[")) {
                val prompt = "You are a friendly personal study tutor. Introduce yourself, state the topic of this page ('${page.title ?: "Page " + page.pageNumber}'), explain the core idea of the text below in 2-3 encouraging sentences, and ask the student a simple question to test their understanding. Text:\n$text"
                val reply = GeminiClient.explainPage(prompt)
                reply
            } else {
                "Hi there! I am your personal tutor. Let's study '${page.title ?: "Page " + page.pageNumber}' together. Write your notes, test your memory, or ask me any question about the topic!"
            }
            _studyWithMeMessages.value = listOf(ChatMessage("Tutor", introMsg))
            _isStudyWithMeLoading.value = false
        }
    }

    fun sendStudyWithMeMessage(page: Page, studentText: String) {
        if (studentText.isBlank()) return
        val currentList = _studyWithMeMessages.value.toMutableList()
        currentList.add(ChatMessage("Student", studentText))
        _studyWithMeMessages.value = currentList
        _isStudyWithMeLoading.value = true

        viewModelScope.launch {
            val text = page.ocrText ?: ""
            val conversationContext = currentList.takeLast(6).joinToString("\n") { "${it.sender}: ${it.text}" }
            
            val prompt = "You are a highly encouraging, friendly academic personal study tutor. Review the following conversation history relative to this page's study text. Respond to the student's message with a helpful, simple explanation, evaluate their understanding, clear up any mistakes in a kind manner, and ask a short interactive follow-up question. Keep your reply under 150 words.\n\nStudy Text:\n$text\n\nHistory:\n$conversationContext"
            
            val reply = GeminiClient.explainPage(prompt)
            val updatedList = _studyWithMeMessages.value.toMutableList()
            updatedList.add(ChatMessage("Tutor", reply))
            _studyWithMeMessages.value = updatedList
            _isStudyWithMeLoading.value = false
        }
    }

    fun loadCustomApiKey(context: Context) {
        val prefs = context.getSharedPreferences("theophilux_prefs", Context.MODE_PRIVATE)
        val savedKey = prefs.getString("gemini_api_key", null)
        if (!savedKey.isNullOrBlank()) {
            GeminiClient.customApiKey = savedKey
        }
    }

    fun saveCustomApiKey(context: Context, key: String) {
        val prefs = context.getSharedPreferences("theophilux_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("gemini_api_key", key).apply()
        GeminiClient.customApiKey = key
    }

    // --- Media Resource Administration & Uploading ---

    fun addMediaResource(
        bookId: Int,
        title: String,
        description: String,
        type: String, // "Notes", "Audio", "Video", "YouTube", "PDF", "Document", "Image", "External"
        externalUrl: String? = null,
        youtubeVideoId: String? = null,
        fileUri: Uri? = null,
        context: Context
    ) {
        viewModelScope.launch {
            var localPath: String? = null
            if (fileUri != null) {
                val ext = when (type) {
                    "PDF" -> "pdf"
                    "Audio" -> "mp3"
                    "Video" -> "mp4"
                    "Image" -> "jpg"
                    else -> "bin"
                }
                localPath = repository.saveFileToInternalStorage(context, fileUri, type.lowercase(), ext)
            }
            
            val resource = MediaResource(
                title = title.ifBlank { "Untitled Lesson" },
                description = description.ifBlank { "No description provided." },
                bookId = bookId,
                type = type,
                fileUrl = localPath,
                externalUrl = externalUrl,
                youtubeVideoId = youtubeVideoId?.trim()
            )
            repository.insertResource(resource)
        }
    }

    fun deleteMediaResource(resource: MediaResource) {
        viewModelScope.launch {
            repository.deleteResource(resource)
        }
    }

    // --- Unified Media Progress Tracking ---

    fun updateMediaProgress(resourceId: Int, percentage: Int, positionSeconds: Int = 0, lastPage: Int = 1) {
        viewModelScope.launch {
            val existing = repository.getProgressForResource(resourceId)
            val isCompletedNow = percentage >= 90 // 90% threshold as completion
            val updated = if (existing != null) {
                existing.copy(
                    progressPercentage = percentage.coerceIn(0, 100),
                    lastPositionSeconds = positionSeconds,
                    lastPage = lastPage,
                    isCompleted = existing.isCompleted || isCompletedNow,
                    lastAccessedAt = System.currentTimeMillis()
                )
            } else {
                MediaProgress(
                    resourceId = resourceId,
                    progressPercentage = percentage.coerceIn(0, 100),
                    lastPositionSeconds = positionSeconds,
                    lastPage = lastPage,
                    isCompleted = isCompletedNow
                )
            }
            repository.insertProgress(updated)
        }
    }

    fun loadSupabaseConfig(context: Context) {
        val prefs = context.getSharedPreferences("theophilux_prefs", Context.MODE_PRIVATE)
        val url = prefs.getString("supabase_url", null)
        val key = prefs.getString("supabase_key", null)
        if (!url.isNullOrBlank() && !key.isNullOrBlank()) {
            SupabaseClient.projectUrl = url
            SupabaseClient.anonKey = key
        }
    }

    fun saveSupabaseConfig(context: Context, url: String, key: String) {
        val prefs = context.getSharedPreferences("theophilux_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("supabase_url", url)
            .putString("supabase_key", key)
            .apply()
        SupabaseClient.projectUrl = url
        SupabaseClient.anonKey = key
    }

    fun triggerSupabaseBackup(context: Context, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        viewModelScope.launch {
            if (!SupabaseClient.isConfigured()) {
                onFailure("Supabase credentials not configured. Please open API Key settings.")
                return@launch
            }
            val service = SupabaseClient.getService()
            if (service == null) {
                onFailure("Failed to initialize Supabase client. Check your URL.")
                return@launch
            }
            val apiKey = SupabaseClient.anonKey!!
            val bearer = "Bearer $apiKey"
            
            try {
                val booksList = repository.allBooks.first()
                val mediaList = repository.getAllResources().first()
                
                if (booksList.isNotEmpty()) {
                    service.upsertBooks(apiKey, bearer, books = booksList)
                }
                if (mediaList.isNotEmpty()) {
                    service.upsertMediaResources(apiKey, bearer, resources = mediaList)
                }
                onSuccess()
            } catch (e: Exception) {
                e.printStackTrace()
                onFailure(e.localizedMessage ?: "Sync connection failed.")
            }
        }
    }
}

class StudyViewModelFactory(private val repository: StudyRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StudyViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return StudyViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
