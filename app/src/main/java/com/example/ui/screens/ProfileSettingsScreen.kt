package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GeminiClient
import com.example.data.OpenRouterClient
import com.example.data.SupabaseClient
import com.example.data.ai.AiRouter
import com.example.data.config.AcademicUserConfig
import com.example.data.config.AiConfig
import com.example.data.diagnostics.CrashDiagnostics
import com.example.ui.components.AcademicCard
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ProfileSettingsScreen(
    config: AcademicUserConfig,
    credentialsRevision: Int = 0,
    aiCacheHits: Int = AiRouter.cacheHitCount,
    onUpdateProfile: (name: String, regNo: String) -> Unit,
    onUpdateProgramme: (institution: String, code: String, name: String, shortName: String, years: Int) -> Unit,
    onOpenPeriodSelector: () -> Unit,
    onSetDailyTarget: (Int) -> Unit,
    onToggleTheme: () -> Unit,
    onSetAiProvider: (String) -> Unit,
    onSetAiResponseMode: (AiConfig.ResponseMode) -> Unit = {},
    onClearAiCache: () -> Unit = { AiRouter.clearCache() },
    onSetGeminiModel: (String) -> Unit,
    onSetOpenRouterModel: (String) -> Unit,
    onSaveCredentials: (geminiKey: String, openRouterKey: String, supaUrl: String, supaKey: String) -> Unit,
    onSyncCloud: () -> Unit,
    onOpenLegacyHub: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showProfileDialog by remember { mutableStateOf(false) }
    var showCredentialsDialog by remember { mutableStateOf(false) }
    var showDiagnosticsExpanded by remember { mutableStateOf(false) }
    var diagnosticsRevision by remember { mutableIntStateOf(0) }
    var isTestingAi by remember { mutableStateOf(false) }
    var aiTestStatus by remember { mutableStateOf<String?>(null) }
    var sliderTarget by remember(config.dailyStudyTargetMinutes) {
        mutableFloatStateOf(config.dailyStudyTargetMinutes.toFloat())
    }
    var customOpenRouterModelDraft by remember(config.activeOpenRouterModel) {
        mutableStateOf(config.activeOpenRouterModel)
    }

    val activeResponseMode = remember(config.aiResponseMode) {
        AiConfig.ResponseMode.fromName(config.aiResponseMode)
    }
    val activeAgentSummary = remember(
        config.aiProvider,
        config.activeOpenRouterModel,
        config.activeGeminiModel,
        config.aiResponseMode,
        credentialsRevision
    ) {
        AiRouter.activeAgentSummary()
    }
    val hasOpenRouterKey = remember(credentialsRevision) { OpenRouterClient.hasConfiguredApiKey() }
    val hasGeminiKey = remember(credentialsRevision) { GeminiClient.hasConfiguredDirectKey() }
    val diagnosticsText = remember(diagnosticsRevision, showDiagnosticsExpanded) {
        CrashDiagnostics.formatSummaryReport(limit = 20)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Academic Profile & Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Student & Degree Identity Card
        item {
            AcademicCard(highlightBorder = true) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = config.institutionName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = config.programmeName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = buildString {
                            append(if (config.studentDisplayName.isNotBlank()) config.studentDisplayName else "Student Profile Not Set")
                            if (config.registrationNumber.isNotBlank()) append(" · ${config.registrationNumber}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showProfileDialog = true },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Edit Profile & Degree")
                        }
                        Button(
                            onClick = onOpenPeriodSelector,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Year ${config.activeYearNumber} · Sem ${config.activeSemesterNumber}")
                        }
                    }
                }
            }
        }

        // Daily Study Target
        item {
            AcademicCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daily Study Target", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${sliderTarget.roundToInt()} min/day",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = sliderTarget,
                        onValueChange = { sliderTarget = it },
                        valueRange = 15f..300f,
                        onValueChangeFinished = { onSetDailyTarget(sliderTarget.roundToInt()) }
                    )
                }
            }
        }

        // Appearance & AI Agent Configuration
        item {
            AcademicCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Obsidian Dark Theme", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Document reader always keeps a high-contrast paper option.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.darkThemeEnabled,
                            onCheckedChange = { onToggleTheme() }
                        )
                    }

                    HorizontalDivider()

                    Text("AI Study Agent Provider", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Active agent: $activeAgentSummary",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = buildString {
                            append("OpenRouter: ")
                            append(if (hasOpenRouterKey) "Ready" else "Not set")
                            append(" · Gemini: ")
                            append(if (hasGeminiKey) "Ready" else "Not set")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val providerOptions = listOf(
                        AiConfig.Provider.AUTO to "Auto (OpenRouter first)",
                        AiConfig.Provider.OPENROUTER to "OpenRouter",
                        AiConfig.Provider.GEMINI to "Gemini"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(providerOptions, key = { it.first }) { (providerKey, label) ->
                            FilterChip(
                                selected = config.aiProvider == providerKey,
                                onClick = { onSetAiProvider(providerKey) },
                                label = { Text(label) },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("ai_provider_chip_${providerKey.lowercase()}")
                            )
                        }
                    }

                    Text("Response Speed & Depth", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AiConfig.ResponseMode.entries, key = { it.name }) { mode ->
                            FilterChip(
                                selected = activeResponseMode == mode,
                                onClick = { onSetAiResponseMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("profile_response_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AI Response Cache Hits: $aiCacheHits",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = {
                            onClearAiCache()
                            Toast.makeText(context, "AI response cache cleared", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("Clear Cache")
                        }
                    }

                    HorizontalDivider()

                    Text("OpenRouter Model", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Selected model: ${config.activeOpenRouterModel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AiConfig.POPULAR_OPENROUTER_MODELS, key = { it }) { modelId ->
                            FilterChip(
                                selected = config.activeOpenRouterModel == modelId,
                                onClick = {
                                    customOpenRouterModelDraft = modelId
                                    onSetOpenRouterModel(modelId)
                                },
                                label = { Text(modelId) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customOpenRouterModelDraft,
                            onValueChange = { customOpenRouterModelDraft = it },
                            label = { Text("Custom OpenRouter model ID") },
                            placeholder = { Text("e.g. qwen/qwen-2.5-72b-instruct") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("openrouter_custom_model_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                onSetOpenRouterModel(customOpenRouterModelDraft)
                                Toast.makeText(context, "OpenRouter model updated", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("apply_openrouter_model_button")
                        ) {
                            Text("Apply")
                        }
                    }

                    HorizontalDivider()

                    Text("Direct Gemini Fallback Model", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(AiConfig.DEFAULT_GEMINI_MODEL, "gemini-2.5-pro"), key = { it }) { modelId ->
                            FilterChip(
                                selected = config.activeGeminiModel == modelId,
                                onClick = { onSetGeminiModel(modelId) },
                                label = { Text(modelId) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showCredentialsDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("open_api_cloud_button")
                        ) {
                            Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("API & Cloud")
                        }
                        FilledTonalButton(
                            enabled = !isTestingAi,
                            onClick = {
                                isTestingAi = true
                                aiTestStatus = "Testing active AI agent..."
                                scope.launch {
                                    val res = AiRouter.testActiveAgent()
                                    aiTestStatus = res.fold(
                                        onSuccess = { it },
                                        onFailure = { "Error: ${it.localizedMessage ?: "Connection failed"}" }
                                    )
                                    isTestingAi = false
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("test_ai_agent_button")
                        ) {
                            Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isTestingAi) "Testing..." else "Test AI")
                        }
                    }

                    if (!aiTestStatus.isNullOrBlank()) {
                        Text(
                            text = aiTestStatus.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (aiTestStatus!!.startsWith("Error:")) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }

                    Button(
                        onClick = onSyncCloud,
                        enabled = SupabaseClient.isConfigured(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync to Supabase")
                    }
                }
            }
        }

        // System Diagnostics Log Card
        item {
            AcademicCard(onClick = { showDiagnosticsExpanded = !showDiagnosticsExpanded }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "System Diagnostics & Recovery Log",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Inspect database backups, import errors, AI routing, and media playback events.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (showDiagnosticsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle diagnostics"
                        )
                    }
                    if (showDiagnosticsExpanded) {
                        HorizontalDivider()
                        Text(
                            text = diagnosticsText,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { diagnosticsRevision++ }) {
                                Text("Refresh")
                            }
                            TextButton(onClick = {
                                CrashDiagnostics.clear()
                                diagnosticsRevision++
                            }) {
                                Text("Clear Log")
                            }
                        }
                    }
                }
            }
        }

        // Legacy & Multimedia Studio Access
        item {
            AcademicCard(onClick = onOpenLegacyHub) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Classic Study Hub & Multimedia Studio",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Access your original notebooks, audio playlists, videos, PDF viewer, and animation studio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = "Open classic studio")
                }
            }
        }
    }

    if (showProfileDialog) {
        var name by remember { mutableStateOf(config.studentDisplayName) }
        var reg by remember { mutableStateOf(config.registrationNumber) }
        var institution by remember { mutableStateOf(config.institutionName) }
        var progName by remember { mutableStateOf(config.programmeName) }
        var progShort by remember { mutableStateOf(config.programmeShortName) }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Student & Degree Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") })
                    OutlinedTextField(value = reg, onValueChange = { reg = it }, label = { Text("Registration Number") })
                    OutlinedTextField(value = institution, onValueChange = { institution = it }, label = { Text("University / Institution") })
                    OutlinedTextField(value = progName, onValueChange = { progName = it }, label = { Text("Degree Programme") })
                    OutlinedTextField(value = progShort, onValueChange = { progShort = it }, label = { Text("Short Title") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateProfile(name, reg)
                    onUpdateProgramme(institution, config.programmeCode, progName, progShort, config.totalYears)
                    showProfileDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showProfileDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCredentialsDialog) {
        var openRouterKey by remember { mutableStateOf(OpenRouterClient.customApiKey ?: "") }
        var geminiKey by remember { mutableStateOf(GeminiClient.customApiKey ?: "") }
        var supaUrl by remember { mutableStateOf(SupabaseClient.projectUrl ?: "") }
        var supaKey by remember { mutableStateOf(SupabaseClient.anonKey ?: "") }
        AlertDialog(
            onDismissRequest = { showCredentialsDialog = false },
            title = { Text("AI & Cloud Configuration") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Recommended: Add OPENROUTER_API_KEY or GEMINI_API_KEY in the AI Studio Secrets panel, or paste a personal fallback key below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = openRouterKey,
                        onValueChange = { openRouterKey = it },
                        label = { Text("OpenRouter API Key (sk-or-v1-...)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("openrouter_api_key_input")
                    )
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Gemini API Key (Optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_api_key_input")
                    )
                    HorizontalDivider()
                    OutlinedTextField(
                        value = supaUrl,
                        onValueChange = { supaUrl = it },
                        label = { Text("Supabase Project URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = supaKey,
                        onValueChange = { supaKey = it },
                        label = { Text("Supabase Anon Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCredentials(geminiKey, openRouterKey, supaUrl, supaKey)
                        Toast.makeText(context, "Configuration saved", Toast.LENGTH_SHORT).show()
                        showCredentialsDialog = false
                    },
                    modifier = Modifier.testTag("save_credentials_button")
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCredentialsDialog = false }) { Text("Cancel") } }
        )
    }
}
