package com.example.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Book
import com.example.data.MediaProgress
import com.example.data.MediaResource
import com.example.data.diagnostics.CrashDiagnostics
import com.example.media.YouTubeUrlParser
import com.example.ui.components.ExoAudioPlayerPanel
import com.example.ui.components.ExoVideoPlayerCard
import com.example.ui.components.YouTubePlayerCard
import com.example.ui.components.formatPlaybackSeconds
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun MediaDashboard(
    book: Book,
    resources: List<MediaResource>,
    allProgress: List<MediaProgress>,
    onLaunchSection: (String) -> Unit,
    onAddResourceClick: () -> Unit,
    onDeleteResource: (MediaResource) -> Unit,
    isDarkMode: Boolean
) {
    val progressMap = remember(allProgress) { allProgress.associateBy { it.resourceId } }

    val totalCount = resources.size
    val avgProgress = if (resources.isNotEmpty()) {
        resources.map { progressMap[it.id]?.progressPercentage ?: 0 }.average().toInt()
    } else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        GlassCard(borderStrokeColor = GoldPrimary) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = book.course.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                )
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = book.description,
                    style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.DarkGray)
                )

                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = GlassBorderGold.copy(alpha = 0.3f), thickness = 1.dp)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Interactive Resources: $totalCount", style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface))
                    Text("Topic Progress: $avgProgress%", style = MaterialTheme.typography.labelMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
                }

                LinearProgressIndicator(
                    progress = { avgProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = GoldPrimary,
                    trackColor = if (isDarkMode) GlassBorderWhite else Color.LightGray
                )
            }
        }

        Text("LEARNING PATHWAYS", style = MaterialTheme.typography.labelMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PathwayCard(
                title = "Written Scanned Notes",
                description = "Original paper annotations, diagram maps, and page-by-page AI tutoring",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                progress = book.completionProgress,
                onClick = { onLaunchSection("scanned_notes") }
            )

            val audioCount = resources.count { it.type == "Audio" }
            PathwayCard(
                title = "Audio Lessons & Playlist",
                description = "Listen to lecture recordings with custom playlist controls ($audioCount lectures)",
                icon = Icons.Default.Headset,
                progress = calculateCategoryProgress(resources, progressMap, "Audio"),
                onClick = { onLaunchSection("audio_list") }
            )

            val videoCount = resources.count { it.type == "Video" || it.type == "YouTube" }
            val videoAvg = listOfNotNull(
                resources.filter { it.type == "Video" }.takeIf { it.isNotEmpty() }?.let { calculateCategoryProgress(resources, progressMap, "Video") },
                resources.filter { it.type == "YouTube" }.takeIf { it.isNotEmpty() }?.let { calculateCategoryProgress(resources, progressMap, "YouTube") }
            ).takeIf { it.isNotEmpty() }?.average()?.toInt() ?: 0

            PathwayCard(
                title = "Video Classes & YouTube",
                description = "MP4 classes and embedded YouTube clips ($videoCount videos)",
                icon = Icons.Default.VideoLibrary,
                progress = videoAvg,
                onClick = { onLaunchSection("video_list") }
            )

            val pdfCount = resources.count { it.type == "PDF" || it.type == "Document" }
            PathwayCard(
                title = "PDF Documents & Slides",
                description = "Lecture slides, field guides, and reference materials ($pdfCount resources)",
                icon = Icons.AutoMirrored.Filled.LibraryBooks,
                progress = calculateCategoryProgress(resources, progressMap, "PDF"),
                onClick = { onLaunchSection("pdf_list") }
            )

            PathwayCard(
                title = "Interactive AI Animations & Studio",
                description = "2D canvas simulations, DNA helix, orbital physics, and algorithm motion visualizer",
                icon = Icons.Default.Animation,
                progress = 100,
                onClick = { onLaunchSection("animation_studio") }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CONTENT CREATOR PORTAL", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
            Button(
                onClick = onAddResourceClick,
                colors = ButtonDefaults.buttonColors(containerColor = GlassPanelLight),
                border = BorderStroke(1.dp, GlassBorderGold)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("+ ADD MATERIAL", color = GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }
    }
}

private fun calculateCategoryProgress(resources: List<MediaResource>, progressMap: Map<Int, MediaProgress>, type: String): Int {
    val list = resources.filter { it.type == type }
    if (list.isEmpty()) return 0
    return list.map { progressMap[it.id]?.progressPercentage ?: 0 }.average().toInt()
}

@Composable
fun PathwayCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    progress: Int,
    onClick: () -> Unit
) {
    val isDarkMode = MaterialTheme.colorScheme.background == ObsidianDark
    GlassCard(
        borderStrokeColor = GlassBorderGold.copy(alpha = 0.4f),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(GoldPrimary.copy(alpha = 0.12f), CircleShape)
                    .border(1.dp, GoldPrimary.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(24.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(description, style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(1.5.dp)),
                        color = GoldPrimary,
                        trackColor = if (isDarkMode) GlassBorderWhite else Color.LightGray
                    )
                    Text("$progress%", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

// --- MEDIA3 EXOPLAYER AUDIO PLAYLIST SYSTEM ---

@Composable
fun AudioPlaylistPlayer(
    book: Book,
    resources: List<MediaResource>,
    allProgress: List<MediaProgress>,
    viewModel: StudyViewModel,
    onBack: () -> Unit
) {
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val audioResources = remember(resources) { resources.filter { it.type == "Audio" } }
    val progressMap = remember(allProgress) { allProgress.associateBy { it.resourceId } }

    var selectedIndex by remember { mutableIntStateOf(-1) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatOne by remember { mutableStateOf(false) }

    val selectedAudio = audioResources.getOrNull(selectedIndex)

    fun advanceNext() {
        if (audioResources.isEmpty()) return
        selectedIndex = if (shuffleEnabled && audioResources.size > 1) {
            (audioResources.indices - selectedIndex).random()
        } else if (selectedIndex + 1 < audioResources.size) {
            selectedIndex + 1
        } else {
            selectedIndex
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = GoldPrimary)
                }
                Text("AUDIO LECTURES", style = MaterialTheme.typography.titleMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
            }
            if (audioResources.isNotEmpty()) {
                TextButton(onClick = { selectedIndex = 0 }) {
                    Text("Play All", color = GoldPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (audioResources.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "No audio lectures uploaded. Add MP3, M4A, WAV, AAC, or OGG files in the Creator Portal.",
                    color = if (isDarkMode) TextMediumContrast else Color.Gray
                )
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(audioResources.indices.toList(), key = { audioResources[it].id }) { idx ->
                    val audio = audioResources[idx]
                    val progress = progressMap[audio.id]
                    val isCurrent = selectedIndex == idx
                    val cardBorder = if (isCurrent) GoldPrimary else GlassBorderGold.copy(alpha = 0.3f)

                    GlassCard(borderStrokeColor = cardBorder, onClick = { selectedIndex = idx }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(
                                imageVector = if (isCurrent) Icons.Default.GraphicEq else Icons.Default.PlayCircle,
                                contentDescription = null,
                                tint = GoldPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(audio.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                val resumeSec = progress?.lastPositionSeconds ?: 0
                                val label = if (resumeSec > 0) "Continue from ${formatPlaybackSeconds(resumeSec)}" else "Ready to play"
                                Text(label, style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                            }
                            Text("${progress?.progressPercentage ?: 0}%", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            selectedAudio?.let { audio ->
                val path = audio.fileUrl ?: audio.externalUrl.orEmpty()
                val savedPos = progressMap[audio.id]?.lastPositionSeconds ?: 0
                ExoAudioPlayerPanel(
                    mediaPathOrUrl = path,
                    title = audio.title,
                    subtitle = "${book.title} · ${audio.description}".trim(' ', '·'),
                    initialPositionSeconds = savedPos,
                    hasPrevious = selectedIndex > 0,
                    hasNext = selectedIndex < audioResources.lastIndex,
                    shuffleEnabled = shuffleEnabled,
                    repeatOne = repeatOne,
                    onPrevious = { if (selectedIndex > 0) selectedIndex-- },
                    onNext = { advanceNext() },
                    onToggleShuffle = { shuffleEnabled = !shuffleEnabled },
                    onToggleRepeat = { repeatOne = !repeatOne },
                    onTrackEnded = {
                        if (selectedIndex < audioResources.lastIndex || shuffleEnabled) {
                            advanceNext()
                        }
                    },
                    onProgressChanged = { pct, posSec ->
                        viewModel.updateMediaProgress(audio.id, pct, posSec)
                    }
                )
            }
        }
    }
}

// --- MEDIA3 EXOPLAYER VIDEO & RELIABLE YOUTUBE PLAYER ---

@Composable
fun VideoClassPlayer(
    book: Book,
    resources: List<MediaResource>,
    allProgress: List<MediaProgress>,
    viewModel: StudyViewModel,
    onBack: () -> Unit
) {
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val videoResources = remember(resources) { resources.filter { it.type == "Video" || it.type == "YouTube" } }
    val progressMap = remember(allProgress) { allProgress.associateBy { it.resourceId } }

    var selectedVideo by remember { mutableStateOf<MediaResource?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = GoldPrimary)
            }
            Text("VIDEO CLASSES", style = MaterialTheme.typography.titleMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
        }

        if (videoResources.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "No videos uploaded. Add MP4 files or YouTube links in the Creator Portal.",
                    color = if (isDarkMode) TextMediumContrast else Color.Gray
                )
            }
        } else {
            selectedVideo?.let { video ->
                val progress = progressMap[video.id]
                if (video.type == "YouTube") {
                    val source = video.externalUrl ?: video.youtubeVideoId.orEmpty()
                    YouTubePlayerCard(
                        rawUrlOrId = source,
                        title = video.title,
                        isCompleted = (progress?.progressPercentage ?: 0) >= 90,
                        onMarkCompleted = {
                            val nextPct = if ((progress?.progressPercentage ?: 0) >= 90) 0 else 100
                            viewModel.updateMediaProgress(video.id, nextPct, 0)
                        }
                    )
                } else {
                    val path = video.fileUrl ?: video.externalUrl.orEmpty()
                    ExoVideoPlayerCard(
                        mediaPathOrUrl = path,
                        title = video.title,
                        initialPositionSeconds = progress?.lastPositionSeconds ?: 0,
                        onProgressChanged = { pct, posSec ->
                            viewModel.updateMediaProgress(video.id, pct, posSec)
                        }
                    )
                }

                Text(video.title, fontWeight = FontWeight.Bold, color = GoldPrimary)
                if (video.description.isNotBlank()) {
                    Text(video.description, style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                }
                HorizontalDivider(color = GlassBorderGold.copy(alpha = 0.3f), thickness = 1.dp)
            }

            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(videoResources, key = { it.id }) { video ->
                    val progress = progressMap[video.id]
                    val isCurrent = selectedVideo?.id == video.id
                    val cardBorder = if (isCurrent) GoldPrimary else GlassBorderGold.copy(alpha = 0.3f)

                    GlassCard(borderStrokeColor = cardBorder, onClick = { selectedVideo = video }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(
                                imageVector = if (video.type == "YouTube") Icons.Default.SmartDisplay else Icons.Default.VideoCall,
                                tint = GoldPrimary,
                                contentDescription = null
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(video.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text("Lesson · ${video.type}", style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                            }
                            Text("${progress?.progressPercentage ?: 0}%", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}

// --- BACKGROUND-THREAD, MEMORY-SAFE OFFLINE PDF READER ---

@Composable
fun InAppPdfReader(
    book: Book,
    resources: List<MediaResource>,
    allProgress: List<MediaProgress>,
    viewModel: StudyViewModel,
    onBack: () -> Unit
) {
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val pdfResources = remember(resources) { resources.filter { it.type == "PDF" || it.type == "Document" } }
    val progressMap = remember(allProgress) { allProgress.associateBy { it.resourceId } }

    var selectedPdf by remember { mutableStateOf<MediaResource?>(null) }
    var pageNumber by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var pdfBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRenderingPage by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            pdfBitmap?.recycle()
            pdfBitmap = null
        }
    }

    LaunchedEffect(selectedPdf, pageNumber) {
        val pdf = selectedPdf ?: return@LaunchedEffect
        val path = pdf.fileUrl
        if (path.isNullOrBlank() || !File(path).exists()) {
            pdfBitmap?.recycle()
            pdfBitmap = null
            return@LaunchedEffect
        }
        isRenderingPage = true
        val renderResult = withContext(Dispatchers.IO) {
            try {
                ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        val count = renderer.pageCount.coerceAtLeast(1)
                        val targetIdx = (pageNumber - 1).coerceIn(0, count - 1)
                        renderer.openPage(targetIdx).use { page ->
                            val aspect = if (page.width > 0) page.height.toFloat() / page.width.toFloat() else 1.414f
                            val width = (page.width * 2).coerceIn(480, 1240)
                            val height = (width * aspect).toInt().coerceIn(500, 1900)
                            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
                            Canvas(bmp).drawColor(AndroidColor.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            Pair(count, bmp)
                        }
                    }
                }
            } catch (e: Exception) {
                CrashDiagnostics.record("MEDIA_PLAYER", "PDF page render error", severity = "WARN", throwable = e)
                null
            }
        }
        val oldBitmap = pdfBitmap
        if (renderResult != null) {
            totalPages = renderResult.first
            pdfBitmap = renderResult.second
        } else {
            pdfBitmap = null
        }
        if (oldBitmap != null && oldBitmap !== pdfBitmap) {
            oldBitmap.recycle()
        }
        isRenderingPage = false
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = GoldPrimary)
            }
            Text("PDF LECTURE SLIDES", style = MaterialTheme.typography.titleMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
        }

        if (pdfResources.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No PDF documents added. Upload files in the Creator Portal.", color = if (isDarkMode) TextMediumContrast else Color.Gray)
            }
        } else {
            selectedPdf?.let { pdf ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.5f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, GoldPrimary, RoundedCornerShape(12.dp))
                        .padding(8.dp)
                ) {
                    val currentBmp = pdfBitmap
                    when {
                        isRenderingPage -> {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = GoldPrimary)
                        }
                        currentBmp != null && !currentBmp.isRecycled -> {
                            Image(
                                bitmap = currentBmp.asImageBitmap(),
                                contentDescription = "PDF Page $pageNumber",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(imageVector = Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = ObsidianDark, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Could not render PDF page offline.", color = ObsidianDark)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = pageNumber > 1, onClick = { pageNumber-- }) {
                        Text("← PREV", color = GoldPrimary, fontWeight = FontWeight.Bold)
                    }
                    Text("PAGE $pageNumber OF $totalPages", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    TextButton(enabled = pageNumber < totalPages, onClick = { pageNumber++ }) {
                        Text("NEXT →", color = GoldPrimary, fontWeight = FontWeight.Bold)
                    }
                }

                LaunchedEffect(pdf.id, pageNumber, totalPages) {
                    val progress = ((pageNumber.toFloat() / totalPages.coerceAtLeast(1).toFloat()) * 100).toInt().coerceIn(0, 100)
                    viewModel.updateMediaProgress(pdf.id, progress, 0, pageNumber)
                }

                Text(pdf.title, fontWeight = FontWeight.Bold, color = GoldPrimary)
                HorizontalDivider(color = GlassBorderGold.copy(alpha = 0.3f), thickness = 1.dp)
            }

            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(pdfResources, key = { it.id }) { pdf ->
                    val progress = progressMap[pdf.id]
                    val isCurrent = selectedPdf?.id == pdf.id
                    val cardBorder = if (isCurrent) GoldPrimary else GlassBorderGold.copy(alpha = 0.3f)

                    GlassCard(borderStrokeColor = cardBorder, onClick = {
                        selectedPdf = pdf
                        pageNumber = progress?.lastPage ?: 1
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(imageVector = Icons.Default.PictureAsPdf, tint = GoldPrimary, contentDescription = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pdf.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text("PDF Guide · Resume Page ${progress?.lastPage ?: 1}", style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                            }
                            Text("${progress?.progressPercentage ?: 0}%", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}

// --- RESOURCE UPLOAD FORM ---

@Composable
fun AddResourceForm(
    book: Book,
    viewModel: StudyViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Audio") }
    var externalUrl by remember { mutableStateOf("") }
    var youtubeInput by remember { mutableStateOf("") }
    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileName by remember { mutableStateOf("") }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedFileUri = uri
            selectedFileName = "File attached successfully"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = GoldPrimary)
            }
            Text("+ ADD STUDY MATERIAL", style = MaterialTheme.typography.titleMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
        }

        Text("RESOURCE CATEGORY TYPE", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
        val typesList = listOf("Audio", "Video", "YouTube", "PDF", "Document", "External")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(typesList) { t ->
                val active = type == t
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) GoldPrimary else GlassPanelLight)
                        .border(1.dp, GoldPrimary, RoundedCornerShape(8.dp))
                        .clickable { type = t; selectedFileUri = null; selectedFileName = "" }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(t, fontWeight = FontWeight.Bold, color = if (active) ObsidianDark else GoldPrimary, fontSize = 11.sp)
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Resource Title (e.g. Lesson 1)", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary, unfocusedBorderColor = GlassBorderGold, focusedTextColor = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Short Description / Lecture Notes", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary, unfocusedBorderColor = GlassBorderGold, focusedTextColor = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.fillMaxWidth(),
            maxLines = 3
        )

        if (type == "YouTube") {
            OutlinedTextField(
                value = youtubeInput,
                onValueChange = { youtubeInput = it },
                label = { Text("YouTube Link (watch, youtu.be, shorts, playlist) or Video ID", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary, unfocusedBorderColor = GlassBorderGold, focusedTextColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth()
            )
            val preview = remember(youtubeInput) { YouTubeUrlParser.parse(youtubeInput) }
            if (youtubeInput.isNotBlank()) {
                Text(
                    text = if (preview.isValid) {
                        "Detected Video: ${preview.videoId ?: "Playlist ${preview.playlistId}"}"
                    } else {
                        "Enter a valid YouTube link or 11-character video ID"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (preview.isValid) StatusMasteredGreen else StatusNeedsHelpRed
                )
            }
        } else if (type == "External") {
            OutlinedTextField(
                value = externalUrl,
                onValueChange = { externalUrl = it },
                label = { Text("External URL Web Link", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary, unfocusedBorderColor = GlassBorderGold, focusedTextColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Text("LOCAL FILE ARCHIVES", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
            Button(
                onClick = {
                    val mime = when (type) {
                        "PDF" -> arrayOf("application/pdf")
                        "Audio" -> arrayOf("audio/*")
                        "Video" -> arrayOf("video/*")
                        else -> arrayOf("*/*")
                    }
                    filePickerLauncher.launch(mime)
                },
                colors = ButtonDefaults.buttonColors(containerColor = GlassPanelLight),
                border = BorderStroke(1.dp, GoldPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = Icons.Default.CloudUpload, contentDescription = null, tint = GoldPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Select Local $type File", color = GoldPrimary, fontWeight = FontWeight.Bold)
            }
            if (selectedFileName.isNotEmpty()) {
                Text(selectedFileName, color = StatusMasteredGreen, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = {
                if (title.isBlank()) {
                    Toast.makeText(context, "Title is required", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                val parsedYt = if (type == "YouTube") YouTubeUrlParser.parse(youtubeInput) else null
                if (type == "YouTube" && parsedYt?.isValid != true) {
                    Toast.makeText(context, "Enter a valid YouTube link or video ID", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                viewModel.addMediaResource(
                    bookId = book.id,
                    title = title.trim(),
                    description = description.trim(),
                    type = type,
                    externalUrl = if (type == "YouTube") youtubeInput.trim() else externalUrl.ifBlank { null },
                    youtubeVideoId = parsedYt?.videoId,
                    fileUri = selectedFileUri,
                    context = context
                )
                Toast.makeText(context, "Learning Resource added successfully!", Toast.LENGTH_SHORT).show()
                onBack()
            },
            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianDark),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("SAVE LEARNING MATERIAL", fontWeight = FontWeight.Bold)
        }
    }
}
