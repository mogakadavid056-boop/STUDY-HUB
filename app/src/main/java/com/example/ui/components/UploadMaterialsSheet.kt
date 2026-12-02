package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.AcademicYearEntity
import com.example.data.academic.SemesterEntity
import com.example.data.config.AiConfig
import com.example.media.YouTubeUrlParser
import com.example.ui.theme.StatusMasteredGreen
import com.example.ui.theme.StatusNeedsHelpRed
import com.example.ui.viewmodel.DocumentImportJobState
import com.example.ui.viewmodel.ImportJobStatus

/**
 * Simple centralized multi-format Upload Materials dialog reachable from Home and My Units:
 * Step 1: Select Unit & Period
 * Step 2: Pick Material Type & Authority (Lecturer vs Personal)
 * Step 3: Pick PDF / DOCX / PPTX / TXT / Images or add YouTube / Audio / Video
 * Shows per-file status with duplicate warnings & Retry support on failure.
 */
@Composable
fun CentralizedUploadDialog(
    units: List<AcademicUnitEntity>,
    defaultUnitId: Long?,
    importJobs: List<DocumentImportJobState>,
    onDismiss: () -> Unit,
    onOpenPeriodSelector: () -> Unit,
    onNavigateCreateUnit: () -> Unit,
    onUploadDocumentsBatch: (unitId: Long, uris: List<Uri>, docType: String, authority: String, lecturer: String) -> Unit,
    onUploadImages: (unitId: Long, uris: List<Uri>, title: String, docType: String, authority: String, lecturer: String) -> Unit,
    onAddMediaLink: (unitId: Long, title: String, desc: String, type: String, urlOrNull: String?, fileUri: Uri?) -> Unit,
    onRetryJob: (String) -> Unit,
    onClearCompletedJobs: () -> Unit
) {
    val context = LocalContext.current
    var selectedUnitId by remember(units, defaultUnitId) {
        mutableStateOf(defaultUnitId ?: units.firstOrNull()?.id)
    }
    var authority by remember { mutableStateOf(AiConfig.SourceAuthority.LECTURER_OFFICIAL) }
    var docType by remember { mutableStateOf("LECTURE_NOTES") }
    var uploadMode by remember { mutableStateOf("DOCS") } // DOCS, IMAGES, YOUTUBE, VIDEO, AUDIO
    var mediaTitle by remember { mutableStateOf("") }
    var youtubeUrl by remember { mutableStateOf("") }

    val selectedUnit = remember(units, selectedUnitId) { units.firstOrNull { it.id == selectedUnitId } }

    val multiDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val unit = selectedUnit ?: return@rememberLauncherForActivityResult
        if (uris.isNotEmpty()) {
            onUploadDocumentsBatch(unit.id, uris, docType, authority, unit.lecturerName)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        val unit = selectedUnit ?: return@rememberLauncherForActivityResult
        if (uris.isNotEmpty()) {
            onUploadImages(
                unit.id,
                uris,
                mediaTitle.ifBlank { "${unit.unitCode} Scanned Notes" },
                "SCANNED_PAGE_SET",
                authority,
                unit.lecturerName
            )
        }
    }

    val singleMediaFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val unit = selectedUnit ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val typeLabel = if (uploadMode == "AUDIO") "Audio" else "Video"
            val resolvedTitle = mediaTitle.ifBlank { "$typeLabel Lesson" }
            onAddMediaLink(unit.id, resolvedTitle, "Uploaded to ${unit.unitCode}", typeLabel, null, uri)
            mediaTitle = ""
            Toast.makeText(context, "$typeLabel added to ${unit.unitCode}", Toast.LENGTH_SHORT).show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Upload Study Materials", color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = onOpenPeriodSelector) { Text("Year/Sem") }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (units.isEmpty()) {
                    Text(
                        "Add a unit first so uploaded notes, slides, and videos stay organized under the right course.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = {
                            onDismiss()
                            onNavigateCreateUnit()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Create or Import First Unit")
                    }
                } else {
                    Text("1. Target Unit", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(units, key = { it.id }) { unit ->
                            FilterChip(
                                selected = selectedUnitId == unit.id,
                                onClick = { selectedUnitId = unit.id },
                                label = { Text(unit.unitCode) }
                            )
                        }
                    }

                    Text("2. Upload Format", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "DOCS" to "PDF / DOCX / PPTX / TXT",
                            "IMAGES" to "Scanned Photos",
                            "YOUTUBE" to "YouTube Lesson",
                            "VIDEO" to "MP4 Video",
                            "AUDIO" to "Audio Lecture"
                        ).forEach { (key, label) ->
                            item(key = key) {
                                FilterChip(
                                    selected = uploadMode == key,
                                    onClick = { uploadMode = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    if (uploadMode == "DOCS" || uploadMode == "IMAGES") {
                        Text("3. Category & Source", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "LECTURE_NOTES" to "Lecture Notes",
                                "COURSE_OUTLINE" to "Course Outline",
                                "LECTURE_SLIDES" to "Slides",
                                "PAST_PAPER" to "Past Paper",
                                "PRACTICAL_GUIDE" to "Practical"
                            ).forEach { (key, label) ->
                                item(key = key) {
                                    FilterChip(
                                        selected = docType == key,
                                        onClick = { docType = key },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = authority == AiConfig.SourceAuthority.LECTURER_OFFICIAL,
                                onClick = { authority = AiConfig.SourceAuthority.LECTURER_OFFICIAL },
                                label = { Text("Lecturer Official") }
                            )
                            FilterChip(
                                selected = authority == AiConfig.SourceAuthority.STUDENT_PERSONAL,
                                onClick = { authority = AiConfig.SourceAuthority.STUDENT_PERSONAL },
                                label = { Text("Personal Notes") }
                            )
                        }
                    }

                    HorizontalDivider()

                    when (uploadMode) {
                        "DOCS" -> {
                            Button(
                                onClick = {
                                    multiDocLauncher.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                            "text/*"
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("central_pick_documents_button")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Select Files (Multi-Select Supported)")
                            }
                        }
                        "IMAGES" -> {
                            OutlinedTextField(
                                value = mediaTitle,
                                onValueChange = { mediaTitle = it },
                                label = { Text("Scan Set Title (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Pick Notebook Photos")
                            }
                        }
                        "YOUTUBE" -> {
                            OutlinedTextField(
                                value = mediaTitle,
                                onValueChange = { mediaTitle = it },
                                label = { Text("Lesson Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = youtubeUrl,
                                onValueChange = { youtubeUrl = it },
                                label = { Text("YouTube Link (watch, youtu.be, shorts, playlist)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                enabled = selectedUnit != null && youtubeUrl.isNotBlank(),
                                onClick = {
                                    val unit = selectedUnit ?: return@Button
                                    val parsed = YouTubeUrlParser.parse(youtubeUrl)
                                    if (!parsed.isValid) {
                                        Toast.makeText(context, "Invalid YouTube link or ID.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        onAddMediaLink(
                                            unit.id,
                                            mediaTitle.ifBlank { "${unit.unitCode} YouTube Lesson" },
                                            "Linked to ${unit.unitCode}",
                                            "YouTube",
                                            youtubeUrl.trim(),
                                            null
                                        )
                                        mediaTitle = ""
                                        youtubeUrl = ""
                                        Toast.makeText(context, "YouTube class linked!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Link YouTube Class")
                            }
                        }
                        "VIDEO", "AUDIO" -> {
                            OutlinedTextField(
                                value = mediaTitle,
                                onValueChange = { mediaTitle = it },
                                label = { Text("${if (uploadMode == "AUDIO") "Audio" else "Video"} Lesson Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    val mime = if (uploadMode == "AUDIO") arrayOf("audio/*") else arrayOf("video/*")
                                    singleMediaFileLauncher.launch(mime)
                                },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(
                                    if (uploadMode == "AUDIO") Icons.Default.Headset else Icons.Default.VideoLibrary,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Select ${if (uploadMode == "AUDIO") "Audio (MP3/M4A/WAV)" else "Video (MP4)"} File")
                            }
                        }
                    }

                    if (importJobs.isNotEmpty()) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Upload Queue (${importJobs.size})", style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = onClearCompletedJobs) { Text("Clear") }
                        }
                        importJobs.take(6).forEach { job ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(job.fileName, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val statusLabel = when (job.status) {
                                            ImportJobStatus.PENDING -> "Queued..."
                                            ImportJobStatus.PROCESSING -> "Processing in background..."
                                            ImportJobStatus.COMPLETED -> "Completed & saved offline"
                                            ImportJobStatus.DUPLICATE -> "Duplicate file detected (already imported)"
                                            ImportJobStatus.FAILED -> job.errorMessage ?: "Import failed"
                                        }
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (job.status) {
                                                ImportJobStatus.COMPLETED -> StatusMasteredGreen
                                                ImportJobStatus.FAILED -> StatusNeedsHelpRed
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    if (job.status == ImportJobStatus.FAILED && job.sourceUri != null) {
                                        TextButton(onClick = { onRetryJob(job.jobId) }) { Text("Retry") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
