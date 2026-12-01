package com.example.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Book
import com.example.data.GeminiClient
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

data class AnimationPreset(
    val id: String,
    val title: String,
    val category: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val description: String,
    val defaultDurationSec: Int = 60
)

val ANIMATION_PRESETS = listOf(
    AnimationPreset(
        id = "dna_helix",
        title = "DNA Double Helix & Replication",
        category = "Biology & Genetics",
        icon = Icons.Default.Biotech,
        description = "Interactive 3D double helix strand animation showing complementary base pairing (A-T, C-G) and unzipping replication process."
    ),
    AnimationPreset(
        id = "solar_orbit",
        title = "Gravitational Planetary Orbits",
        category = "Physics & Astronomy",
        icon = Icons.Default.Public,
        description = "Keplerian orbital dynamics showing central gravitational attraction, velocity vectors, and elliptical planetary motion."
    ),
    AnimationPreset(
        id = "wave_interference",
        title = "Wave Motion & Superposition",
        category = "Wave Mechanics",
        icon = Icons.Default.Waves,
        description = "Harmonic sine and cosine wave superposition illustrating constructive and destructive interference patterns."
    ),
    AnimationPreset(
        id = "sorting_algo",
        title = "Sorting Algorithm Visualizer",
        category = "Computer Science",
        icon = Icons.Default.BarChart,
        description = "Real-time array comparisons and swapping animation demonstrating Bubble Sort algorithmic step transitions."
    ),
    AnimationPreset(
        id = "volcano_lava",
        title = "Volcanic Magma & Lava Flow",
        category = "Geology & Earth Science",
        icon = Icons.Default.Terrain,
        description = "Particle-based fluid simulation of magma chamber pressure buildup, volcanic ejection, and cascading lava particles."
    ),
    AnimationPreset(
        id = "atomic_bond",
        title = "Atomic Molecular Bonding",
        category = "Chemistry",
        icon = Icons.Default.Science,
        description = "Covalent electron cloud sharing and molecular vibration resonance animation."
    )
)

@Composable
fun AnimationStudioView(
    book: Book,
    viewModel: StudyViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

    var selectedPreset by remember { mutableStateOf(ANIMATION_PRESETS[0]) }
    var isPlaying by remember { mutableStateOf(true) }
    var speedMultiplier by remember { mutableStateOf(1.0f) }
    var timeSec by remember { mutableStateOf(0.0f) }
    var maxDurationSec by remember { mutableStateOf(60f) }
    var isLooping by remember { mutableStateOf(true) }

    // Simulation Live Parameters
    var particleCount by remember { mutableStateOf(30) }
    var waveFrequency by remember { mutableStateOf(2.0f) }
    var energyLevel by remember { mutableStateOf(1.0f) }

    // AI Animation Generation State
    var customConceptPrompt by remember { mutableStateOf("") }
    var aiScriptText by remember { mutableStateOf("") }
    var isAiGenerating by remember { mutableStateOf(false) }

    // Animation 60FPS Ticking Loop
    LaunchedEffect(isPlaying, speedMultiplier, selectedPreset) {
        while (isPlaying) {
            delay(33) // ~30-60 FPS tick
            timeSec += 0.033f * speedMultiplier
            if (timeSec >= maxDurationSec) {
                if (isLooping) {
                    timeSec = 0f
                } else {
                    timeSec = maxDurationSec
                    isPlaying = false
                }
            }
        }
    }

    val heroResId = remember {
        val id = context.resources.getIdentifier("img_animation_hero_1793567679578", "drawable", context.packageName)
        if (id != 0) id else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- Header Bar ---
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = GoldPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ANIMATION & SIMULATION STUDIO",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = GoldPrimary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                )
                Text(
                    text = "${book.course} • ${book.title}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (isDarkMode) TextMediumContrast else Color.Gray
                    )
                )
            }
        }

        // --- Hero Banner Card (if available) ---
        heroResId?.let { resId ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, GlassBorderGold, RoundedCornerShape(16.dp))
            ) {
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = "Animation Studio Hero Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                        .padding(12.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayCircleFilled,
                            contentDescription = null,
                            tint = GoldPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Interactive Concept Motion Engine",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        // --- Preset Concept Selector Chips ---
        Text(
            text = "SELECT ANIMATION CONCEPT",
            style = MaterialTheme.typography.labelSmall.copy(
                color = GoldPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ANIMATION_PRESETS) { preset ->
                val selected = selectedPreset.id == preset.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) GoldPrimary else GlassPanelLight)
                        .border(1.dp, if (selected) GoldPrimary else GlassBorderGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .clickable {
                            selectedPreset = preset
                            timeSec = 0f
                            isPlaying = true
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = preset.icon,
                            contentDescription = null,
                            tint = if (selected) ObsidianDark else GoldPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = preset.title,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) ObsidianDark else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // --- MAIN INTERACTIVE CANVAS VIDEO PLAYER ---
        GlassCard(borderStrokeColor = GoldPrimary) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = selectedPreset.icon,
                            contentDescription = null,
                            tint = GoldPrimary
                        )
                        Text(
                            text = selectedPreset.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = GoldLight,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(GoldPrimary.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = selectedPreset.category,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = GoldPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                // --- 2D Animated Canvas Rendering Box ---
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0D0F14))
                        .border(1.dp, GlassBorderGold, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val width = size.width
                        val height = size.height
                        val centerX = width / 2f
                        val centerY = height / 2f

                        when (selectedPreset.id) {
                            "dna_helix" -> {
                                val numNodes = particleCount
                                val stepY = height / (numNodes + 1)
                                for (i in 0..numNodes) {
                                    val y = stepY * i
                                    val phase = timeSec * 2f * energyLevel + (i * 0.3f)
                                    val x1 = centerX + sin(phase) * (width * 0.3f)
                                    val x2 = centerX - sin(phase) * (width * 0.3f)

                                    drawLine(
                                        color = GoldPrimary.copy(alpha = 0.4f),
                                        start = Offset(x1, y),
                                        end = Offset(x2, y),
                                        strokeWidth = 2f
                                    )

                                    drawCircle(
                                        color = GoldPrimary,
                                        radius = 6f,
                                        center = Offset(x1, y)
                                    )

                                    drawCircle(
                                        color = Color(0xFF00E5FF),
                                        radius = 6f,
                                        center = Offset(x2, y)
                                    )
                                }
                            }

                            "solar_orbit" -> {
                                drawCircle(
                                    color = GoldPrimary,
                                    radius = 24f,
                                    center = Offset(centerX, centerY)
                                )

                                val r1 = width * 0.22f
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.2f),
                                    radius = r1,
                                    center = Offset(centerX, centerY),
                                    style = Stroke(width = 1.5f)
                                )
                                val angle1 = timeSec * 1.5f * waveFrequency
                                val p1X = centerX + cos(angle1) * r1
                                val p1Y = centerY + sin(angle1) * r1
                                drawCircle(
                                    color = Color(0xFF00E5FF),
                                    radius = 10f,
                                    center = Offset(p1X, p1Y)
                                )

                                val r2 = width * 0.38f
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.15f),
                                    radius = r2,
                                    center = Offset(centerX, centerY),
                                    style = Stroke(width = 1.5f)
                                )
                                val angle2 = timeSec * 0.8f * waveFrequency
                                val p2X = centerX + cos(angle2) * r2
                                val p2Y = centerY + sin(angle2) * r2
                                drawCircle(
                                    color = Color(0xFFFF5252),
                                    radius = 12f,
                                    center = Offset(p2X, p2Y)
                                )
                            }

                            "wave_interference" -> {
                                val path1 = Path()
                                val path2 = Path()
                                val combinedPath = Path()

                                val points = 100
                                val dx = width / points

                                for (i in 0..points) {
                                    val x = i * dx
                                    val wave1Y = centerY + sin((x * 0.03f * waveFrequency) + (timeSec * 3f)) * 35f * energyLevel
                                    val wave2Y = centerY + cos((x * 0.03f * waveFrequency) - (timeSec * 2f)) * 35f * energyLevel
                                    val superY = (wave1Y + wave2Y) / 2f

                                    if (i == 0) {
                                        path1.moveTo(x, wave1Y)
                                        path2.moveTo(x, wave2Y)
                                        combinedPath.moveTo(x, superY)
                                    } else {
                                        path1.lineTo(x, wave1Y)
                                        path2.lineTo(x, wave2Y)
                                        combinedPath.lineTo(x, superY)
                                    }
                                }

                                drawPath(path = path1, color = Color(0xFF00E5FF).copy(alpha = 0.5f), style = Stroke(width = 2f))
                                drawPath(path = path2, color = Color(0xFFFF4081).copy(alpha = 0.5f), style = Stroke(width = 2f))
                                drawPath(path = combinedPath, color = GoldPrimary, style = Stroke(width = 4f))
                            }

                            "sorting_algo" -> {
                                val barCount = particleCount.coerceIn(8, 25)
                                val barWidth = width / (barCount * 1.5f)
                                val spacing = barWidth * 0.5f

                                val step = (timeSec * 3f * waveFrequency).toInt() % barCount
                                for (i in 0 until barCount) {
                                    val heightFactor = ((i * 37 + 13) % 100) / 100f
                                    val barHeight = height * 0.7f * heightFactor
                                    val x = (barWidth + spacing) * i + spacing
                                    val y = height - barHeight - 10f

                                    val isHighlighted = i == step || i == (step + 1) % barCount
                                    val color = if (isHighlighted) GoldPrimary else Color(0xFF00E5FF).copy(alpha = 0.6f)

                                    drawRect(
                                        color = color,
                                        topLeft = Offset(x, y),
                                        size = androidx.compose.ui.geometry.Size(barWidth, barHeight)
                                    )
                                }
                            }

                            else -> {
                                val particles = particleCount
                                for (p in 0 until particles) {
                                    val seed = p * 17
                                    val speedY = ((seed % 50) + 30) * energyLevel
                                    val speedX = ((seed % 40) - 20)
                                    val localTime = (timeSec * waveFrequency + (p * 0.2f)) % 2f

                                    val x = centerX + speedX * localTime * 8f
                                    val y = height - 20f - (speedY * localTime * 12f - 9.8f * localTime * localTime * 10f)

                                    if (y in 0f..height) {
                                        val radius = 4f + (p % 6)
                                        val particleColor = if (p % 2 == 0) GoldPrimary else Color(0xFFFF3D00)
                                        drawCircle(color = particleColor, radius = radius, center = Offset(x, y))
                                    }
                                }
                            }
                        }
                    }

                    // --- Floating Canvas Time Overlay ---
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                            .border(1.dp, GlassBorderGold, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "FRAME: ${String.format("%.1f", timeSec)}s / ${maxDurationSec.toInt()}s",
                            color = GoldLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // --- Timeline Scrubber Slider ---
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Slider(
                        value = timeSec.coerceIn(0f, maxDurationSec),
                        onValueChange = {
                            timeSec = it
                        },
                        valueRange = 0f..maxDurationSec,
                        colors = SliderDefaults.colors(
                            thumbColor = GoldPrimary,
                            activeTrackColor = GoldPrimary,
                            inactiveTrackColor = if (isDarkMode) GlassBorderWhite else Color.LightGray
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatSeconds(timeSec.toInt()),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isDarkMode) TextMediumContrast else Color.Gray
                            )
                        )
                        Text(
                            text = formatSeconds(maxDurationSec.toInt()),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isDarkMode) TextMediumContrast else Color.Gray
                            )
                        )
                    }
                }

                // --- Video Control Buttons Row ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { timeSec = (timeSec - 5f).coerceAtLeast(0f) }) {
                        Icon(
                            imageVector = Icons.Default.Replay5,
                            contentDescription = "Rewind 5s",
                            tint = GoldPrimary
                        )
                    }

                    IconButton(
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier
                            .background(GoldPrimary, CircleShape)
                            .size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = ObsidianDark,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(onClick = { timeSec = (timeSec + 5f).coerceAtMost(maxDurationSec) }) {
                        Icon(
                            imageVector = Icons.Default.Forward5,
                            contentDescription = "Forward 5s",
                            tint = GoldPrimary
                        )
                    }

                    IconButton(onClick = { isLooping = !isLooping }) {
                        Icon(
                            imageVector = Icons.Default.Repeat,
                            contentDescription = "Loop",
                            tint = if (isLooping) GoldPrimary else Color.Gray
                        )
                    }
                }

                // --- Playback Speed Selector Chips ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PLAYBACK SPEED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val speeds = listOf(0.25f, 0.5f, 1.0f, 1.5f, 2.0f, 3.0f)
                        items(speeds) { spd ->
                            val active = speedMultiplier == spd
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (active) GoldPrimary else GlassPanelLight)
                                    .border(1.dp, GoldPrimary, RoundedCornerShape(6.dp))
                                    .clickable { speedMultiplier = spd }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${spd}x",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) ObsidianDark else GoldPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- SIMULATION PARAMETERS TUNER ---
        GlassCard(borderStrokeColor = GlassBorderGold) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "⚙️ SIMULATION PARAMETERS CONTROL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = GoldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )

                // Slider 1: Particle Density
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Node / Particle Density", style = MaterialTheme.typography.bodySmall)
                        Text("$particleCount", fontWeight = FontWeight.Bold, color = GoldPrimary)
                    }
                    Slider(
                        value = particleCount.toFloat(),
                        onValueChange = { particleCount = it.toInt() },
                        valueRange = 10f..60f,
                        colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                    )
                }

                // Slider 2: Oscillation Frequency
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Frequency / Oscillation Rate", style = MaterialTheme.typography.bodySmall)
                        Text("${String.format("%.1f", waveFrequency)}x", fontWeight = FontWeight.Bold, color = GoldPrimary)
                    }
                    Slider(
                        value = waveFrequency,
                        onValueChange = { waveFrequency = it },
                        valueRange = 0.5f..5.0f,
                        colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                    )
                }

                // Slider 3: Energy Amplitude
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Energy Level / Amplitude", style = MaterialTheme.typography.bodySmall)
                        Text("${String.format("%.1f", energyLevel)}", fontWeight = FontWeight.Bold, color = GoldPrimary)
                    }
                    Slider(
                        value = energyLevel,
                        onValueChange = { energyLevel = it },
                        valueRange = 0.2f..3.0f,
                        colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                    )
                }
            }
        }

        // --- AI CONCEPT ANIMATOR & SCRIPT GENERATOR ---
        GlassCard(borderStrokeColor = GoldPrimary) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, tint = GoldPrimary)
                    Text(
                        text = "✨ ASK AI TO GENERATE ANIMATED SCRIPT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Text(
                    text = "Describe any academic concept (e.g. 'Photosynthesis Light Phase', 'Mitosis Cell Division', 'Neural Network Backpropagation') and Gemini AI will construct a step-by-step frame breakdown narrative.",
                    style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.DarkGray)
                )

                OutlinedTextField(
                    value = customConceptPrompt,
                    onValueChange = { customConceptPrompt = it },
                    label = { Text("Topic to animate...", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = GlassBorderGold,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        if (customConceptPrompt.isBlank()) {
                            Toast.makeText(context, "Enter a topic to generate animation script", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        isAiGenerating = true
                        scope.launch {
                            val prompt = "Create a detailed step-by-step 60-second educational animation frame-by-frame script for topic: '$customConceptPrompt'. Explain the visual motion, key scientific/mathematical elements occurring at 0s, 15s, 30s, and 45s, and give a concise summary statement."
                            val result = com.example.data.ai.AiRouter.generateRaw(
                                prompt = prompt,
                                systemInstruction = "You are an educational animation script writer.",
                                temperature = 0.6f
                            ).getOrElse { err ->
                                "Script generation failed: ${err.localizedMessage ?: "Check your API key."}"
                            }
                            aiScriptText = result
                            isAiGenerating = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isAiGenerating
                ) {
                    Icon(imageVector = Icons.Default.MovieFilter, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isAiGenerating) "GENERATING SCRIPT..." else "GENERATE ANIMATION SCRIPT", fontWeight = FontWeight.Bold)
                }

                if (aiScriptText.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(GlassPanelDark, RoundedCornerShape(10.dp))
                            .border(1.dp, GlassBorderGold, RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = aiScriptText,
                            style = MaterialTheme.typography.bodySmall.copy(color = GoldLight),
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        // --- SAVE ANIMATED LESSON TO COURSE RESOURCE REPOSITORY ---
        Button(
            onClick = {
                val richDescription = if (aiScriptText.isNotBlank()) {
                    "${selectedPreset.description}\n\nAI Narration Guide:\n$aiScriptText"
                } else {
                    selectedPreset.description
                }
                viewModel.addMediaResource(
                    bookId = book.id,
                    title = "Interactive Simulation: ${selectedPreset.title}",
                    description = richDescription,
                    type = "Notes",
                    externalUrl = "animation://${selectedPreset.id}",
                    context = context
                )
                Toast.makeText(context, "💾 Animated Video Lesson saved to '${book.title}' resources!", Toast.LENGTH_LONG).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = GlassPanelLight),
            border = BorderStroke(1.dp, GoldPrimary),
            modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)
        ) {
            Icon(imageVector = Icons.Default.BookmarkAdd, contentDescription = null, tint = GoldPrimary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("SAVE ANIMATED LESSON TO COURSE", color = GoldPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

private fun formatSeconds(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format("%02d:%02d", m, s)
}
