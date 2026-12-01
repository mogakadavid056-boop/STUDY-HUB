package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.academic.AcademicUnitEntity
import com.example.data.academic.AssessmentAttemptEntity
import com.example.data.academic.AssessmentEntity
import com.example.data.academic.AssessmentQuestionEntity
import com.example.data.config.AiConfig
import com.example.ui.components.AcademicCard
import com.example.ui.components.AuthorityBadge
import com.example.ui.components.EmptyAcademicState
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.delay

@Composable
fun PracticeAndSimulatorScreen(
    units: List<AcademicUnitEntity>,
    assessments: List<AssessmentEntity>,
    attempts: List<AssessmentAttemptEntity>,
    activeAssessment: AssessmentEntity?,
    activeQuestions: List<AssessmentQuestionEntity>,
    isGenerating: Boolean,
    errorMessage: String?,
    onSelectAssessment: (AssessmentEntity?) -> Unit,
    onGenerateAssessment: (AcademicUnitEntity, kind: String, count: Int, durationMin: Int, difficulty: String) -> Unit,
    onCreateManualAssessment: (AcademicUnitEntity, title: String, kind: String, durationMin: Int, prompt: String, scheme: String, marks: Int) -> Unit,
    onSubmitAttempt: (AssessmentEntity, List<AssessmentQuestionEntity>, Map<Long, String>, elapsedSec: Long, (AssessmentAttemptEntity) -> Unit) -> Unit,
    onDeleteAssessment: (AssessmentEntity) -> Unit
) {
    var selectedUnitId by remember(units) { mutableStateOf(units.firstOrNull()?.id) }
    var lastAttemptResult by remember { mutableStateOf<AssessmentAttemptEntity?>(null) }
    var showCreateManualDialog by remember { mutableStateOf(false) }

    if (activeAssessment != null) {
        AssessmentSimulatorRunner(
            assessment = activeAssessment,
            questions = activeQuestions,
            lastResult = lastAttemptResult,
            onExit = {
                lastAttemptResult = null
                onSelectAssessment(null)
            },
            onSubmit = { answers, elapsed ->
                onSubmitAttempt(activeAssessment, activeQuestions, answers, elapsed) { attempt ->
                    lastAttemptResult = attempt
                }
            }
        )
        return
    }

    var selectedKind by remember { mutableStateOf("CAT_SIMULATION") }
    var selectedDifficulty by remember { mutableStateOf("Medium") }
    var questionCount by remember { mutableIntStateOf(5) }

    val selectedUnit = units.firstOrNull { it.id == selectedUnitId }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("practice_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Practice & CAT Simulator",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Syllabus-grounded CATs, Mock Exams, and Past-Paper drills",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    enabled = selectedUnit != null,
                    onClick = { showCreateManualDialog = true },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("+ Manual")
                }
            }
        }

        if (units.isEmpty()) {
            item {
                EmptyAcademicState(
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    title = "Add a university unit first",
                    subtitle = "Register or import a BSc Geography unit with lecturer notes or a course outline before starting practice CATs."
                )
            }
        } else {
            item {
                AcademicCard(highlightBorder = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Configure Timed Assessment",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(units, key = { it.id }) { unit ->
                                FilterChip(
                                    selected = unit.id == selectedUnitId,
                                    onClick = { selectedUnitId = unit.id },
                                    label = { Text(unit.unitCode) }
                                )
                            }
                        }

                        val assessmentKinds = remember {
                            listOf(
                                "CAT_SIMULATION" to "CAT (30m)",
                                "MOCK_EXAM" to "Mock Exam (60m)",
                                "PRACTICAL_EXERCISE" to "Practical",
                                "TOPIC_QUIZ" to "Quick Quiz"
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(assessmentKinds, key = { it.first }) { (kindKey, label) ->
                                FilterChip(
                                    selected = selectedKind == kindKey,
                                    onClick = { selectedKind = kindKey },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Easy", "Medium", "Exam Hard").forEach { diff ->
                                FilterChip(
                                    selected = selectedDifficulty == diff,
                                    onClick = { selectedDifficulty = diff },
                                    label = { Text(diff) }
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Questions:", style = MaterialTheme.typography.bodySmall)
                            listOf(3, 5, 10).forEach { count ->
                                FilterChip(
                                    selected = questionCount == count,
                                    onClick = { questionCount = count },
                                    label = { Text("$count") }
                                )
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            enabled = selectedUnit != null && !isGenerating,
                            onClick = {
                                val target = selectedUnit ?: return@Button
                                val duration = when (selectedKind) {
                                    "MOCK_EXAM" -> 60
                                    "CAT_SIMULATION" -> 30
                                    "PRACTICAL_EXERCISE" -> 40
                                    else -> 15
                                }
                                onGenerateAssessment(target, selectedKind, questionCount, duration, selectedDifficulty)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("generate_cat_button")
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generating from Unit Notes...")
                            } else {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Generate & Start Assessment")
                            }
                        }
                    }
                }
            }
        }

        if (assessments.isNotEmpty()) {
            item {
                Text(
                    text = "Saved Assessments (${assessments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(assessments, key = { it.id }) { assessment ->
                val assessmentAttempts = attempts.filter { it.assessmentId == assessment.id }
                val bestAttempt = assessmentAttempts.maxByOrNull { it.awardedMarks ?: 0f }
                AcademicCard(onClick = { onSelectAssessment(assessment) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AuthorityBadge(assessment.sourceAuthority)
                            Text(
                                text = assessment.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${assessment.durationMinutes} min · ${assessment.totalMarks} marks" +
                                    (bestAttempt?.awardedMarks?.let { " · Best: ${it}/${bestAttempt.maxMarks}" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteAssessment(assessment) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete assessment")
                        }
                    }
                }
            }
        }
    }

    if (showCreateManualDialog && selectedUnit != null) {
        var title by remember { mutableStateOf("${selectedUnit.unitCode} Custom CAT") }
        var prompt by remember { mutableStateOf("") }
        var scheme by remember { mutableStateOf("") }
        var marks by remember { mutableStateOf("10") }
        AlertDialog(
            onDismissRequest = { showCreateManualDialog = false },
            title = { Text("Create Manual Assessment Question") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Assessment Title") })
                    OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("Question Prompt") }, minLines = 3)
                    OutlinedTextField(value = scheme, onValueChange = { scheme = it }, label = { Text("Marking Scheme / Answer Key") }, minLines = 3)
                    OutlinedTextField(value = marks, onValueChange = { marks = it }, label = { Text("Max Marks") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateManualAssessment(
                        selectedUnit,
                        title,
                        "CAT_SIMULATION",
                        30,
                        prompt,
                        scheme,
                        marks.toIntOrNull() ?: 10
                    )
                    showCreateManualDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreateManualDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssessmentSimulatorRunner(
    assessment: AssessmentEntity,
    questions: List<AssessmentQuestionEntity>,
    lastResult: AssessmentAttemptEntity?,
    onExit: () -> Unit,
    onSubmit: (Map<Long, String>, Long) -> Unit
) {
    val moshi = remember { Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build() }
    val answers = remember(assessment.id) { mutableStateMapOf<Long, String>() }
    var elapsedSeconds by remember(assessment.id) { mutableLongStateOf(0L) }
    val totalSeconds = (assessment.durationMinutes * 60L).coerceAtLeast(60L)

    LaunchedEffect(assessment.id, lastResult == null) {
        if (lastResult == null) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    val remaining = (totalSeconds - elapsedSeconds).coerceAtLeast(0L)
    val mins = remaining / 60L
    val secs = remaining % 60L

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onExit) {
                        Icon(Icons.Default.Close, contentDescription = "Exit simulator")
                    }
                },
                title = {
                    Column {
                        Text(assessment.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            text = if (lastResult != null) "Completed" else String.format("Time left: %02d:%02d", mins, secs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (lastResult != null) {
                AcademicCard(highlightBorder = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (lastResult.isProvisionalAiGrade) {
                            AuthorityBadge(AiConfig.SourceAuthority.AI_SUPPLEMENTARY)
                        }
                        Text(
                            text = "Score: ${lastResult.awardedMarks ?: 0f} / ${lastResult.maxMarks}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (lastResult.isProvisionalAiGrade) {
                            Text(
                                text = "Open-ended questions were graded provisionally by AI against the marking scheme. Missed items were added to your Mistake Notebook.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!lastResult.feedbackSummary.isNullOrBlank()) {
                            HorizontalDivider()
                            Text(
                                text = lastResult.feedbackSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Button(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                            Text("Return to Practice")
                        }
                    }
                }
            } else {
                questions.forEach { q ->
                    val optionsList = remember(q.optionsJson) {
                        q.optionsJson?.let { raw ->
                            try {
                                val t = Types.newParameterizedType(List::class.java, String::class.java)
                                moshi.adapter<List<String>>(t).fromJson(raw)
                            } catch (_: Exception) {
                                null
                            }
                        }.orEmpty()
                    }
                    AcademicCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Question ${q.sequenceOrder} (${q.questionType})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${q.maxMarks} mk",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = q.promptText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            q.sourceQuote?.let { quote ->
                                Text(
                                    text = "Source cue: \"$quote\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (optionsList.isNotEmpty()) {
                                optionsList.forEach { opt ->
                                    val selected = answers[q.id] == opt
                                    Surface(
                                        onClick = { answers[q.id] = opt },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(
                                            0.75.dp,
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(selected = selected, onClick = { answers[q.id] = opt })
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(opt, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = answers[q.id].orEmpty(),
                                    onValueChange = { answers[q.id] = it },
                                    label = { Text("Your Answer") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                Button(
                    enabled = questions.isNotEmpty(),
                    onClick = { onSubmit(answers.toMap(), elapsedSeconds) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Submit & Mark Assessment")
                }
            }
        }
    }
}
