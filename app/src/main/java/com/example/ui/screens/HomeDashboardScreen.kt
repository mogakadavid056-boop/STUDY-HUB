package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Book
import com.example.data.MediaProgress
import com.example.data.MediaResource
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.StudyDocumentEntity
import com.example.data.academic.StudyGoalEntity
import com.example.data.config.AcademicUserConfig
import com.example.data.revision.RevisionTaskKind
import com.example.data.revision.TodayRevisionTask
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.StudyStreakSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    config: AcademicUserConfig,
    semesterUnits: List<AcademicUnitEntity>,
    recentDocuments: List<StudyDocumentEntity>,
    studyGoals: List<StudyGoalEntity>,
    dueCardsCount: Int,
    streakSummary: StudyStreakSummary,
    unbridgedLegacyBooks: List<Book>,
    todayRevisionPlan: List<TodayRevisionTask> = emptyList(),
    recentMedia: List<MediaResource> = emptyList(),
    mediaProgressMap: Map<Int, MediaProgress> = emptyMap(),
    isImporting: Boolean = false,
    onOpenPeriodSelector: () -> Unit,
    onOpenUnit: (Long) -> Unit,
    onOpenDocument: (Long) -> Unit,
    onOpenUploadMaterials: () -> Unit = {},
    onExecuteRevisionTask: (TodayRevisionTask) -> Unit = {},
    onNavigateMyUnits: () -> Unit,
    onNavigateRevision: () -> Unit,
    onNavigateLibrary: () -> Unit,
    onNavigatePlanner: () -> Unit,
    onNavigateAnalytics: () -> Unit,
    onNavigateLegacyHub: () -> Unit,
    onBridgeLegacyBooks: () -> Unit,
    onToggleGoal: (StudyGoalEntity) -> Unit
) {
    val greeting = if (config.studentDisplayName.isNotBlank()) {
        "Habari, ${config.studentDisplayName}"
    } else {
        "Welcome back, Geographer"
    }

    val upcomingExams = remember(semesterUnits) {
        semesterUnits.flatMap { unit ->
            buildList {
                unit.cat1DateEpochMs?.let { add(Triple(unit.unitCode, "CAT 1", it)) }
                unit.cat2DateEpochMs?.let { add(Triple(unit.unitCode, "CAT 2", it)) }
                unit.examDateEpochMs?.let { add(Triple(unit.unitCode, "Final Exam", it)) }
            }
        }.filter { it.third >= System.currentTimeMillis() - 86_400_000L }
            .sortedBy { it.third }
            .take(4)
    }

    val activeGoals = remember(studyGoals) {
        studyGoals.filter { !it.isCompleted }.take(4)
    }

    val avgSemesterProgress = remember(semesterUnits) {
        if (semesterUnits.isEmpty()) 0 else semesterUnits.map { it.progressPercent }.average().toInt()
    }

    val resumeMedia = remember(recentMedia, mediaProgressMap) {
        recentMedia
            .sortedByDescending { mediaProgressMap[it.id]?.lastAccessedAt ?: 0L }
            .take(2)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Academic Identity Hero Banner
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                color = ObsidianMedium
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_bsc_geo_hero_1796138510489),
                        contentDescription = "BSc Geography topographic crest",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .clip(MaterialTheme.shapes.large)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ObsidianDark.copy(alpha = 0.94f),
                                        ObsidianDark.copy(alpha = 0.78f),
                                        ObsidianDark.copy(alpha = 0.45f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = config.institutionName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldPrimary
                        )
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextHighContrast
                        )
                        Text(
                            text = config.programmeName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMediumContrast
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AssistChip(
                                onClick = onOpenPeriodSelector,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("period_selector_chip"),
                                label = {
                                    Text(
                                        "Year ${config.activeYearNumber} · Semester ${config.activeSemesterNumber}",
                                        color = GoldLight,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.School,
                                        contentDescription = "Select Academic Period",
                                        tint = GoldPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                border = BorderStroke(0.75.dp, GoldPrimary.copy(alpha = 0.5f)),
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = ObsidianDark.copy(alpha = 0.75f)
                                )
                            )
                        }
                    }
                }
            }
        }

        // 2. Genuine Study Metrics (zero fabricated values)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricTile(
                    label = "Streak",
                    value = "${streakSummary.streakDays}d",
                    icon = Icons.Default.LocalFireDepartment,
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = "This Week",
                    value = "${streakSummary.weeklyMinutes}m",
                    icon = Icons.Default.Schedule,
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = "Semester",
                    value = if (semesterUnits.isEmpty()) "—" else "$avgSemesterProgress%",
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Contextual Academic Tool Belt
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    QuickWorkspaceChip(
                        icon = Icons.Default.UploadFile,
                        label = "Upload",
                        testTag = "quick_upload_materials",
                        onClick = onOpenUploadMaterials
                    )
                }
                item {
                    QuickWorkspaceChip(
                        icon = Icons.Default.Style,
                        label = if (dueCardsCount > 0) "Revision ($dueCardsCount due)" else "Revision Hub",
                        testTag = "quick_revision_hub",
                        onClick = onNavigateRevision
                    )
                }
                item {
                    QuickWorkspaceChip(
                        icon = Icons.AutoMirrored.Filled.LibraryBooks,
                        label = "Library",
                        testTag = "quick_academic_library",
                        onClick = onNavigateLibrary
                    )
                }
                item {
                    QuickWorkspaceChip(
                        icon = Icons.Default.CalendarMonth,
                        label = "Planner",
                        testTag = "quick_planner",
                        onClick = onNavigatePlanner
                    )
                }
                item {
                    QuickWorkspaceChip(
                        icon = Icons.Default.BarChart,
                        label = "Progress",
                        testTag = "quick_analytics",
                        onClick = onNavigateAnalytics
                    )
                }
                item {
                    QuickWorkspaceChip(
                        icon = Icons.Default.AutoStories,
                        label = "Media & Classic",
                        testTag = "quick_legacy_hub",
                        onClick = onNavigateLegacyHub
                    )
                }
            }
        }

        if (isImporting) {
            item {
                AcademicCard(highlightBorder = true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Processing uploaded study materials in background...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 4. Non-Destructive Legacy Notebooks Migration Prompt
        if (unbridgedLegacyBooks.isNotEmpty()) {
            item {
                AcademicCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${unbridgedLegacyBooks.size} Legacy Study Notebook(s) Found",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Import your existing scanned books and media into Year ${config.activeYearNumber}, Semester ${config.activeSemesterNumber} without losing data.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = onBridgeLegacyBooks,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("import_legacy_books_button")
                        ) {
                            Text("Import")
                        }
                    }
                }
            }
        }

        // 5. Intelligent Daily Revision Plan
        if (todayRevisionPlan.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "Today's Revision Plan",
                    actionText = "Revision Hub",
                    onActionClick = onNavigateRevision
                )
            }
            items(todayRevisionPlan.take(4), key = { it.id }) { task ->
                val icon = when (task.kind) {
                    RevisionTaskKind.DUE_CARDS -> Icons.Default.Style
                    RevisionTaskKind.UPCOMING_EXAM -> Icons.Default.Event
                    RevisionTaskKind.WEAK_TOPIC -> Icons.Default.WarningAmber
                    RevisionTaskKind.CONTINUE_DOCUMENT -> Icons.Default.Description
                    RevisionTaskKind.CONTINUE_MEDIA -> Icons.Default.PlayCircle
                    RevisionTaskKind.UNSTUDIED_TOPIC -> Icons.Default.School
                }
                AcademicCard(
                    onClick = { onExecuteRevisionTask(task) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("revision_task_${task.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (task.kind == RevisionTaskKind.WEAK_TOPIC) StatusNeedsHelpRed else MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = task.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "${task.estimatedMinutes}m",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // 6. Registered Units for Current Semester
        item {
            SectionHeaderRow(
                title = "Year ${config.activeYearNumber} · Sem ${config.activeSemesterNumber} Units",
                actionText = "Manage",
                onActionClick = onNavigateMyUnits
            )
        }

        if (semesterUnits.isEmpty()) {
            item {
                EmptyAcademicState(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    title = "No units registered for this semester yet",
                    subtitle = "Import your official Pwani University course outline or add registered BSc Geography units manually.",
                    actionLabel = "Add or Import Unit",
                    actionTestTag = "home_add_unit_button",
                    onAction = onNavigateMyUnits
                )
            }
        } else {
            items(semesterUnits, key = { it.id }) { unit ->
                AcademicCard(
                    onClick = { onOpenUnit(unit.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_unit_card_${unit.id}")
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = unit.unitCode,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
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
                            if (unit.lecturerName.isNotBlank()) {
                                Text(
                                    text = "Lecturer: ${unit.lecturerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${unit.progressPercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open ${unit.unitCode}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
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

        // 7. Recent Documents & Media / Continue Learning
        if (recentDocuments.isNotEmpty() || resumeMedia.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "Continue Learning",
                    actionText = "All Docs",
                    onActionClick = onNavigateLibrary
                )
            }
            items(recentDocuments.take(3), key = { "doc_${it.id}" }) { doc ->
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
                            AuthorityBadge(doc.sourceAuthority)
                            Text(
                                text = doc.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Page ${doc.lastOpenedPage} of ${doc.pageCount.coerceAtLeast(1)} · ${doc.documentType.replace("_", " ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = "Open document",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            items(resumeMedia, key = { "media_${it.id}" }) { res ->
                val prog = mediaProgressMap[res.id]
                val pct = prog?.progressPercentage ?: 0
                val resumeSec = prog?.lastPositionSeconds ?: 0
                AcademicCard(
                    onClick = {
                        val uId = res.unitId
                        if (uId != null) onOpenUnit(uId) else onNavigateLegacyHub()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${res.type.uppercase()} LESSON · $pct%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = res.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = if (resumeSec > 0) {
                                "Resume from ${formatPlaybackSeconds(resumeSec)}"
                            } else {
                                res.description.ifBlank { "Tap to play inside unit workspace" }
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = when (res.type) {
                                "YouTube" -> Icons.Default.SmartDisplay
                                "Audio" -> Icons.Default.Headset
                                else -> Icons.Default.PlayCircle
                            },
                            contentDescription = "Resume ${res.type}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 8. Today's Study Tasks & Upcoming CATs / Exams
        item {
            SectionHeaderRow(
                title = "Study Tasks & Exam Schedule",
                actionText = "Planner",
                onActionClick = onNavigatePlanner
            )
        }

        if (activeGoals.isEmpty() && upcomingExams.isEmpty()) {
            item {
                AcademicCard(onClick = onNavigatePlanner) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.EventNote,
                            contentDescription = "Add study task",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No scheduled tasks or exam dates yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Add official CAT dates, study targets, or timetable blocks in Study Planner.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(upcomingExams) { (unitCode, examLabel, dateMs) ->
                val dateFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(Date(dateMs))
                AcademicCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "$unitCode · $examLabel",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = dateFmt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = examLabel,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            items(activeGoals, key = { it.id }) { goal ->
                AcademicCard(onClick = { onToggleGoal(goal) }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Checkbox(
                            checked = goal.isCompleted,
                            onCheckedChange = { onToggleGoal(goal) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = goal.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (goal.description.isNotBlank()) {
                                Text(
                                    text = goal.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
}

@Composable
private fun QuickWorkspaceChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    ElevatedAssistChip(
        onClick = onClick,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag),
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    )
}
