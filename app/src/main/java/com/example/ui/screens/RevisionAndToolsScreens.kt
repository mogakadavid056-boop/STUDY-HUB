package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.academic.*
import com.example.ui.components.AcademicCard
import com.example.ui.components.AuthorityBadge
import com.example.ui.components.EmptyAcademicState
import com.example.ui.components.StatMetricTile
import com.example.ui.viewmodel.StudyStreakSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevisionHubScreen(
    units: List<AcademicUnitEntity>,
    dueCards: List<RevisionCardEntity>,
    mistakeCards: List<RevisionCardEntity>,
    allCards: List<RevisionCardEntity>,
    onBack: () -> Unit,
    onReviewCard: (RevisionCardEntity, quality: Int) -> Unit,
    onAddCard: (unitId: Long, front: String, back: String) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var revealedCardId by remember { mutableStateOf<Long?>(null) }
    var showAddCardDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Revision & Mistake Notebook") },
                actions = {
                    IconButton(
                        enabled = units.isNotEmpty(),
                        onClick = { showAddCardDialog = true }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Flashcard")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Due (${dueCards.size})") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Mistakes (${mistakeCards.size})") })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("All (${allCards.size})") })
            }

            val list = when (activeTab) {
                0 -> dueCards
                1 -> mistakeCards
                else -> allCards
            }

            if (list.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    EmptyAcademicState(
                        icon = Icons.Default.Style,
                        title = if (activeTab == 0) "No revision cards due right now" else "No cards recorded yet",
                        subtitle = "Mark difficult document pages as 'Needs Help', miss CAT questions, or add flashcards manually to build your SM-2 review deck.",
                        actionLabel = if (units.isNotEmpty()) "Create Flashcard" else null,
                        onAction = if (units.isNotEmpty()) ({ showAddCardDialog = true }) else null
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(list, key = { it.id }) { card ->
                        val isRevealed = revealedCardId == card.id
                        AcademicCard(
                            highlightBorder = card.mistakeCount > 0,
                            onClick = { revealedCardId = if (isRevealed) null else card.id }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    AuthorityBadge(card.sourceAuthority)
                                    Text(
                                        text = "${card.cardType.replace("_", " ")} · Interval ${card.intervalDays}d",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = card.frontPrompt,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (isRevealed) {
                                    HorizontalDivider()
                                    Text(
                                        text = card.backAnswer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(1 to "Again", 3 to "Hard", 4 to "Good", 5 to "Easy").forEach { (q, label) ->
                                            OutlinedButton(
                                                onClick = {
                                                    onReviewCard(card, q)
                                                    revealedCardId = null
                                                },
                                                modifier = Modifier.weight(1f),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                                            ) {
                                                Text(label, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Tap to reveal answer & rate recall",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCardDialog && units.isNotEmpty()) {
        var unitId by remember { mutableStateOf(units.first().id) }
        var front by remember { mutableStateOf("") }
        var back by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCardDialog = false },
            title = { Text("New Revision Flashcard") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = front, onValueChange = { front = it }, label = { Text("Prompt / Question") })
                    OutlinedTextField(value = back, onValueChange = { back = it }, label = { Text("Answer / Definition") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (front.isNotBlank() && back.isNotBlank()) {
                        onAddCard(unitId, front, back)
                        showAddCardDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddCardDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcademicLibraryScreen(
    query: String,
    documents: List<StudyDocumentEntity>,
    unitsById: Map<Long, AcademicUnitEntity>,
    onQueryChange: (String) -> Unit,
    onOpenDocument: (Long) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Academic Library") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Search lecture notes, outlines, OCR text...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (documents.isEmpty()) {
                EmptyAcademicState(
                    icon = Icons.Default.FolderOpen,
                    title = "No matching documents",
                    subtitle = "Import PDFs, official outlines, or scanned notes inside any unit to search them offline."
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(documents, key = { it.id }) { doc ->
                        val unit = unitsById[doc.unitId]
                        AcademicCard(onClick = { onOpenDocument(doc.id) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AuthorityBadge(doc.sourceAuthority)
                                        unit?.let {
                                            Text(it.unitCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Text(
                                        text = doc.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${doc.pageCount.coerceAtLeast(1)} pages · ${doc.documentType.replace("_", " ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = "Open")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetablePlannerScreen(
    units: List<AcademicUnitEntity>,
    goals: List<StudyGoalEntity>,
    onAddGoal: (unitId: Long?, title: String, desc: String, type: String, dueMs: Long?) -> Unit,
    onToggleGoal: (StudyGoalEntity) -> Unit,
    onDeleteGoal: (StudyGoalEntity) -> Unit,
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Timetable & Study Planner") },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Study Goal")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (goals.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyAcademicState(
                    icon = Icons.Default.CalendarMonth,
                    title = "No study goals or timetable blocks yet",
                    subtitle = "Add your CAT deadlines, daily reading goals, or weekly Pwani lecture slots.",
                    actionLabel = "Add Study Goal",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(goals, key = { it.id }) { goal ->
                    AcademicCard(onClick = { onToggleGoal(goal) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = goal.isCompleted, onCheckedChange = { onToggleGoal(goal) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = goal.goalType.replace("_", " ") +
                                        (goal.dueAtEpochMs?.let {
                                            " · " + SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(it))
                                        } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteGoal(goal) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete goal")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("DAILY_TARGET") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Study Goal or Deadline") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (e.g. Revise GIS Projections)") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Notes / Timetable Slot") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DAILY_TARGET" to "Task", "CAT_DEADLINE" to "CAT", "TIMETABLE_BLOCK" to "Class").forEach { (k, label) ->
                            FilterChip(selected = type == k, onClick = { type = k }, label = { Text(label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onAddGoal(units.firstOrNull()?.id, title, desc, type, null)
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressAnalyticsScreen(
    units: List<AcademicUnitEntity>,
    sessions: List<StudySessionEntity>,
    attempts: List<AssessmentAttemptEntity>,
    streakSummary: StudyStreakSummary,
    onBack: () -> Unit
) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    val totalMinutesAllTime = (sessions.sumOf { it.durationSeconds } / 60L).toInt()
    val avgScore = remember(attempts) {
        val valid = attempts.filter { it.maxMarks > 0 && it.awardedMarks != null }
        if (valid.isEmpty()) null else valid.map { ((it.awardedMarks ?: 0f) / it.maxMarks) * 100f }.average().toInt()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Academic Progress") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatMetricTile("Total Study", "${totalMinutesAllTime}m", Icons.Default.Timer, Modifier.weight(1f))
                    StatMetricTile("Streak", "${streakSummary.streakDays}d", Icons.Default.LocalFireDepartment, Modifier.weight(1f))
                    StatMetricTile("Avg CAT/Exam", avgScore?.let { "$it%" } ?: "—", Icons.Default.Grade, Modifier.weight(1f))
                }
            }

            if (units.isEmpty()) {
                item {
                    EmptyAcademicState(
                        icon = Icons.Default.BarChart,
                        title = "No unit analytics yet",
                        subtitle = "Analytics reflect your actual completed topics, study timer sessions, and marked CAT attempts."
                    )
                }
            } else {
                item {
                    AcademicCard {
                        Text(
                            text = "Unit Syllabus Completion",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        units.forEach { unit ->
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${unit.unitCode} · ${unit.officialTitle}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("${unit.progressPercent}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
                                    drawRoundRect(
                                        color = trackColor,
                                        cornerRadius = CornerRadius(8f, 8f),
                                        size = size
                                    )
                                    val fillW = (size.width * (unit.progressPercent / 100f)).coerceIn(0f, size.width)
                                    if (fillW > 0f) {
                                        drawRoundRect(
                                            color = barColor,
                                            topLeft = Offset.Zero,
                                            size = Size(fillW, size.height),
                                            cornerRadius = CornerRadius(8f, 8f)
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
}
