package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.academic.AcademicUnitEntity
import com.example.data.config.AiConfig
import com.example.ui.components.AcademicCard
import com.example.ui.components.AuthorityBadge
import com.example.ui.components.EmptyAcademicState
import com.example.ui.viewmodel.TutorChatItem

private data class TutorActionOption(
    val key: String,
    val label: String,
    val defaultPrompt: String
)

private val TUTOR_ACTION_OPTIONS = listOf(
    TutorActionOption("EXPLAIN", "Explain", "Explain the core concepts in my unit notes clearly."),
    TutorActionOption("STEP_BY_STEP", "Step-by-Step", "Break this topic down step by step with definitions and examples."),
    TutorActionOption("SUMMARIZE", "Summarize", "Summarize the most examinable points from my lecturer notes."),
    TutorActionOption("REVISION_NOTES", "Revision Notes", "Create structured revision notes from the uploaded unit syllabus."),
    TutorActionOption("GENERATE_CAT", "CAT Practice", "Generate realistic CAT questions with marking points from my notes."),
    TutorActionOption("GENERATE_EXAM", "Exam Qs", "Generate university Section-B essay/structured exam questions with marking schemes."),
    TutorActionOption("GENERATE_MCQS", "MCQs", "Create multiple-choice practice questions grounded in my lecturer notes."),
    TutorActionOption("TEST_UNDERSTANDING", "Test Me", "Test my understanding of this unit with diagnostic questions."),
    TutorActionOption("EXPLAIN_MISTAKES", "Fix Mistakes", "Highlight common student misconceptions and exam traps in this topic."),
    TutorActionOption("GENERATE_FLASHCARDS", "Flashcards", "Create high-yield revision flashcards from this unit's notes."),
    TutorActionOption("REVISION_TIMETABLE", "Timetable", "Create a focused 7-day revision timetable for this unit."),
    TutorActionOption("WEAK_TOPICS", "Weak Topics", "Identify weak areas from my syllabus topics and build a remediation plan."),
    TutorActionOption("EXAM_TIPS", "Exam Tips", "Share lecturer-style exam tips and marking scheme keywords for this unit.")
)

@Composable
fun AiTutorScreen(
    units: List<AcademicUnitEntity>,
    selectedUnitId: Long?,
    messages: List<TutorChatItem>,
    isLoading: Boolean,
    hasApiKey: Boolean,
    activeAgentSummary: String,
    responseMode: AiConfig.ResponseMode = AiConfig.ResponseMode.BALANCED,
    onSetResponseMode: (AiConfig.ResponseMode) -> Unit = {},
    onSelectUnit: (Long?) -> Unit,
    onAskQuestion: (prompt: String, mode: String) -> Unit,
    onCancelRequest: () -> Unit = {},
    onSaveFlashcard: ((frontPrompt: String, backAnswer: String) -> Unit)? = null,
    onClearChat: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var draftPrompt by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf("EXPLAIN") }

    val selectedUnit = remember(units, selectedUnitId) {
        units.firstOrNull { it.id == selectedUnitId }
    }
    val selectedOption = remember(selectedMode) {
        TUTOR_ACTION_OPTIONS.firstOrNull { it.key == selectedMode } ?: TUTOR_ACTION_OPTIONS.first()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Academic AI Tutor",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (selectedUnit != null) {
                        "Grounded in ${selectedUnit.unitCode} · ${selectedUnit.officialTitle}"
                    } else {
                        "Select a unit to ground explanations in your lecturer notes"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Agent: $activeAgentSummary",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (messages.isNotEmpty()) {
                IconButton(onClick = onClearChat, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Refresh, contentDescription = "Clear conversation")
                }
            }
        }

        // Response Speed / Reasoning Mode Selector
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AiConfig.ResponseMode.entries) { mode ->
                FilterChip(
                    selected = responseMode == mode,
                    onClick = { onSetResponseMode(mode) },
                    label = {
                        Text(
                            when (mode) {
                                AiConfig.ResponseMode.FAST -> "Fast"
                                AiConfig.ResponseMode.BALANCED -> "Balanced"
                                AiConfig.ResponseMode.DEEP_REASONING -> "Deep Reasoning"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    modifier = Modifier.testTag("ai_response_mode_${mode.name.lowercase()}")
                )
            }
        }

        if (!hasApiKey) {
            AcademicCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "No AI key active. Add OPENROUTER_API_KEY or GEMINI_API_KEY in AI Studio Secrets or Profile > API & Cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = onOpenSettings) { Text("Configure") }
                }
            }
        }

        // Unit grounding selector strip
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedUnitId == null,
                    onClick = { onSelectUnit(null) },
                    label = { Text("General Geography") },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
            items(units, key = { it.id }) { unit ->
                FilterChip(
                    selected = selectedUnitId == unit.id,
                    onClick = { onSelectUnit(unit.id) },
                    label = { Text(unit.unitCode) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }

        // All 13 Academic AI Study Actions
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TUTOR_ACTION_OPTIONS, key = { it.key }) { opt ->
                FilterChip(
                    selected = selectedMode == opt.key,
                    onClick = { selectedMode = opt.key },
                    label = { Text(opt.label, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("tutor_mode_${opt.key.lowercase()}")
                )
            }
        }

        // Conversation feed
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty()) {
                EmptyAcademicState(
                    icon = Icons.Default.Psychology,
                    title = "Lecturer-First Geography Tutor",
                    subtitle = "Choose a unit and study action above, type any question below, or tap Run ${selectedOption.label} for instant grounded assistance.",
                    actionLabel = "Run ${selectedOption.label}",
                    onAction = {
                        if (!isLoading) {
                            onAskQuestion(selectedOption.defaultPrompt, selectedOption.key)
                        }
                    }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(messages.indices.toList(), key = { idx -> "${messages[idx].timestamp}_$idx" }) { idx ->
                        val msg = messages[idx]
                        val isTutor = msg.sender == "Tutor"
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isTutor) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            },
                            border = BorderStroke(
                                0.75.dp,
                                if (isTutor) MaterialTheme.colorScheme.outlineVariant
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isTutor) "AI Tutor" else "You",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (isTutor) {
                                            AuthorityBadge(AiConfig.SourceAuthority.AI_SUPPLEMENTARY)
                                        }
                                        msg.unitCode?.let { code ->
                                            Text(
                                                text = code,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (isTutor && selectedUnitId != null && onSaveFlashcard != null && !msg.isMissingKeyNotice) {
                                        TextButton(
                                            onClick = {
                                                val prevStudentMsg = messages.take(idx)
                                                    .lastOrNull { it.sender == "Student" }?.text
                                                    ?: "Revision Point"
                                                onSaveFlashcard(prevStudentMsg.take(180), msg.text.take(650))
                                                Toast.makeText(context, "Saved to Revision Flashcards!", Toast.LENGTH_SHORT).show()
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Default.Style, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Flashcard", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    if (isLoading) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = "Consulting unit materials...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = onCancelRequest,
                                    modifier = Modifier.testTag("ai_tutor_cancel_button")
                                ) {
                                    Text("Stop", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draftPrompt,
                onValueChange = { draftPrompt = it },
                placeholder = { Text("Ask a topic, CAT prompt, or exam question...") },
                maxLines = 3,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_tutor_prompt_input")
            )
            if (isLoading) {
                FilledIconButton(
                    onClick = onCancelRequest,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_tutor_stop_button")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop request")
                }
            } else {
                FilledIconButton(
                    enabled = draftPrompt.isNotBlank(),
                    onClick = {
                        val sent = draftPrompt
                        draftPrompt = ""
                        onAskQuestion(sent, selectedMode)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_tutor_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt")
                }
            }
        }
    }
}
