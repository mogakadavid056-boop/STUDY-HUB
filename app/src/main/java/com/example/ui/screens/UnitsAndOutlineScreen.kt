package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.SemesterEntity
import com.example.data.config.AcademicUserConfig
import com.example.data.syllabus.CourseOutlineParser
import com.example.ui.components.*

@Composable
fun UnitsAndOutlineScreen(
    config: AcademicUserConfig,
    currentSemester: SemesterEntity?,
    semesterUnits: List<AcademicUnitEntity>,
    allUnits: List<AcademicUnitEntity>,
    onOpenPeriodSelector: () -> Unit,
    onOpenUnit: (Long) -> Unit,
    onAddManualUnit: (AcademicUnitEntity) -> Unit,
    onImportCourseOutline: (
        semesterId: Long,
        rawText: String,
        fallbackCode: String,
        fallbackTitle: String,
        fallbackLecturer: String
    ) -> Unit,
    onDeleteUnit: (AcademicUnitEntity) -> Unit
) {
    val context = LocalContext.current
    var showAllSemesters by remember { mutableStateOf(false) }
    var showAddUnitDialog by remember { mutableStateOf(false) }
    var showImportOutlineDialog by remember { mutableStateOf(false) }

    val displayedUnits = if (showAllSemesters) allUnits else semesterUnits

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showImportOutlineDialog = true },
                icon = { Icon(Icons.Default.UploadFile, contentDescription = "Import Course Outline") },
                text = { Text("Import Outline") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_import_outline")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("my_units_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Registered Units",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${config.programmeShortName} · Year ${config.activeYearNumber}, Sem ${config.activeSemesterNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenPeriodSelector,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("units_switch_period_button")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Period")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !showAllSemesters,
                        onClick = { showAllSemesters = false },
                        label = { Text("Current Sem (${semesterUnits.size})") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                    FilterChip(
                        selected = showAllSemesters,
                        onClick = { showAllSemesters = true },
                        label = { Text("All Years (${allUnits.size})") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { showAddUnitDialog = true },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("add_manual_unit_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Manual")
                    }
                }
            }

            if (displayedUnits.isEmpty()) {
                item {
                    EmptyAcademicState(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = "No university units added yet",
                        subtitle = "Import an official lecturer course outline or add your registered BSc Geography unit code and title manually.",
                        actionLabel = "Add Unit Manually",
                        actionTestTag = "empty_add_unit_button",
                        onAction = { showAddUnitDialog = true }
                    )
                }
            } else {
                items(displayedUnits, key = { it.id }) { unit ->
                    AcademicCard(
                        onClick = { onOpenUnit(unit.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("unit_item_${unit.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = unit.unitCode,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (unit.isOfficialVerified) {
                                        AuthorityBadge("UNIVERSITY_OFFICIAL")
                                    }
                                }
                                Text(
                                    text = unit.officialTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildList {
                                    if (unit.lecturerName.isNotBlank()) add("Lecturer: ${unit.lecturerName}")
                                    unit.creditHours?.let { add("$it CFs") }
                                }.joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteUnit(unit) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete ${unit.unitCode}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Syllabus Mastery: ${unit.progressPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open ${unit.unitCode}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { unit.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }

    if (showAddUnitDialog && currentSemester != null) {
        AddManualUnitDialog(
            semesterId = currentSemester.id,
            onDismiss = { showAddUnitDialog = false },
            onSave = { unit ->
                onAddManualUnit(unit)
                showAddUnitDialog = false
            }
        )
    }

    if (showImportOutlineDialog && currentSemester != null) {
        ImportCourseOutlineDialog(
            onDismiss = { showImportOutlineDialog = false },
            onImport = { rawText, code, title, lecturer ->
                if (rawText.isBlank()) {
                    Toast.makeText(context, "Paste or load course outline text first.", Toast.LENGTH_SHORT).show()
                } else {
                    onImportCourseOutline(currentSemester.id, rawText, code, title, lecturer)
                    showImportOutlineDialog = false
                }
            }
        )
    }
}

@Composable
private fun AddManualUnitDialog(
    semesterId: Long,
    onDismiss: () -> Unit,
    onSave: (AcademicUnitEntity) -> Unit
) {
    val context = LocalContext.current
    var unitCode by remember { mutableStateOf("") }
    var officialTitle by remember { mutableStateOf("") }
    var lecturerName by remember { mutableStateOf("") }
    var creditHoursText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var outcomes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Add Registered Unit", color = MaterialTheme.colorScheme.primary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = unitCode,
                    onValueChange = { unitCode = it.uppercase() },
                    label = { Text("Official Unit Code (as registered)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_unit_code_input")
                )
                OutlinedTextField(
                    value = officialTitle,
                    onValueChange = { officialTitle = it },
                    label = { Text("Official Unit Title") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_unit_title_input")
                )
                OutlinedTextField(
                    value = lecturerName,
                    onValueChange = { lecturerName = it },
                    label = { Text("Lecturer Name (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = creditHoursText,
                    onValueChange = { creditHoursText = it },
                    label = { Text("Credit Hours / CFs (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Official Description (Optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = outcomes,
                    onValueChange = { outcomes = it },
                    label = { Text("Learning Outcomes (Optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (unitCode.isBlank() || officialTitle.isBlank()) {
                        Toast.makeText(context, "Enter both Unit Code and Official Title.", Toast.LENGTH_SHORT).show()
                    } else {
                        onSave(
                            AcademicUnitEntity(
                                semesterId = semesterId,
                                unitCode = unitCode.trim(),
                                officialTitle = officialTitle.trim(),
                                lecturerName = lecturerName.trim(),
                                creditHours = creditHoursText.toDoubleOrNull(),
                                description = description.trim(),
                                learningOutcomes = outcomes.trim(),
                                isOfficialVerified = false
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_manual_unit_confirm")
            ) {
                Text("Save Unit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ImportCourseOutlineDialog(
    onDismiss: () -> Unit,
    onImport: (rawText: String, code: String, title: String, lecturer: String) -> Unit
) {
    val context = LocalContext.current
    var rawText by remember { mutableStateOf("") }
    var fallbackCode by remember { mutableStateOf("") }
    var fallbackTitle by remember { mutableStateOf("") }
    var fallbackLecturer by remember { mutableStateOf("") }

    val parsedPreview = remember(rawText) {
        if (rawText.isBlank()) null else CourseOutlineParser.parse(rawText)
    }

    val textFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val loaded = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!loaded.isNullOrBlank()) {
                    rawText = loaded
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Could not read file: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Import Official Course Outline", color = MaterialTheme.colorScheme.primary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Paste your lecturer's official syllabus/course outline or load a .txt/.md syllabus file. Topics and unit metadata will be extracted strictly from your text.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { textFilePicker.launch(arrayOf("text/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Load Text Outline File")
                }
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Paste Official Course Outline") },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("outline_paste_input")
                )
                if (parsedPreview != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Detected from Outline",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Code: ${parsedPreview.unitCode.ifBlank { "(enter below)" }} · Topics: ${parsedPreview.topics.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (parsedPreview.officialTitle.isNotBlank()) {
                                Text(
                                    text = "Title: ${parsedPreview.officialTitle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (parsedPreview.lecturerName.isNotBlank()) {
                                Text(
                                    text = "Lecturer: ${parsedPreview.lecturerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (parsedPreview?.unitCode.isNullOrBlank()) {
                    OutlinedTextField(
                        value = fallbackCode,
                        onValueChange = { fallbackCode = it.uppercase() },
                        label = { Text("Unit Code (if not detected)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (parsedPreview?.officialTitle.isNullOrBlank()) {
                    OutlinedTextField(
                        value = fallbackTitle,
                        onValueChange = { fallbackTitle = it },
                        label = { Text("Official Unit Title (if not detected)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (parsedPreview?.lecturerName.isNullOrBlank()) {
                    OutlinedTextField(
                        value = fallbackLecturer,
                        onValueChange = { fallbackLecturer = it },
                        label = { Text("Lecturer Name (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(rawText, fallbackCode, fallbackTitle, fallbackLecturer) },
                modifier = Modifier.testTag("confirm_import_outline_button")
            ) {
                Text("Import Unit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
