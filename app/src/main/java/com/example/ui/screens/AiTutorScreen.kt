package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.academic.AcademicUnitEntity
import com.example.data.config.AiConfig
import com.example.ui.components.AcademicCard
import com.example.ui.components.AuthorityBadge
import com.example.ui.components.EmptyAcademicState
import com.example.ui.viewmodel.TutorChatItem

@Composable
fun AiTutorScreen(
    units: List<AcademicUnitEntity>,
    selectedUnitId: Long?,
    messages: List<TutorChatItem>,
    isLoading: Boolean,
    hasApiKey: Boolean,
    activeAgentSummary: String,
    onSelectUnit: (Long?) -> Unit,
    onAskQuestion: (prompt: String, mode: String) -> Unit,
    onClearChat: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var draftPrompt by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf("EXPLAIN") }

    val selectedUnit = remember(units, selectedUnitId) {
        units.firstOrNull { it.id == selectedUnitId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    label = { Text("General BSc Geography") },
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

        // Tutoring mode chips
        val tutorModes = remember {
            listOf(
                "EXPLAIN" to "Explain",
                "EXAM_TIPS" to "Exam Angle",
                "STEP_BY_STEP" to "Step-by-Step",
                "SUMMARIZE" to "Summarize"
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tutorModes, key = { it.first }) { (modeKey, label) ->
                FilterChip(
                    selected = selectedMode == modeKey,
                    onClick = { selectedMode = modeKey },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        // Conversation feed
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty()) {
                EmptyAcademicState(
                    icon = Icons.Default.Psychology,
                    title = "Lecturer-First Geography Tutor",
                    subtitle = "Ask questions about your unit syllabus, GIS/cartography formulas, geomorphology processes, fieldwork methods, or exam concepts. Answers separate lecturer notes from AI context."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(messages) { msg ->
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Consulting unit materials & drafting response...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                placeholder = { Text("Ask a topic or exam question...") },
                maxLines = 3,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_tutor_prompt_input")
            )
            FilledIconButton(
                enabled = draftPrompt.isNotBlank() && !isLoading,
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
