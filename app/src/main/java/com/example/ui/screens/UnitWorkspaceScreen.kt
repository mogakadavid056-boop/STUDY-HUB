package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MediaResource
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.AssessmentEntity
import com.example.data.academic.StudyDocumentEntity
import com.example.data.academic.UnitTopicEntity
import com.example.data.config.AiConfig
import com.example.ui.components.*
import com.example.ui.theme.StatusMasteredGreen
import com.example.ui.theme.StatusNeedsHelpRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnitWorkspaceScreen(
    unit: AcademicUnitEntity?,
    topics: List<UnitTopicEntity>,
    documents: List<StudyDocumentEntity>,
    assessments: List<AssessmentEntity>,
    mediaResources: List<MediaResource>,
    isImporting: Boolean,
    onBack: () -> Unit,
    onOpenDocument: (Long) -> Unit,
    onAddTopic: (parentTopicId: Long?, title: String, notes: String) -> Unit,
    onToggleTopicCompleted: (UnitTopicEntity) -> Unit,
    onUpdateTopicMastery: (UnitTopicEntity, String) -> Unit,
    onDeleteTopic: (UnitTopicEntity) -> Unit,
    onImportPdf: (Uri, title: String, docType: String, authority: String) -> Unit,
    onImportScannedImages: (List<Uri>, title: String, docType: String, authority: String) -> Unit,
    onImportTextNote: (title: String, body: String, docType: String, authority: String) -> Unit,
    onDeleteDocument: (StudyDocumentEntity) -> Unit,
    onLaunchAssessment: (AssessmentEntity) -> Unit,
    onGenerateAssessment: (kind: String, count: Int, durationMin: Int, difficulty: String) -> Unit,
    onOpenLegacyBook: (Int) -> Unit,
    onAskTutorAboutUnit: (Long) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }
    var showAddTopicDialog by remember { mutableStateOf(false) }
    var parentTopicIdForNewSubtopic by remember { mutableStateOf<Long?>(null) }
    var showAddMaterialDialog by remember { mutableStateOf(false) }
    var showQuickAssessmentDialog by remember { mutableStateOf(false) }

    if (unit == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val topLevelTopics = remember(topics) { topics.filter { it.parentTopicId == null } }
    val subtopicsByParent = remember(topics) {
        topics.filter { it.parentTopicId != null }.groupBy { it.parentTopicId!! }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to My Units"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = unit.unitCode,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = unit.officialTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onAskTutorAboutUnit(unit.id) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("unit_ask_tutor_button")
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = "Ask AI Tutor")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Outline") }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Materials (${documents.size})") }
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("CATs (${assessments.size})") }
                )
                Tab(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    text = { Text("Media") }
                )
            }

            if (isImporting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            when (activeTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            AcademicCard(highlightBorder = unit.isOfficialVerified) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AuthorityBadge(
                                            if (unit.isOfficialVerified) AiConfig.SourceAuthority.UNIVERSITY_OFFICIAL
                                            else AiConfig.SourceAuthority.LECTURER_OFFICIAL
                                        )
                                        Text(
                                            text = "${unit.progressPercent}% Mastery",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (unit.lecturerName.isNotBlank()) {
                                        Text(
                                            text = "Lecturer: ${unit.lecturerName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (unit.description.isNotBlank()) {
                                        Text(
                                            text = unit.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (unit.learningOutcomes.isNotBlank()) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Text(
                                            text = "Learning Outcomes",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = unit.learningOutcomes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            SectionHeaderRow(
                                title = "Topics & Subtopics (${topLevelTopics.size})",
                                actionText = "+ Add Topic",
                                onActionClick = {
                                    parentTopicIdForNewSubtopic = null
                                    showAddTopicDialog = true
                                }
                            )
                        }

                        if (topLevelTopics.isEmpty()) {
                            item {
                                EmptyAcademicState(
                                    icon = Icons.AutoMirrored.Filled.ListAlt,
                                    title = "No syllabus topics yet",
                                    subtitle = "Add topics and subtopics from your lecturer's course outline to track unit mastery accurately.",
                                    actionLabel = "Add First Topic",
                                    onAction = {
                                        parentTopicIdForNewSubtopic = null
                                        showAddTopicDialog = true
                                    }
                                )
                            }
                        } else {
                            items(topLevelTopics, key = { it.id }) { topic ->
                                val subtopics = subtopicsByParent[topic.id].orEmpty()
                                AcademicCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = topic.isCompleted,
                                            onCheckedChange = { onToggleTopicCompleted(topic) }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${topic.sequenceOrder}. ${topic.title}",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (topic.officialOutlineNotes.isNotBlank()) {
                                                Text(
                                                    text = topic.officialOutlineNotes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(onClick = {
                                            parentTopicIdForNewSubtopic = topic.id
                                            showAddTopicDialog = true
                                        }) {
                                            Icon(Icons.Default.AddCircleOutline, contentDescription = "Add subtopic")
                                        }
                                        IconButton(onClick = { onDeleteTopic(topic) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete topic")
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(start = 12.dp, top = 6.dp)
                                    ) {
                                        listOf("LEARNING", "NEEDS_HELP", "MASTERED").forEach { status ->
                                            FilterChip(
                                                selected = topic.masteryStatus == status,
                                                onClick = { onUpdateTopicMastery(topic, status) },
                                                label = {
                                                    Text(
                                                        when (status) {
                                                            "NEEDS_HELP" -> "Needs Help"
                                                            "MASTERED" -> "Mastered"
                                                            else -> "Learning"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    if (subtopics.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        subtopics.forEach { sub ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 24.dp, top = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = sub.isCompleted,
                                                    onCheckedChange = { onToggleTopicCompleted(sub) }
                                                )
                                                Text(
                                                    text = sub.title,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            SectionHeaderRow(
                                title = "Lecturer Notes & Study Files",
                                actionText = "+ Import",
                                onActionClick = { showAddMaterialDialog = true }
                            )
                        }

                        if (documents.isEmpty()) {
                            item {
                                EmptyAcademicState(
                                    icon = Icons.Default.Description,
                                    title = "No unit materials imported yet",
                                    subtitle = "Import lecturer PDFs, PowerPoint/handout scans, past papers, or your personal field notes.",
                                    actionLabel = "Import Material",
                                    onAction = { showAddMaterialDialog = true }
                                )
                            }
                        } else {
                            items(documents, key = { it.id }) { doc ->
                                AcademicCard(
                                    onClick = { onOpenDocument(doc.id) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                AuthorityBadge(doc.sourceAuthority)
                                                Text(
                                                    text = doc.documentType.replace("_", " "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = doc.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${doc.pageCount.coerceAtLeast(1)} page(s) · OCR: ${doc.ocrStatus}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onDeleteDocument(doc) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete document")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            SectionHeaderRow(
                                title = "CATs, Exams & Practicals",
                                actionText = "+ Practice CAT",
                                onActionClick = { showQuickAssessmentDialog = true }
                            )
                        }

                        if (assessments.isEmpty()) {
                            item {
                                EmptyAcademicState(
                                    icon = Icons.Default.Quiz,
                                    title = "No CATs or practice exams created yet",
                                    subtitle = "Generate a syllabus-grounded CAT simulation from your lecturer materials.",
                                    actionLabel = "Generate Practice CAT",
                                    onAction = { showQuickAssessmentDialog = true }
                                )
                            }
                        } else {
                            items(assessments, key = { it.id }) { assessment ->
                                AcademicCard(onClick = { onLaunchAssessment(assessment) }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = assessment.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${assessment.assessmentKind.replace("_", " ")} · ${assessment.durationMinutes} min · ${assessment.totalMarks} marks",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(onClick = { onLaunchAssessment(assessment) }) {
                                            Text("Start")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (unit.legacyBookId != null) {
                            item {
                                AcademicCard(highlightBorder = true) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Classic Multimedia & Animation Workspace",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Open linked audio playlists, video lectures, and animation simulations.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(onClick = { onOpenLegacyBook(unit.legacyBookId) }) {
                                            Text("Open")
                                        }
                                    }
                                }
                            }
                        }

                        if (mediaResources.isEmpty()) {
                            item {
                                EmptyAcademicState(
                                    icon = Icons.Default.VideoLibrary,
                                    title = "No audio or video lectures linked",
                                    subtitle = "Link audio lectures, field videos, or open the classic multimedia studio to attach resources."
                                )
                            }
                        } else {
                            items(mediaResources, key = { it.id }) { res ->
                                AcademicCard {
                                    Text(
                                        text = "${res.type} · ${res.title}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = res.description,
                                        style = MaterialTheme.typography.bodySmall,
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

    if (showAddTopicDialog) {
        var topicTitle by remember { mutableStateOf("") }
        var topicNotes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTopicDialog = false },
            title = {
                Text(
                    if (parentTopicIdForNewSubtopic == null) "Add Syllabus Topic" else "Add Subtopic",
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = topicTitle,
                        onValueChange = { topicTitle = it },
                        label = { Text("Topic Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = topicNotes,
                        onValueChange = { topicNotes = it },
                        label = { Text("Official Outline Notes (Optional)") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (topicTitle.isNotBlank()) {
                        onAddTopic(parentTopicIdForNewSubtopic, topicTitle, topicNotes)
                        showAddTopicDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTopicDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddMaterialDialog) {
        ImportMaterialDialog(
            onDismiss = { showAddMaterialDialog = false },
            onImportPdf = { uri, title, docType, auth ->
                onImportPdf(uri, title, docType, auth)
                showAddMaterialDialog = false
            },
            onImportImages = { uris, title, docType, auth ->
                onImportScannedImages(uris, title, docType, auth)
                showAddMaterialDialog = false
            },
            onImportText = { title, body, docType, auth ->
                onImportTextNote(title, body, docType, auth)
                showAddMaterialDialog = false
            }
        )
    }

    if (showQuickAssessmentDialog) {
        var difficulty by remember { mutableStateOf("Medium") }
        AlertDialog(
            onDismissRequest = { showQuickAssessmentDialog = false },
            title = { Text("Generate Unit CAT Practice", color = MaterialTheme.colorScheme.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Questions are grounded strictly in ${unit.unitCode}'s imported lecturer notes and syllabus.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Easy", "Medium", "Exam Hard").forEach { d ->
                            FilterChip(
                                selected = difficulty == d,
                                onClick = { difficulty = d },
                                label = { Text(d) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onGenerateAssessment("CAT_SIMULATION", 5, 25, difficulty)
                    showQuickAssessmentDialog = false
                    Toast.makeText(context, "Generating CAT simulation...", Toast.LENGTH_SHORT).show()
                }) { Text("Generate 5 Questions") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickAssessmentDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ImportMaterialDialog(
    onDismiss: () -> Unit,
    onImportPdf: (Uri, title: String, docType: String, authority: String) -> Unit,
    onImportImages: (List<Uri>, title: String, docType: String, authority: String) -> Unit,
    onImportText: (title: String, body: String, docType: String, authority: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var docType by remember { mutableStateOf("LECTURE_NOTES") }
    var authority by remember { mutableStateOf(AiConfig.SourceAuthority.LECTURER_OFFICIAL) }
    var noteBody by remember { mutableStateOf("") }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onImportPdf(uri, title, docType, authority)
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportImages(uris, title, docType, authority)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Learning Material", color = MaterialTheme.colorScheme.primary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Document Title (Optional for PDFs)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Source Authority", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = authority == AiConfig.SourceAuthority.LECTURER_OFFICIAL,
                        onClick = { authority = AiConfig.SourceAuthority.LECTURER_OFFICIAL },
                        label = { Text("Lecturer") }
                    )
                    FilterChip(
                        selected = authority == AiConfig.SourceAuthority.STUDENT_PERSONAL,
                        onClick = { authority = AiConfig.SourceAuthority.STUDENT_PERSONAL },
                        label = { Text("Personal") }
                    )
                }
                Text("Document Category", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LECTURE_NOTES" to "Notes", "PAST_PAPER" to "Past Paper", "PRACTICAL_GUIDE" to "Practical").forEach { (k, label) ->
                        FilterChip(
                            selected = docType == k,
                            onClick = { docType = k },
                            label = { Text(label) }
                        )
                    }
                }
                HorizontalDivider()
                OutlinedButton(
                    onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pick Lecturer PDF File")
                }
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import Notebook Photos (Photo Picker)")
                }
                HorizontalDivider()
                OutlinedTextField(
                    value = noteBody,
                    onValueChange = { noteBody = it },
                    label = { Text("Or Paste / Type Text Notes Here") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = noteBody.isNotBlank(),
                onClick = { onImportText(title, noteBody, docType, authority) }
            ) {
                Text("Save Text Note")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
