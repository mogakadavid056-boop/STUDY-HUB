package com.example.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.Book
import com.example.data.Chapter
import com.example.data.Page
import com.example.data.SavedQuestion
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.io.File

// --- Reusable Premium Glassmorphism UI Components ---

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderStrokeColor: Color = GlassBorderGold,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    } else {
        modifier
    }

    Card(
        modifier = cardModifier,
        colors = CardDefaults.cardColors(containerColor = GlassPanelDark),
        border = BorderStroke(1.dp, borderStrokeColor),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun PremiumHeader(
    modifier: Modifier = Modifier,
    onSearchClick: () -> Unit,
    searchActive: Boolean,
    onCloseSearch: () -> Unit,
    isDarkMode: Boolean,
    onThemeToggle: () -> Unit,
    onKeyClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = GoldPrimary.copy(alpha = 0.3f),
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .background(
                Brush.verticalGradient(
                    colors = if (isDarkMode) {
                        listOf(ObsidianDark, ObsidianMedium.copy(alpha = 0.95f))
                    } else {
                        listOf(NotebookPaperBg, Color(0xFFF7F2E8))
                    }
                )
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Text(
                    text = "✦ THEOPHILUX STUDY HUB",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        brush = Brush.horizontalGradient(listOf(GoldLight, GoldPrimary, GoldMedium))
                    ),
                    modifier = Modifier.testTag("app_title")
                )
                Text(
                    text = "Learn • Understand • Grow",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (isDarkMode) TextMediumContrast else Color(0xFF706B5F),
                        letterSpacing = 1.sp
                    )
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // Key Config Fallback Button
                IconButton(
                    onClick = onKeyClick,
                    modifier = Modifier
                        .background(GlassPanelLight, CircleShape)
                        .border(1.dp, GlassBorderGold.copy(alpha = 0.3f), CircleShape)
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VpnKey,
                        contentDescription = "Configure Key",
                        tint = GoldPrimary
                    )
                }

                // Theme Toggle (Light / Dark)
                IconButton(
                    onClick = onThemeToggle,
                    modifier = Modifier
                        .background(GlassPanelLight, CircleShape)
                        .border(1.dp, GlassBorderGold.copy(alpha = 0.3f), CircleShape)
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Theme",
                        tint = GoldPrimary
                    )
                }

                IconButton(
                    onClick = { if (searchActive) onCloseSearch() else onSearchClick() },
                    modifier = Modifier
                        .background(GlassPanelLight, CircleShape)
                        .border(1.dp, GlassBorderGold.copy(alpha = 0.3f), CircleShape)
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = if (searchActive) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = "Search",
                        tint = GoldPrimary
                    )
                }
            }
        }
    }
}

// --- Main App Entry Composable ---

@Composable
fun StudyHubApp(viewModel: StudyViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Navigation State
    var currentScreen by remember { mutableStateOf("library") }
    var showKeyConfigDialog by remember { mutableStateOf(false) }
    
    // States
    val books by viewModel.books.collectAsStateWithLifecycle()
    val bookmarkedPages by viewModel.allBookmarkedPages.collectAsStateWithLifecycle()
    val selectedBook by viewModel.selectedBook.collectAsStateWithLifecycle()
    val selectedBookPages by viewModel.selectedBookPages.collectAsStateWithLifecycle()
    val selectedBookChapters by viewModel.selectedBookChapters.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    
    // Search states
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResultsPages by viewModel.searchResultsPages.collectAsStateWithLifecycle()
    val searchResultsBooks by viewModel.searchResultsBooks.collectAsStateWithLifecycle()

    // Create book fields
    var newBookTitle by remember { mutableStateOf("") }
    var newBookCourse by remember { mutableStateOf("") }
    var newBookSubject by remember { mutableStateOf("") }
    var newBookDesc by remember { mutableStateOf("") }
    var newBookAuthor by remember { mutableStateOf("") }

    // Floating action dialog states
    var showCreateBookDialog by remember { mutableStateOf(false) }
    var showAddChapterDialog by remember { mutableStateOf(false) }

    // Back handlers
    BackHandler(enabled = currentScreen != "library") {
        when (currentScreen) {
            "read" -> {
                viewModel.selectBook(null)
                currentScreen = "library"
            }
            "create_book" -> currentScreen = "library"
            "manage_pages" -> currentScreen = "read"
            "global_search" -> currentScreen = "library"
            else -> currentScreen = "library"
        }
    }

    MyApplicationTheme(darkTheme = isDarkMode) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Background ambient light glow
                if (isDarkMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawCircle(
                                    color = GoldDark.copy(alpha = 0.04f),
                                    radius = size.minDimension * 0.5f,
                                    center = Offset(size.width * 0.8f, size.height * 0.2f)
                                )
                                drawCircle(
                                    color = GoldPrimary.copy(alpha = 0.03f),
                                    radius = size.minDimension * 0.4f,
                                    center = Offset(size.width * 0.2f, size.height * 0.7f)
                                )
                            }
                    )
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Shared App Header with Theme Switcher
                    PremiumHeader(
                        onSearchClick = { currentScreen = "global_search" },
                        searchActive = currentScreen == "global_search",
                        onCloseSearch = { currentScreen = "library" },
                        isDarkMode = isDarkMode,
                        onThemeToggle = { viewModel.toggleTheme() },
                        onKeyClick = { showKeyConfigDialog = true }
                    )

                    AnimatedContent(
                        targetState = currentScreen,
                        transitionSpec = {
                            if (viewModel.animationsEnabled.value) {
                                fadeIn(animationSpec = tween(250)) togetherWith fadeOut(animationSpec = tween(200))
                            } else {
                                EnterTransition.None togetherWith ExitTransition.None
                            }
                        },
                        label = "screen_transitions",
                        modifier = Modifier.weight(1f)
                    ) { target ->
                        when (target) {
                            "library" -> {
                                LibraryScreen(
                                    books = books,
                                    bookmarkedPages = bookmarkedPages,
                                    onBookSelected = { book ->
                                        viewModel.selectBook(book)
                                        currentScreen = "read"
                                    },
                                    onCreateBookClick = {
                                        newBookTitle = ""
                                        newBookCourse = ""
                                        newBookSubject = ""
                                        newBookDesc = ""
                                        newBookAuthor = ""
                                        showCreateBookDialog = true
                                    },
                                    viewModel = viewModel
                                )
                            }
                            "read" -> {
                                selectedBook?.let { book ->
                                    ReaderScreen(
                                        book = book,
                                        pages = selectedBookPages,
                                        chapters = selectedBookChapters,
                                        viewModel = viewModel,
                                        onBackClick = {
                                            viewModel.selectBook(null)
                                            currentScreen = "library"
                                        },
                                        onManagePagesClick = {
                                            currentScreen = "manage_pages"
                                        },
                                        onAddChapterClick = {
                                            showAddChapterDialog = true
                                        }
                                    )
                                } ?: run {
                                    currentScreen = "library"
                                }
                            }
                            "manage_pages" -> {
                                selectedBook?.let { book ->
                                    ManagePagesScreen(
                                        book = book,
                                        pages = selectedBookPages,
                                        viewModel = viewModel,
                                        onBackClick = {
                                            currentScreen = "read"
                                        }
                                    )
                                } ?: run {
                                    currentScreen = "library"
                                }
                            }
                            "global_search" -> {
                                GlobalSearchScreen(
                                    query = searchQuery,
                                    onQueryChange = { viewModel.searchQuery.value = it },
                                    searchResultsBooks = searchResultsBooks,
                                    searchResultsPages = searchResultsPages,
                                    onBookClick = { book ->
                                        viewModel.selectBook(book)
                                        currentScreen = "read"
                                    },
                                    onPageClick = { page ->
                                        scope.launch {
                                            val book = viewModel.books.value.firstOrNull { it.id == page.bookId }
                                            if (book != null) {
                                                viewModel.selectBook(book)
                                                viewModel.selectPageIndex(page.pageNumber - 1)
                                                currentScreen = "read"
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- Dialogs ---

        // 0. Custom API Key Fallback & Supabase Cloud configuration Dialog
        if (showKeyConfigDialog) {
            var enteredOpenRouterKey by remember { mutableStateOf(com.example.data.OpenRouterClient.customApiKey ?: "") }
            var enteredKey by remember { mutableStateOf(com.example.data.GeminiClient.customApiKey ?: "") }
            var enteredSupaUrl by remember { mutableStateOf(com.example.data.SupabaseClient.projectUrl ?: "") }
            var enteredSupaKey by remember { mutableStateOf(com.example.data.SupabaseClient.anonKey ?: "") }
            var isSyncing by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { showKeyConfigDialog = false },
                containerColor = if (isDarkMode) ObsidianMedium else Color.White,
                title = {
                    Text(
                        "🔑 CLOUD & DEV CONFIGS",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "🤖 OPENROUTER AI KEY (AGENT)",
                            fontWeight = FontWeight.Bold,
                            color = GoldPrimary,
                            style = MaterialTheme.typography.labelSmall
                        )
                        OutlinedTextField(
                            value = enteredOpenRouterKey,
                            onValueChange = { enteredOpenRouterKey = it },
                            label = { Text("Paste OpenRouter Key (sk-or-v1-...) here...", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderGold else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "💡 GEMINI AI KEY (OPTIONAL)",
                            fontWeight = FontWeight.Bold,
                            color = GoldPrimary,
                            style = MaterialTheme.typography.labelSmall
                        )
                        OutlinedTextField(
                            value = enteredKey,
                            onValueChange = { enteredKey = it },
                            label = { Text("Paste Gemini Key here...", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderGold else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider(color = GlassBorderGold.copy(alpha = 0.3f), thickness = 1.dp)

                        Text(
                            text = "☁️ SUPABASE POSTGRES CONFIG",
                            fontWeight = FontWeight.Bold,
                            color = GoldPrimary,
                            style = MaterialTheme.typography.labelSmall
                        )
                        OutlinedTextField(
                            value = enteredSupaUrl,
                            onValueChange = { enteredSupaUrl = it },
                            label = { Text("Supabase URL (https://xyz.supabase.co)", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderGold else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = enteredSupaKey,
                            onValueChange = { enteredSupaKey = it },
                            label = { Text("Supabase Anon Key", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderGold else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (com.example.data.SupabaseClient.isConfigured()) {
                            Button(
                                onClick = {
                                    isSyncing = true
                                    viewModel.triggerSupabaseBackup(
                                        context = context,
                                        onSuccess = {
                                            isSyncing = false
                                            Toast.makeText(context, "☁️ Cloud backup to Supabase completed successfully!", Toast.LENGTH_LONG).show()
                                        },
                                        onFailure = { err ->
                                            isSyncing = false
                                            Toast.makeText(context, "❌ Sync failed: $err", Toast.LENGTH_LONG).show()
                                        }
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GlassPanelLight),
                                border = BorderStroke(1.dp, GoldPrimary),
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !isSyncing
                            ) {
                                Icon(imageVector = Icons.Default.CloudSync, contentDescription = null, tint = GoldPrimary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSyncing) "Syncing..." else "☁️ SYNC LOCAL TO CLOUD", color = GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.saveCustomOpenRouterKey(context, enteredOpenRouterKey)
                            viewModel.saveCustomApiKey(context, enteredKey)
                            viewModel.saveSupabaseConfig(context, enteredSupaUrl, enteredSupaKey)
                            Toast.makeText(context, "Cloud configurations updated!", Toast.LENGTH_SHORT).show()
                            showKeyConfigDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark)
                    ) {
                        Text("SAVE CONFIGS", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            viewModel.saveCustomOpenRouterKey(context, "")
                            viewModel.saveCustomApiKey(context, "")
                            viewModel.saveSupabaseConfig(context, "", "")
                            Toast.makeText(context, "All local credential configs cleared.", Toast.LENGTH_SHORT).show()
                            showKeyConfigDialog = false
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                    ) {
                        Text("CLEAR ALL")
                    }
                },
                modifier = Modifier.border(1.dp, GlassBorderGold, RoundedCornerShape(28.dp))
            )
        }

        if (showCreateBookDialog) {
            AlertDialog(
                onDismissRequest = { showCreateBookDialog = false },
                containerColor = if (isDarkMode) ObsidianMedium else Color.White,
                title = {
                    Text(
                        "＋ CREATE NEW TOPIC",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = newBookTitle,
                            onValueChange = { newBookTitle = it },
                            label = { Text("Topic Title (e.g. Python)", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderWhite else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("new_book_title")
                        )

                        OutlinedTextField(
                            value = newBookCourse,
                            onValueChange = { newBookCourse = it },
                            label = { Text("Course (e.g. Computer Science)", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderWhite else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = newBookSubject,
                            onValueChange = { newBookSubject = it },
                            label = { Text("Subject / Sub-Category", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderWhite else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = newBookAuthor,
                            onValueChange = { newBookAuthor = it },
                            label = { Text("Author / Lecturer", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderWhite else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = newBookDesc,
                            onValueChange = { newBookDesc = it },
                            label = { Text("Description", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderWhite else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newBookTitle.isBlank()) {
                                Toast.makeText(context, "Title cannot be empty!", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            viewModel.createBook(
                                title = newBookTitle,
                                description = newBookDesc,
                                course = newBookCourse,
                                subject = newBookSubject,
                                author = newBookAuthor
                            ) { newId ->
                                scope.launch {
                                    val allBooksList = viewModel.books.value
                                    val book = allBooksList.firstOrNull { it.id == newId } ?: Book(
                                        id = newId,
                                        title = newBookTitle,
                                        description = newBookDesc,
                                        course = newBookCourse,
                                        subject = newBookSubject,
                                        author = newBookAuthor
                                    )
                                    viewModel.selectBook(book)
                                    showCreateBookDialog = false
                                    currentScreen = "read"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark),
                        modifier = Modifier.testTag("create_book_confirm")
                    ) {
                        Text("CREATE TOPIC", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showCreateBookDialog = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Text("Cancel")
                    }
                },
                modifier = Modifier.border(1.dp, GlassBorderGold, RoundedCornerShape(28.dp))
            )
        }

        if (showAddChapterDialog) {
            var chapterTitle by remember { mutableStateOf("") }
            var chapterPageNum by remember { mutableStateOf("1") }

            AlertDialog(
                onDismissRequest = { showAddChapterDialog = false },
                containerColor = if (isDarkMode) ObsidianMedium else Color.White,
                title = {
                    Text(
                        "＋ ADD CHAPTER MARKER",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = chapterTitle,
                            onValueChange = { chapterTitle = it },
                            label = { Text("Chapter Title (e.g. Loops)", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderWhite else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = chapterPageNum,
                            onValueChange = { chapterPageNum = it },
                            label = { Text("Starts on Page Number", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = if (isDarkMode) GlassBorderWhite else Color.LightGray,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val startPage = chapterPageNum.toIntOrNull() ?: 1
                            val book = selectedBook
                            if (chapterTitle.isBlank()) {
                                Toast.makeText(context, "Chapter title cannot be empty", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (book != null) {
                                viewModel.addChapter(book.id, chapterTitle, startPage)
                                showAddChapterDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark)
                    ) {
                        Text("ADD CHAPTER", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showAddChapterDialog = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Text("Cancel")
                    }
                },
                modifier = Modifier.border(1.dp, GlassBorderGold, RoundedCornerShape(28.dp))
            )
        }
    }
}

// --- SCREEN 1: Library Hub Screen ---

@Composable
fun LibraryScreen(
    books: List<Book>,
    bookmarkedPages: List<Page>,
    onBookSelected: (Book) -> Unit,
    onCreateBookClick: () -> Unit,
    viewModel: StudyViewModel
) {
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    var sortingMode by remember { mutableStateOf("recent") }

    val sortedBooks = remember(books, sortingMode) {
        when (sortingMode) {
            "alpha" -> books.sortedBy { it.title.lowercase() }
            "course" -> books.sortedBy { it.course.lowercase() }
            "progress" -> books.sortedByDescending { it.completionProgress }
            else -> books.sortedByDescending { it.dateCreated }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Continue Reading Banner with exact progression metrics
        val lastReadBook = remember(books) {
            books.firstOrNull { it.completionProgress > 0 && it.completionProgress < 100 } 
                ?: books.firstOrNull { it.completionProgress > 0 }
        }

        lastReadBook?.let { book ->
            GlassCard(
                borderStrokeColor = GoldPrimary.copy(alpha = 0.6f),
                onClick = { onBookSelected(book) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp, 72.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Brush.verticalGradient(listOf(GoldDark, ObsidianMedium)))
                            .border(1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = book.title.take(1).uppercase(),
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CONTINUE READING",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = GoldPrimary,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        )
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Page ${book.lastReadPageNumber} • ${book.completionProgress}% Study Completed",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = if (isDarkMode) TextMediumContrast else Color.Gray
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { book.completionProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = GoldPrimary,
                            trackColor = if (isDarkMode) GlassBorderWhite else Color.LightGray
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.ArrowForward,
                        contentDescription = "Resume",
                        tint = GoldPrimary
                    )
                }
            }
        }

        // Library Title & sorting row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(imageVector = Icons.AutoMirrored.Filled.LibraryBooks, contentDescription = null, tint = GoldPrimary)
                Text(
                    text = "📚 MY STUDY HUB",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        letterSpacing = 0.5.sp
                    )
                )
            }

            Button(
                onClick = onCreateBookClick,
                colors = ButtonDefaults.buttonColors(containerColor = GlassPanelLight),
                border = BorderStroke(1.dp, GlassBorderGold),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("create_topic_button")
            ) {
                Text(
                    "＋ NEW TOPIC",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = GoldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        // Sorting Row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val filters = listOf(
                "recent" to "Recently Added",
                "alpha" to "Alphabetical",
                "course" to "Course Grid",
                "progress" to "By Completion"
            )
            items(filters) { (id, label) ->
                val active = sortingMode == id
                FilterChip(
                    selected = active,
                    onClick = { sortingMode = id },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldPrimary.copy(alpha = 0.2f),
                        selectedLabelColor = GoldPrimary,
                        selectedLeadingIconColor = GoldPrimary,
                        containerColor = if (isDarkMode) ObsidianMedium else Color(0xFFF3EEE3),
                        labelColor = if (isDarkMode) TextMediumContrast else Color.DarkGray
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = active,
                        borderColor = if (isDarkMode) GlassBorderWhite else Color.LightGray,
                        selectedBorderColor = GoldPrimary
                    )
                )
            }
        }

        if (sortedBooks.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = "No books",
                        tint = GoldPrimary,
                        modifier = Modifier.size(54.dp)
                    )
                    Text(
                        text = "Build Your Personal Digital University",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        ),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Photograph physical books or load note pages, arrange them automatically, generate diagrams and quizzes, and master subjects interactively.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (isDarkMode) TextMediumContrast else Color.Gray
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Button(
                        onClick = onCreateBookClick,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text("＋ CREATE YOUR FIRST TOPIC", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                sortedBooks.forEach { book ->
                    BookCardItem(book = book, onClick = { onBookSelected(book) }, isDarkMode = isDarkMode)
                }
            }
        }

        // Bookmark list
        if (bookmarkedPages.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(imageVector = Icons.Default.Bookmark, contentDescription = null, tint = GoldPrimary)
                Text(
                    text = "⭐ SAVED BOOKMARKS",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        letterSpacing = 0.5.sp
                    )
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(bookmarkedPages) { page ->
                    val targetBook = books.firstOrNull { it.id == page.bookId }
                    
                    GlassCard(
                        borderStrokeColor = GlassBorderWhite,
                        onClick = {
                            if (targetBook != null) {
                                viewModel.selectBook(targetBook)
                                viewModel.selectPageIndex(page.pageNumber - 1)
                                onBookSelected(targetBook)
                            }
                        },
                        modifier = Modifier.width(120.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(90.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(NotebookPaperBg)
                                    .border(1.dp, NotebookPaperLine, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (page.imageUri.isNotEmpty() && File(page.imageUri).exists()) {
                                    AsyncImage(
                                        model = page.imageUri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(imageVector = Icons.AutoMirrored.Filled.Article, tint = GoldPrimary, contentDescription = null)
                                }
                            }
                            Text(
                                text = targetBook?.title ?: "Topic",
                                style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = page.title ?: "Page ${page.pageNumber}",
                                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onBackground),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BookCardItem(book: Book, onClick: () -> Unit, isDarkMode: Boolean) {
    GlassCard(
        borderStrokeColor = GlassBorderGold,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Elegant digital book cover
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .height(115.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(ObsidianLight, ObsidianMedium, ObsidianDark)
                        )
                    )
                    .border(1.dp, GlassBorderGold, RoundedCornerShape(8.dp))
                    .drawBehind {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent),
                                startX = 0f,
                                endX = 10.dp.toPx()
                            )
                        )
                    }
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = book.course.take(15).uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 6.sp,
                            color = TextMediumContrast,
                            letterSpacing = 0.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "📖",
                            fontSize = 20.sp,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = GoldLight,
                                fontSize = 8.sp,
                                textAlign = TextAlign.Center
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "THEOPHILUX HUB",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 5.sp,
                            color = GoldPrimary.copy(alpha = 0.6f),
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            // Book description column
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.course.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = GoldPrimary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = book.description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (isDarkMode) TextMediumContrast else Color.DarkGray
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lecturer: ${book.author}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isDarkMode) TextMediumContrast else Color.Gray,
                            fontSize = 9.sp
                        )
                    )

                    Text(
                        text = "${book.completionProgress}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                LinearProgressIndicator(
                    progress = { book.completionProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(1.5.dp)),
                    color = GoldPrimary,
                    trackColor = if (isDarkMode) GlassBorderWhite else Color.LightGray
                )
            }
        }
    }
}

// --- SCREEN 2: Reader Screen (Document Pinch-Zoom, Swipe, & Focus Reading Modes) ---

@Composable
fun ReaderScreen(
    book: Book,
    pages: List<Page>,
    chapters: List<Chapter>,
    viewModel: StudyViewModel,
    onBackClick: () -> Unit,
    onManagePagesClick: () -> Unit,
    onAddChapterClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

    // Observe modular multimedia database entries
    val mediaResources by viewModel.selectedBookResources.collectAsStateWithLifecycle()
    val allProgress by viewModel.allMediaProgress.collectAsStateWithLifecycle()
    var activeReaderSection by remember { mutableStateOf("dashboard") }

    // Intercept back presses to take user back to Topic details dashboard
    BackHandler(enabled = activeReaderSection != "dashboard") {
        activeReaderSection = "dashboard"
    }

    when (activeReaderSection) {
        "dashboard" -> {
            MediaDashboard(
                book = book,
                resources = mediaResources,
                allProgress = allProgress,
                onLaunchSection = { activeReaderSection = it },
                onAddResourceClick = { activeReaderSection = "add_resource" },
                onDeleteResource = { viewModel.deleteMediaResource(it) },
                isDarkMode = isDarkMode
            )
        }
        "audio_list" -> {
            AudioPlaylistPlayer(
                book = book,
                resources = mediaResources,
                allProgress = allProgress,
                viewModel = viewModel,
                onBack = { activeReaderSection = "dashboard" }
            )
        }
        "video_list" -> {
            VideoClassPlayer(
                book = book,
                resources = mediaResources,
                allProgress = allProgress,
                viewModel = viewModel,
                onBack = { activeReaderSection = "dashboard" }
            )
        }
        "pdf_list" -> {
            InAppPdfReader(
                book = book,
                resources = mediaResources,
                allProgress = allProgress,
                viewModel = viewModel,
                onBack = { activeReaderSection = "dashboard" }
            )
        }
        "add_resource" -> {
            AddResourceForm(
                book = book,
                viewModel = viewModel,
                onBack = { activeReaderSection = "dashboard" }
            )
        }
        "animation_studio" -> {
            AnimationStudioView(
                book = book,
                viewModel = viewModel,
                onBack = { activeReaderSection = "dashboard" }
            )
        }
        "scanned_notes" -> {
            // Active Reader Indices
            val currentPageIndex by viewModel.currentPageIndex.collectAsStateWithLifecycle()
            val isUploading by viewModel.isUploading.collectAsStateWithLifecycle()
            val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
            val uploadProgressMsg by viewModel.uploadingCountMessage.collectAsStateWithLifecycle()

            val currentPage = pages.getOrNull(currentPageIndex)
            val totalPages = pages.size

            // UI Interactive States (Zoom, Focus Mode, Paging Grid modal)
            var isFocusMode by remember { mutableStateOf(false) }
            var showJumpGridDialog by remember { mutableStateOf(false) }
            var activeAiTab by remember { mutableStateOf("none") } // none, explain, diagram, quiz, notes, study

            // Pick images contract
            val imagePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetMultipleContents()
            ) { uris ->
                if (uris.isNotEmpty()) {
                    viewModel.uploadPages(context, book.id, uris, autoSort = true)
                }
            }

            // Pinch-to-Zoom Local transformable states
            var scale by remember { mutableStateOf(1f) }
            var offset by remember { mutableStateOf(Offset.Zero) }
            val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
                scale = (scale * zoomChange).coerceIn(1f, 4f)
                if (scale > 1f) {
                    offset += offsetChange
                } else {
                    offset = Offset.Zero
                }
            }

            // Reset zoom transformation when swiping pages
            LaunchedEffect(currentPageIndex) {
                scale = 1f
                offset = Offset.Zero
            }

            // Touch swipe gesture detector state
            var dragX by remember { mutableStateOf(0f) }

            Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AnimatedVisibility(
                visible = !isFocusMode,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDarkMode) ObsidianMedium else Color(0xFFFFFDF9))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBackClick) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = GoldPrimary)
                        }
                        Column(modifier = Modifier.widthIn(max = 160.dp)) {
                            Text(
                                text = book.title.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = GoldPrimary,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentPage?.title ?: "Page ${currentPageIndex + 1}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Toolbar actions
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        currentPage?.let { page ->
                            // Bookmark Trigger
                            IconButton(onClick = { viewModel.toggleBookmark(page) }) {
                                Icon(
                                    imageVector = if (page.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Bookmark",
                                    tint = GoldPrimary
                                )
                            }

                            // Focus mode trigger
                            IconButton(onClick = { isFocusMode = true }) {
                                Icon(
                                    imageVector = Icons.Default.Fullscreen,
                                    contentDescription = "Focus Mode",
                                    tint = GoldPrimary
                                )
                            }

                            // Notes Panel trigger
                            IconButton(onClick = { activeAiTab = if (activeAiTab == "notes") "none" else "notes" }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Notes,
                                    contentDescription = "Notes",
                                    tint = if (activeAiTab == "notes") GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (viewModel.isContentManagementMode.value) {
                            IconButton(onClick = onAddChapterClick) {
                                Icon(imageVector = Icons.Default.Segment, contentDescription = "Chapters", tint = GoldPrimary)
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = !isFocusMode,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                ReaderBottomNavigation(
                    currentPageIndex = currentPageIndex,
                    totalPages = totalPages,
                    onPrevClick = { if (currentPageIndex > 0) viewModel.selectPageIndex(currentPageIndex - 1) },
                    onNextClick = { if (currentPageIndex < totalPages - 1) viewModel.selectPageIndex(currentPageIndex + 1) },
                    onManagePagesClick = onManagePagesClick,
                    onAddPagesClick = { imagePickerLauncher.launch("image/*") }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isFocusMode) PaddingValues(0.dp) else innerPadding)
        ) {
            // Uploading progress
            if (isUploading && !isFocusMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GoldPrimary.copy(alpha = 0.1f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("📥 UPLOADING PAGES...", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
                        Text(uploadProgressMsg, style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onBackground))
                    }
                    LinearProgressIndicator(
                        progress = { uploadProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = GoldPrimary,
                        trackColor = if (isDarkMode) GlassBorderWhite else Color.LightGray
                    )
                }
            }

            // Central viewer split
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                // Book visual column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (pages.isEmpty()) {
                        GlassCard(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("📖 No Pages Loaded", style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold))
                                Text(
                                    "This digital textbook is currently empty. Upload photos of handwritten documents or pages to start.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray),
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = { imagePickerLauncher.launch("image/*") },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark),
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.FileUpload, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("UPLOAD STUDY NOTES", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        currentPage?.let { page ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Page status badge selector
                                Box {
                                    var showStatusPopup by remember { mutableStateOf(false) }
                                    val status = viewModel.getPageStudyStatus(page)
                                    val statusColor = when (status) {
                                        "Understand" -> Color(0xFF4CAF50)
                                        "Need Help" -> Color(0xFFF44336)
                                        else -> GoldPrimary
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(statusColor.copy(alpha = 0.15f))
                                            .border(1.dp, statusColor, RoundedCornerShape(12.dp))
                                            .clickable { showStatusPopup = true }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = when (status) {
                                                "Understand" -> "😊 Understand"
                                                "Need Help" -> "😕 Need Help"
                                                else -> "🤔 Learning"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = statusColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, tint = statusColor, modifier = Modifier.size(14.dp))
                                    }

                                    DropdownMenu(
                                        expanded = showStatusPopup,
                                        onDismissRequest = { showStatusPopup = false },
                                        modifier = Modifier.background(if (isDarkMode) ObsidianMedium else Color.White)
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("😕 Need Help", color = Color(0xFFF44336)) },
                                            onClick = {
                                                viewModel.updatePageStudyStatus(page, "Need Help")
                                                showStatusPopup = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("🤔 Learning", color = GoldPrimary) },
                                            onClick = {
                                                viewModel.updatePageStudyStatus(page, "Learning")
                                                showStatusPopup = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("😊 Understand", color = Color(0xFF4CAF50)) },
                                            onClick = {
                                                viewModel.updatePageStudyStatus(page, "Understand")
                                                showStatusPopup = false
                                            }
                                        )
                                    }
                                }

                                // Interactive number click opens Grid Paging Modal
                                Text(
                                    text = "PAGE ${currentPageIndex + 1} / $totalPages",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = GoldPrimary,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(GoldPrimary.copy(alpha = 0.08f))
                                        .clickable { showJumpGridDialog = true }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )

                                // Simple Focus Mode Floating Exit Indicator
                                if (isFocusMode) {
                                    Text(
                                        text = "Exit Focus Mode",
                                        style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(GlassPanelLight)
                                            .border(1.dp, GlassBorderGold, RoundedCornerShape(8.dp))
                                            .clickable { isFocusMode = false }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            // Document page canvas with Pinch Transform, Pan & Swipe gesture routing
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(NotebookPaperBg)
                                    .border(1.dp, GlassBorderGold, RoundedCornerShape(12.dp))
                                    .shadow(elevation = 6.dp, shape = RoundedCornerShape(12.dp))
                                    // Pinch Transform Gestures
                                    .transformable(state = transformState)
                                    // Touch Page Swipes & Panning (routing based on zoom level)
                                    .pointerInput(scale) {
                                        detectDragGestures(
                                            onDragEnd = {
                                                if (scale == 1f) {
                                                    if (dragX > 80) { // Right Swipe -> Previous
                                                        if (currentPageIndex > 0) viewModel.selectPageIndex(currentPageIndex - 1)
                                                    } else if (dragX < -80) { // Left Swipe -> Next
                                                        if (currentPageIndex < totalPages - 1) viewModel.selectPageIndex(currentPageIndex + 1)
                                                    }
                                                }
                                                dragX = 0f
                                            },
                                            onDrag = { _, dragAmount ->
                                                if (scale == 1f) {
                                                    dragX += dragAmount.x
                                                } else {
                                                    offset += dragAmount
                                                }
                                            }
                                        )
                                    }
                                    .drawBehind {
                                        // Standard red notebook guidelines
                                        drawLine(
                                            color = Color(0xFFE07A5F).copy(alpha = 0.4f),
                                            start = Offset(20.dp.toPx(), 0f),
                                            end = Offset(20.dp.toPx(), size.height),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = offset.x,
                                            translationY = offset.y
                                        )
                                ) {
                                    if (page.imageUri.isNotEmpty() && File(page.imageUri).exists()) {
                                        AsyncImage(
                                            model = page.imageUri,
                                            contentDescription = "Textbook Page",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(10.dp)
                                        )
                                    } else {
                                        Icon(imageVector = Icons.Default.Image, tint = GoldPrimary, contentDescription = null, modifier = Modifier.size(48.dp).align(Alignment.Center))
                                    }
                                }

                                // Interactive floating Zoom overlay controls
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .background(GlassPanelDark.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                                        .border(1.dp, GlassBorderGold, RoundedCornerShape(20.dp))
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(onClick = { scale = (scale + 0.5f).coerceAtMost(4f) }, modifier = Modifier.size(32.dp)) {
                                        Icon(imageVector = Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = GoldPrimary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { scale = (scale - 0.5f).coerceAtLeast(1f) }, modifier = Modifier.size(32.dp)) {
                                        Icon(imageVector = Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = GoldPrimary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { scale = 1f; offset = Offset.Zero }, modifier = Modifier.size(32.dp)) {
                                        Icon(imageVector = Icons.Default.RestartAlt, contentDescription = "Reset Zoom", tint = GoldPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            // Interactive quick bottom action chips
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                InteractiveActionChip(
                                    label = "EXPLAIN",
                                    icon = Icons.Default.AutoAwesome,
                                    active = activeAiTab == "explain",
                                    onClick = {
                                        activeAiTab = if (activeAiTab == "explain") "none" else "explain"
                                        viewModel.triggerExplanation(page)
                                    },
                                    modifier = Modifier.weight(1f)
                                )

                                InteractiveActionChip(
                                    label = "DIAGRAM",
                                    icon = Icons.Default.BarChart,
                                    active = activeAiTab == "diagram",
                                    onClick = {
                                        activeAiTab = if (activeAiTab == "diagram") "none" else "diagram"
                                        viewModel.triggerDiagram(page)
                                    },
                                    modifier = Modifier.weight(1f)
                                )

                                InteractiveActionChip(
                                    label = "QUIZ",
                                    icon = Icons.Default.Psychology,
                                    active = activeAiTab == "quiz",
                                    onClick = {
                                        activeAiTab = if (activeAiTab == "quiz") "none" else "quiz"
                                        viewModel.triggerQuiz(page)
                                    },
                                    modifier = Modifier.weight(1f)
                                )

                                InteractiveActionChip(
                                    label = "STUDY",
                                    icon = Icons.Default.School,
                                    active = activeAiTab == "study",
                                    onClick = {
                                        activeAiTab = if (activeAiTab == "study") "none" else "study"
                                        viewModel.startStudyWithMe(page)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Sliding Drawer: AI personal tutor panel
                AnimatedVisibility(
                    visible = activeAiTab != "none",
                    enter = slideInHorizontally(initialOffsetX = { it }),
                    exit = slideOutHorizontally(targetOffsetX = { it })
                ) {
                    Box(
                        modifier = Modifier
                            .width(280.dp)
                            .fillMaxHeight()
                            .background(if (isDarkMode) ObsidianMedium else Color(0xFFFFFDF9))
                            .drawBehind {
                                drawLine(
                                    color = GlassBorderGold,
                                    start = Offset(0f, 0f),
                                    end = Offset(0f, size.height),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                    ) {
                        currentPage?.let { page ->
                            AiTutorPanel(
                                tab = activeAiTab,
                                page = page,
                                viewModel = viewModel,
                                onClose = { activeAiTab = "none" }
                            )
                        }
                    }
                }
            }

            // Table of Contents chapter markers overlay trigger drawer
            if (chapters.isNotEmpty() && !isFocusMode) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDarkMode) ObsidianMedium.copy(alpha = 0.5f) else Color(0xFFF3EEE3))
                        .padding(vertical = 4.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(chapters) { chapter ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(GlassPanelLight)
                                .border(1.dp, GlassBorderGold.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .clickable {
                                    val targetIdx = chapter.startPageNumber - 1
                                    if (targetIdx in pages.indices) {
                                        viewModel.selectPageIndex(targetIdx)
                                    } else {
                                        Toast.makeText(context, "Page ${chapter.startPageNumber} not uploaded yet", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "📖 ${chapter.title} (p. ${chapter.startPageNumber})",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Page Grid Navigator Modal ---
    if (showJumpGridDialog) {
        Dialog(onDismissRequest = { showJumpGridDialog = false }) {
            GlassCard(
                borderStrokeColor = GoldPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "📖 JUMP TO PAGE",
                        style = MaterialTheme.typography.titleMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold)
                    )
                    IconButton(onClick = { showJumpGridDialog = false }, modifier = Modifier.size(24.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = GoldPrimary)
                    }
                }
                
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                ) {
                    items(totalPages) { idx ->
                        val isCurrent = idx == currentPageIndex
                        val btnBg = if (isCurrent) GoldPrimary else GlassPanelLight
                        val btnText = if (isCurrent) ObsidianDark else MaterialTheme.colorScheme.onSurface
                        val borderCol = if (isCurrent) GoldPrimary else GlassBorderGold.copy(alpha = 0.5f)
                        
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(btnBg)
                                .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.selectPageIndex(idx)
                                    showJumpGridDialog = false
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = String.format("%02d", idx + 1),
                                fontWeight = FontWeight.Bold,
                                color = btnText,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
    }
    }
}

// --- SCREEN 3: AI Tutor Drawer Sidebar Panel with Markdown & Study Chats ---

@Composable
fun AiTutorPanel(
    tab: String,
    page: Page,
    viewModel: StudyViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    
    // Feature state triggers
    val ocrText by viewModel.currentOcrText.collectAsStateWithLifecycle()
    val isOcrLoading by viewModel.isOcrLoading.collectAsStateWithLifecycle()
    
    val explanation by viewModel.currentExplanation.collectAsStateWithLifecycle()
    val isExplanationLoading by viewModel.isExplanationLoading.collectAsStateWithLifecycle()

    val diagram by viewModel.currentDiagram.collectAsStateWithLifecycle()
    val isDiagramLoading by viewModel.isDiagramLoading.collectAsStateWithLifecycle()

    val quizQuestions by viewModel.quizQuestions.collectAsStateWithLifecycle()
    val isQuizLoading by viewModel.isQuizLoading.collectAsStateWithLifecycle()
    val quizScore by viewModel.quizCurrentScore.collectAsStateWithLifecycle()
    val quizFinished by viewModel.quizFinished.collectAsStateWithLifecycle()

    // Study With Me Chat state
    val chatMessages by viewModel.studyWithMeMessages.collectAsStateWithLifecycle()
    val isChatLoading by viewModel.isStudyWithMeLoading.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        // Title banner
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = when (tab) {
                        "explain" -> Icons.Default.AutoAwesome
                        "diagram" -> Icons.Default.BarChart
                        "quiz" -> Icons.Default.Psychology
                        "notes" -> Icons.Default.NoteAlt
                        "study" -> Icons.Default.School
                        else -> Icons.Default.Notes
                    },
                    contentDescription = null,
                    tint = GoldPrimary
                )
                Text(
                    text = when (tab) {
                        "explain" -> "✨ SIMPLE EXPLAINER"
                        "diagram" -> "📊 CONCEPT MAP"
                        "quiz" -> "🧠 STUDY QUIZ"
                        "notes" -> "📝 PAGE NOTES"
                        "study" -> "✨ STUDY WITH ME"
                        else -> "AI TUTOR"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = GoldPrimary)
                )
            }

            IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = GoldPrimary)
            }
        }

        HorizontalDivider(color = GlassBorderGold.copy(alpha = 0.3f), thickness = 1.dp, modifier = Modifier.padding(bottom = 12.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                "explain" -> {
                    if (isExplanationLoading) {
                        AiLoadingIndicator(message = "Tutor simplifying text...")
                    } else {
                        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            Text(
                                text = explanation ?: "Press 'EXPLAIN' to generate a simplified breakdown of this page.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 22.sp
                                )
                            )
                        }
                    }
                }
                "diagram" -> {
                    if (isDiagramLoading) {
                        AiLoadingIndicator(message = "Rendering block diagram...")
                    } else {
                        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            Text(
                                text = "CONCEPT VISUALIZATION",
                                style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isDarkMode) ObsidianDark else Color(0xFFF3EEE3))
                                    .border(1.dp, GlassBorderGold, RoundedCornerShape(8.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = diagram ?: "No schematic diagram generated. Run DIAGRAM to draw ASCII flowcharts.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        color = if (isDarkMode) TextGoldHighlight else ObsidianMedium,
                                        lineHeight = 16.sp
                                    )
                                )
                            }
                        }
                    }
                }
                "quiz" -> {
                    if (isQuizLoading) {
                        AiLoadingIndicator(message = "Formulating questions...")
                    } else if (quizQuestions.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("Quiz ready to formulate from notes.", color = if (isDarkMode) TextMediumContrast else Color.Gray)
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { viewModel.triggerQuiz(page) },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark)
                            ) {
                                Text("Generate Interactive Quiz", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        QuizSection(
                            questions = quizQuestions,
                            score = quizScore,
                            finished = quizFinished,
                            viewModel = viewModel,
                            isDarkMode = isDarkMode,
                            page = page
                        )
                    }
                }
                "notes" -> {
                    val initialNotes = remember(page) { viewModel.getPageCleanNotes(page) }
                    var notesText by remember(page) { mutableStateOf(initialNotes) }
                    
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Durable academic annotations relative to this page:",
                            style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray)
                        )
                        OutlinedTextField(
                            value = notesText,
                            onValueChange = {
                                notesText = it
                                viewModel.saveNotes(page, it)
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = GlassBorderGold,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            placeholder = { Text("Record definitions, lecture reminders...", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        )
                        Button(
                            onClick = {
                                Toast.makeText(context, "Notes persisted automatically!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("PERSIST NOTES", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                "study" -> {
                    // conversational "Study With Me" Chat UI
                    Column(modifier = Modifier.fillMaxSize()) {
                        val listState = rememberLazyListState()
                        
                        LaunchedEffect(chatMessages.size) {
                            if (chatMessages.isNotEmpty()) {
                                listState.animateScrollToItem(chatMessages.size - 1)
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(if (isDarkMode) ObsidianDark else Color(0xFFF3EEE3), RoundedCornerShape(8.dp))
                                .border(1.dp, GlassBorderWhite, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(chatMessages) { msg ->
                                val isTutor = msg.sender == "Tutor"
                                val alignment = if (isTutor) Alignment.Start else Alignment.End
                                val bubbleBg = if (isTutor) GlassPanelLight else GoldPrimary.copy(alpha = 0.2f)
                                val borderCol = if (isTutor) GlassBorderGold else GoldPrimary
                                
                                Column(horizontalAlignment = alignment, modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(bubbleBg)
                                            .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                                            .padding(8.dp)
                                            .widthIn(max = 220.dp)
                                    ) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = MaterialTheme.colorScheme.onSurface,
                                                lineHeight = 16.sp
                                            )
                                        )
                                    }
                                }
                            }
                            
                            if (isChatLoading) {
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(color = GoldPrimary, modifier = Modifier.size(12.dp))
                                        Text("Tutor typing...", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary))
                                    }
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        var inputMessage by remember { mutableStateOf("") }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedTextField(
                                value = inputMessage,
                                onValueChange = { inputMessage = it },
                                placeholder = { Text("Answer tutor / Ask questions...", fontSize = 11.sp, color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldPrimary,
                                    unfocusedBorderColor = GlassBorderGold,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface
                                ),
                                maxLines = 2,
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = {
                                    if (inputMessage.isNotBlank()) {
                                        viewModel.sendStudyWithMeMessage(page, inputMessage)
                                        inputMessage = ""
                                    }
                                })
                            )
                            
                            IconButton(
                                onClick = {
                                    if (inputMessage.isNotBlank()) {
                                        viewModel.sendStudyWithMeMessage(page, inputMessage)
                                        inputMessage = ""
                                    }
                                },
                                modifier = Modifier
                                    .background(GoldPrimary, CircleShape)
                                    .size(36.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Send, contentDescription = "Send", tint = ObsidianDark, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuizSection(
    questions: List<SavedQuestion>,
    score: Int,
    finished: Boolean,
    viewModel: StudyViewModel,
    isDarkMode: Boolean,
    page: Page
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!finished) {
            questions.forEachIndexed { qIdx, question ->
                GlassCard(borderStrokeColor = GlassBorderWhite) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Q${qIdx + 1}: ${question.questionText}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        )

                        val options = listOf(
                            "A" to question.optionA,
                            "B" to question.optionB,
                            "C" to question.optionC,
                            "D" to question.optionD
                        )

                        options.forEach { (key, optText) ->
                            val isSelected = question.userAnswer == key
                            val optionBg = if (isSelected) GoldPrimary.copy(alpha = 0.15f) else GlassPanelLight
                            val optionBorder = if (isSelected) GoldPrimary else GlassBorderWhite

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(optionBg)
                                    .border(1.dp, optionBorder, RoundedCornerShape(8.dp))
                                    .clickable { viewModel.submitQuizAnswer(qIdx, key) }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$key.",
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) GoldPrimary else if (isDarkMode) TextMediumContrast else Color.Gray,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Text(
                                    text = optText,
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface)
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { viewModel.finishQuiz() },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("SUBMIT QUIZ ANSWERS", fontWeight = FontWeight.Bold)
            }
        } else {
            // Adaptive learning scores and weaknesses review
            GlassCard(borderStrokeColor = GoldPrimary) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(8.dp)
                ) {
                    Text("🧠 METRICS & FEEDBACK", fontWeight = FontWeight.Bold, color = GoldPrimary, fontSize = 16.sp)
                    Text(
                        text = "Score: $score / ${questions.size} (${(score * 100 / questions.size)}%)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    )
                    
                    val rating = when {
                        score == questions.size -> "PERFECT! 😊 Understand"
                        score >= questions.size / 2 -> "GOOD! 🤔 Learning"
                        else -> "⚠️ NEEDS REVIEW (😕 Need Help)"
                    }
                    Text(text = rating, color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    
                    Button(
                        onClick = { viewModel.resetQuiz() },
                        colors = ButtonDefaults.buttonColors(containerColor = GlassPanelLight, contentColor = GoldPrimary),
                        border = BorderStroke(1.dp, GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("RETRY QUIZ", fontWeight = FontWeight.Bold)
                    }
                }
            }
            
            // Immediate question explanation & "Explain it simply" triggers
            questions.forEachIndexed { qIdx, question ->
                val correct = question.userAnswer == question.correctOption
                val border = if (correct) Color(0xFF4CAF50) else Color(0xFFF44336)
                var expandedExplanation by remember { mutableStateOf(false) }

                Card(
                    colors = CardDefaults.cardColors(containerColor = if (isDarkMode) ObsidianDark else Color(0xFFFFFDF9)),
                    border = BorderStroke(1.dp, border),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Question ${qIdx + 1}: ${question.questionText}", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        Text(
                            "Your Answer: ${question.userAnswer ?: "Unanswered"} • " + if (correct) "✓ Correct" else "✕ Incorrect",
                            color = border,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Correct Option: ${question.correctOption}",
                            color = Color(0xFF4CAF50),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )

                        TextButton(
                            onClick = { expandedExplanation = !expandedExplanation },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = if (expandedExplanation) "Hide explanation" else "💡 Explain it simply",
                                color = GoldPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (expandedExplanation) {
                            Text(
                                text = "This is because the page discusses critical rules defining this subject context. Studying notes sequentially resolves this term.",
                                style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- SCREEN 4: Manage & Reorder Pages Screen ---

@Composable
fun ManagePagesScreen(
    book: Book,
    pages: List<Page>,
    viewModel: StudyViewModel,
    onBackClick: () -> Unit
) {
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isDarkMode) ObsidianMedium else Color(0xFFFFFDF9))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = GoldPrimary)
                    }
                    Text(
                        text = "MANAGE PAGES",
                        style = MaterialTheme.typography.titleMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold)
                    )
                }

                Button(
                    onClick = { viewModel.autoSortPagesAlphabetically(book.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = GlassPanelLight),
                    border = BorderStroke(1.dp, GoldPrimary),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("SORT NUMERICALLY", fontSize = 10.sp, color = GoldPrimary, fontWeight = FontWeight.Bold)
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (pages.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("No pages added to this textbook.", color = if (isDarkMode) TextMediumContrast else Color.Gray)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(pages) { index, page ->
                    var showRenameDialog by remember { mutableStateOf(false) }
                    var renameText by remember { mutableStateOf(page.title ?: "") }

                    GlassCard(borderStrokeColor = GlassBorderGold.copy(alpha = 0.5f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(GoldPrimary.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                    .border(1.dp, GoldPrimary, RoundedCornerShape(4.dp))
                                    .size(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${page.pageNumber}",
                                    fontWeight = FontWeight.Bold,
                                    color = GoldPrimary
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(45.dp, 60.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(NotebookPaperBg)
                                    .border(1.dp, NotebookPaperLine, RoundedCornerShape(6.dp))
                            ) {
                                if (page.imageUri.isNotEmpty() && File(page.imageUri).exists()) {
                                    AsyncImage(
                                        model = page.imageUri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(imageVector = Icons.AutoMirrored.Filled.Article, contentDescription = null, tint = GoldPrimary, modifier = Modifier.align(Alignment.Center))
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = page.title ?: "Unnamed Page",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val status = viewModel.getPageStudyStatus(page)
                                Text(
                                    text = status,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = when (status) {
                                            "Understand" -> Color(0xFF4CAF50)
                                            "Need Help" -> Color(0xFFF44336)
                                            else -> GoldPrimary
                                        }
                                    )
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.movePageUp(page) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = if (index > 0) GoldPrimary else if (isDarkMode) TextMediumContrast else Color.Gray)
                                }

                                IconButton(
                                    onClick = { viewModel.movePageDown(page) },
                                    enabled = index < pages.size - 1,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = if (index < pages.size - 1) GoldPrimary else if (isDarkMode) TextMediumContrast else Color.Gray)
                                }

                                IconButton(
                                    onClick = { showRenameDialog = true },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Rename Page", tint = GoldPrimary)
                                }

                                IconButton(
                                    onClick = { viewModel.deletePage(page) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete Page", tint = Color(0xFFF44336))
                                }
                            }
                        }
                    }

                    if (showRenameDialog) {
                        AlertDialog(
                            onDismissRequest = { showRenameDialog = false },
                            containerColor = if (isDarkMode) ObsidianMedium else Color.White,
                            title = { Text("✏️ EDIT PAGE LABEL", color = GoldPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) },
                            text = {
                                OutlinedTextField(
                                    value = renameText,
                                    onValueChange = { renameText = it },
                                    label = { Text("Page Label / Title", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = GoldPrimary,
                                        unfocusedBorderColor = GlassBorderGold,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        viewModel.renamePage(page, renameText)
                                        showRenameDialog = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark)
                                ) {
                                    Text("SAVE", fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showRenameDialog = false }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                                    Text("Cancel")
                                }
                            },
                            modifier = Modifier.border(1.dp, GlassBorderGold, RoundedCornerShape(28.dp))
                        )
                    }
                }
            }
        }
    }
}

// --- SCREEN 5: Global Search Screen ---

@Composable
fun GlobalSearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    searchResultsBooks: List<Book>,
    searchResultsPages: List<Page>,
    onBookClick: (Book) -> Unit,
    onPageClick: (Page) -> Unit
) {
    val isDarkMode = MaterialTheme.colorScheme.background == ObsidianDark

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GoldPrimary,
                unfocusedBorderColor = GlassBorderGold,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                focusedLabelColor = GoldPrimary,
                cursorColor = GoldPrimary
            ),
            label = { Text("Search Courses, Topics, Page contents...", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
            leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = GoldPrimary) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Clear", tint = GoldPrimary)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("global_search_input"),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
        )

        HorizontalDivider(color = GlassBorderGold.copy(alpha = 0.3f), thickness = 1.dp)

        if (query.isBlank()) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text("Search Your Library", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Look up complex terms, OCR notes transcriptions, page names or courses.", color = if (isDarkMode) TextMediumContrast else Color.Gray, textAlign = TextAlign.Center)
            }
        } else if (searchResultsBooks.isEmpty() && searchResultsPages.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text("No Matches Found", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Check your spelling or process OCR on notes to index their text layers.", color = if (isDarkMode) TextMediumContrast else Color.Gray, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (searchResultsBooks.isNotEmpty()) {
                    item {
                        Text("TOPICS / BOOKS FOUND (${searchResultsBooks.size})", color = GoldPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    }
                    items(searchResultsBooks) { book ->
                        GlassCard(borderStrokeColor = GlassBorderGold, onClick = { onBookClick(book) }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(imageVector = Icons.Default.Book, tint = GoldPrimary, contentDescription = null)
                                Column {
                                    Text(book.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${book.course} • ${book.completionProgress}% complete", style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                                }
                            }
                        }
                    }
                }

                if (searchResultsPages.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("SCANNED PAGE CONTENTS MATCHES (${searchResultsPages.size})", color = GoldPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    }
                    items(searchResultsPages) { page ->
                        GlassCard(borderStrokeColor = GlassBorderWhite, onClick = { onPageClick(page) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(imageVector = Icons.AutoMirrored.Filled.Article, tint = GoldPrimary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Page ${page.pageNumber}: ${page.title ?: "Unnamed Page"}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                }
                                
                                page.ocrText?.let { ocr ->
                                    val matchSnippet = remember(ocr, query) {
                                        val idx = ocr.lowercase().indexOf(query.lowercase())
                                        if (idx != -1) {
                                            val start = (idx - 30).coerceAtLeast(0)
                                            val end = (idx + query.length + 50).coerceAtMost(ocr.length)
                                            "..." + ocr.substring(start, end).replace("\n", " ").trim() + "..."
                                        } else {
                                            ocr.take(60).replace("\n", " ") + "..."
                                        }
                                    }
                                    Text(
                                        text = matchSnippet,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, color = if (isDarkMode) TextMediumContrast else Color.Gray)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- Dynamic Helper Composables ---

@Composable
fun InteractiveActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkMode = MaterialTheme.colorScheme.background == ObsidianDark
    val containerColor = if (active) GoldPrimary.copy(alpha = 0.2f) else GlassPanelLight
    val borderColor = if (active) GoldPrimary else GlassBorderGold.copy(alpha = 0.6f)
    val contentColor = if (active) GoldPrimary else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp
                )
            )
        }
    }
}

@Composable
fun ReaderBottomNavigation(
    currentPageIndex: Int,
    totalPages: Int,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
    onManagePagesClick: () -> Unit,
    onAddPagesClick: () -> Unit
) {
    val isDarkMode = MaterialTheme.colorScheme.background == ObsidianDark
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                drawLine(
                    color = GlassBorderGold.copy(alpha = 0.3f),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onPrevClick,
            enabled = currentPageIndex > 0,
            modifier = Modifier.background(GlassPanelLight, RoundedCornerShape(8.dp))
        ) {
            Icon(imageVector = Icons.Default.KeyboardArrowLeft, contentDescription = "Prev", tint = if (currentPageIndex > 0) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onManagePagesClick,
                colors = ButtonDefaults.buttonColors(containerColor = GlassPanelLight),
                border = BorderStroke(1.dp, GlassBorderGold),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(imageVector = Icons.Default.Edit, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("EDIT PAGES", style = MaterialTheme.typography.labelMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
            }

            IconButton(
                onClick = onAddPagesClick,
                modifier = Modifier
                    .background(GoldPrimary, RoundedCornerShape(8.dp))
                    .size(40.dp)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Upload Pages", tint = ObsidianDark)
            }
        }

        IconButton(
            onClick = onNextClick,
            enabled = currentPageIndex < totalPages - 1,
            modifier = Modifier.background(GlassPanelLight, RoundedCornerShape(8.dp))
        ) {
            Icon(imageVector = Icons.Default.KeyboardArrowRight, contentDescription = "Next", tint = if (currentPageIndex < totalPages - 1) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun AiLoadingIndicator(message: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = GoldPrimary)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(
                color = GoldPrimary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        )
    }
}
