package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.DocumentPageEntity
import com.example.data.academic.StudyDocumentEntity
import com.example.data.config.AiConfig
import com.example.ui.components.AuthorityBadge
import com.example.ui.theme.*
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentReaderScreen(
    document: StudyDocumentEntity?,
    pages: List<DocumentPageEntity>,
    unit: AcademicUnitEntity?,
    isOcrRunning: Boolean,
    isAiLoading: Boolean,
    aiExplanation: String?,
    onBack: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onRunOcr: (DocumentPageEntity) -> Unit,
    onSaveNotesAndStatus: (DocumentPageEntity, notes: String, status: String, bookmarked: Boolean) -> Unit,
    onExplainPage: (DocumentPageEntity) -> Unit
) {
    if (document == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    var currentIndex by remember(document.id) {
        mutableIntStateOf((document.lastOpenedPage - 1).coerceIn(0, (pages.size - 1).coerceAtLeast(0)))
    }
    LaunchedEffect(pages.size) {
        if (currentIndex >= pages.size && pages.isNotEmpty()) {
            currentIndex = pages.lastIndex
        }
    }

    val currentPage = pages.getOrNull(currentIndex)
    var showNotesSheet by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = document.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AuthorityBadge(document.sourceAuthority)
                            Text(
                                text = if (pages.isEmpty()) "Document" else "Page ${currentIndex + 1} / ${pages.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (currentPage != null) {
                        IconButton(
                            onClick = {
                                onSaveNotesAndStatus(
                                    currentPage,
                                    currentPage.personalNotes.orEmpty(),
                                    currentPage.studyStatus,
                                    !currentPage.isBookmarked
                                )
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (currentPage.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Bookmark page",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        enabled = currentIndex > 0,
                        onClick = {
                            currentIndex--
                            onPageChanged(currentIndex + 1)
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous page")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showNotesSheet = true },
                            enabled = currentPage != null,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Notes")
                        }

                        Button(
                            onClick = {
                                if (currentPage != null) {
                                    onExplainPage(currentPage)
                                    showAiSheet = true
                                }
                            },
                            enabled = currentPage != null,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("reader_explain_ai_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Explain")
                        }
                    }

                    IconButton(
                        enabled = currentIndex < pages.lastIndex,
                        onClick = {
                            currentIndex++
                            onPageChanged(currentIndex + 1)
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next page")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (currentPage == null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NotebookPaperCard,
                    border = BorderStroke(1.dp, NotebookPaperLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = document.extractedFullText ?: "No pages rendered for this document.",
                        color = InkDark,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                // Study status selector strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        "LEARNING" to "Learning",
                        "NEEDS_HELP" to "Needs Help",
                        "UNDERSTAND" to "Understood"
                    ).forEach { (statusKey, label) ->
                        FilterChip(
                            selected = currentPage.studyStatus == statusKey,
                            onClick = {
                                onSaveNotesAndStatus(
                                    currentPage,
                                    currentPage.personalNotes.orEmpty(),
                                    statusKey,
                                    currentPage.isBookmarked
                                )
                            },
                            label = { Text(label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }

                // Immediate, crisp light document surface
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NotebookPaperCard,
                    border = BorderStroke(1.dp, NotebookPaperLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val imageFile = currentPage.imagePath?.let { File(it) }?.takeIf { it.exists() }
                        if (imageFile != null) {
                            AsyncImage(
                                model = imageFile,
                                contentDescription = "Document Page ${currentPage.pageNumber}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }

                        if (!currentPage.extractedText.isNullOrBlank()) {
                            Text(
                                text = currentPage.extractedText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = InkDark
                            )
                        } else if (imageFile != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Page image loaded immediately. Extract searchable text in background when ready.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkMuted,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    enabled = !isOcrRunning,
                                    onClick = { onRunOcr(currentPage) }
                                ) {
                                    Text(if (isOcrRunning) "Reading..." else "Run OCR", color = GoldDark)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotesSheet && currentPage != null) {
        var noteDraft by remember(currentPage.id) { mutableStateOf(currentPage.personalNotes.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showNotesSheet = false },
            title = { Text("Personal Study Notes · Page ${currentPage.pageNumber}") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("Key formulas, lecturer emphasis, exam cues") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveNotesAndStatus(currentPage, noteDraft, currentPage.studyStatus, currentPage.isBookmarked)
                    showNotesSheet = false
                }) { Text("Save Notes") }
            },
            dismissButton = {
                TextButton(onClick = { showNotesSheet = false }) { Text("Close") }
            }
        )
    }

    if (showAiSheet) {
        AlertDialog(
            onDismissRequest = { showAiSheet = false },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AuthorityBadge(AiConfig.SourceAuthority.AI_SUPPLEMENTARY)
                    Text(
                        text = "AI Study Explanation${unit?.let { " · ${it.unitCode}" } ?: ""}",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (isAiLoading) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text("Analyzing page against unit syllabus...", style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        Text(
                            text = aiExplanation ?: "Preparing explanation...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAiSheet = false }) { Text("Done") }
            }
        )
    }
}
