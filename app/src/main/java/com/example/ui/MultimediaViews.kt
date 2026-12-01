package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.Book
import com.example.data.MediaProgress
import com.example.data.MediaResource
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    
    // Calculate overall stats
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
        // Topic Overview Gold Card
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

        // Quick Launch Grid Categories
        Text("LEARNING PATHWAYS", style = MaterialTheme.typography.labelMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
        
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PathwayCard(
                title = "Written Scanned Notes",
                description = "Original paper annotations, diagram maps, and page-by-page AI tutoring",
                icon = Icons.Default.MenuBook,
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
            PathwayCard(
                title = "Video Classes & YouTube",
                description = "MP4 classes and embedded YouTube clips ($videoCount videos)",
                icon = Icons.Default.VideoLibrary,
                progress = (calculateCategoryProgress(resources, progressMap, "Video") + calculateCategoryProgress(resources, progressMap, "YouTube")) / 2,
                onClick = { onLaunchSection("video_list") }
            )

            val pdfCount = resources.count { it.type == "PDF" || it.type == "Document" }
            PathwayCard(
                title = "PDF Documents & slides",
                description = "Lecture slides, field guides, and reference materials ($pdfCount resources)",
                icon = Icons.Default.LibraryBooks,
                progress = calculateCategoryProgress(resources, progressMap, "PDF"),
                onClick = { onLaunchSection("pdf_list") }
            )

            PathwayCard(
                title = "Interactive AI Animations & Studio",
                description = "2D canvas simulations, DNA helix, orbital physics, and algorithm motion video visualizer",
                icon = Icons.Default.Animation,
                progress = 100,
                onClick = { onLaunchSection("animation_studio") }
            )
        }

        // Admin Management Actions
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
                Text("＋ ADD MATERIAL", color = GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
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

// --- NATIVE PHYSICAL AUDIO PLAYER & PLAYLIST SYSTEM ---

@Composable
fun AudioPlaylistPlayer(
    book: Book,
    resources: List<MediaResource>,
    allProgress: List<MediaProgress>,
    viewModel: StudyViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val audioResources = remember(resources) { resources.filter { it.type == "Audio" } }
    val progressMap = remember(allProgress) { allProgress.associateBy { it.resourceId } }

    var selectedAudio by remember { mutableStateOf<MediaResource?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionSec by remember { mutableStateOf(0) }
    var durationSec by remember { mutableStateOf(1) }

    // Helper to safety clean/release player
    fun releasePlayer() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        mediaPlayer = null
        isPlaying = false
    }

    // Audio Playback Listener loop
    LaunchedEffect(isPlaying) {
        while (isPlaying && mediaPlayer != null) {
            delay(1000)
            try {
                mediaPlayer?.let { player ->
                    if (player.isPlaying) {
                        val currentPos = player.currentPosition / 1000
                        positionSec = currentPos
                        selectedAudio?.let {
                            val percentage = ((currentPos.toFloat() / durationSec.toFloat()) * 100).toInt().coerceIn(0, 100)
                            viewModel.updateMediaProgress(it.id, percentage, currentPos)
                        }
                    }
                }
            } catch (e: Exception) {
                isPlaying = false
            }
        }
    }

    // Initialize MediaPlayer when a different audio selection is made
    LaunchedEffect(selectedAudio) {
        releasePlayer()
        selectedAudio?.let { audio ->
            val path = audio.fileUrl ?: audio.externalUrl
            if (!path.isNullOrBlank()) {
                try {
                    val player = MediaPlayer().apply {
                        setDataSource(path)
                        prepare()
                        val savedProgress = progressMap[audio.id]
                        val startPos = savedProgress?.lastPositionSeconds ?: 0
                        seekTo(startPos * 1000)
                        positionSec = startPos
                        durationSec = duration.coerceAtLeast(1000) / 1000
                    }
                    mediaPlayer = player
                    player.start()
                    isPlaying = true
                } catch (e: Exception) {
                    Toast.makeText(context, "Playback error: Check audio file format or link.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { releasePlayer() }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = { releasePlayer(); onBack() }) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = GoldPrimary)
            }
            Text("🎧 AUDIO LECTURES", style = MaterialTheme.typography.titleMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
        }

        if (audioResources.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No audio lectures uploaded. Add MP3 files in the Creator Portal.", color = if (isDarkMode) TextMediumContrast else Color.Gray)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(audioResources) { audio ->
                    val progress = progressMap[audio.id]
                    val isCurrent = selectedAudio?.id == audio.id
                    val cardBorder = if (isCurrent) GoldPrimary else GlassBorderGold.copy(alpha = 0.3f)
                    
                    GlassCard(borderStrokeColor = cardBorder, onClick = { selectedAudio = audio }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(
                                imageVector = if (isCurrent && isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                contentDescription = null,
                                tint = GoldPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(audio.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text("Lesson • Resume at ${formatTime(progress?.lastPositionSeconds ?: 0)}", style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                            }
                            Text("${progress?.progressPercentage ?: 0}%", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            selectedAudio?.let { audio ->
                GlassCard(borderStrokeColor = GoldPrimary) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(audio.title, fontWeight = FontWeight.Bold, color = GoldLight)
                        
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Slider(
                                value = positionSec.toFloat().coerceIn(0f, durationSec.toFloat()),
                                onValueChange = {
                                    positionSec = it.toInt()
                                    mediaPlayer?.seekTo(it.toInt() * 1000)
                                },
                                valueRange = 0f..durationSec.toFloat(),
                                colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatTime(positionSec), style = MaterialTheme.typography.labelSmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                                Text(formatTime(durationSec), style = MaterialTheme.typography.labelSmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                val target = (positionSec - 10).coerceAtLeast(0)
                                positionSec = target
                                mediaPlayer?.seekTo(target * 1000)
                            }) {
                                Icon(imageVector = Icons.Default.Replay10, contentDescription = "Rewind 10s", tint = GoldPrimary, modifier = Modifier.size(28.dp))
                            }
                            
                            IconButton(
                                onClick = {
                                    try {
                                        mediaPlayer?.let { player ->
                                            if (player.isPlaying) {
                                                player.pause()
                                                isPlaying = false
                                            } else {
                                                player.start()
                                                isPlaying = true
                                            }
                                        }
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                },
                                modifier = Modifier.background(GoldPrimary, CircleShape).size(48.dp)
                            ) {
                                Icon(imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play/Pause", tint = ObsidianDark)
                            }

                            IconButton(onClick = {
                                val target = (positionSec + 10).coerceAtMost(durationSec)
                                positionSec = target
                                mediaPlayer?.seekTo(target * 1000)
                            }) {
                                Icon(imageVector = Icons.Default.Forward10, contentDescription = "Forward 10s", tint = GoldPrimary, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format("%02d:%02d", m, s)
}

// --- NATIVE VIDEO VIEW & EMBEDDED YOUTUBE SYSTEM ---

@Composable
fun VideoClassPlayer(
    book: Book,
    resources: List<MediaResource>,
    allProgress: List<MediaProgress>,
    viewModel: StudyViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val videoResources = remember(resources) { resources.filter { it.type == "Video" || it.type == "YouTube" } }
    val progressMap = remember(allProgress) { allProgress.associateBy { it.resourceId } }

    var selectedVideo by remember { mutableStateOf<MediaResource?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = GoldPrimary)
            }
            Text("🎬 VIDEO CLASSES", style = MaterialTheme.typography.titleMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
        }

        if (videoResources.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No videos uploaded. Add MP4 or YouTube links in the Creator Portal.", color = if (isDarkMode) TextMediumContrast else Color.Gray)
            }
        } else {
            selectedVideo?.let { video ->
                if (video.type == "YouTube" && !video.youtubeVideoId.isNullOrBlank()) {
                    // HTML5 YouTube Embed iframe WebView Player
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, GoldPrimary, RoundedCornerShape(12.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    webViewClient = WebViewClient()
                                    val embedHtml = "<html><body style=\"margin:0;padding:0;background-color:black;\"><iframe width=\"100%\" height=\"100%\" src=\"https://www.youtube.com/embed/${video.youtubeVideoId}?autoplay=1\" frameborder=\"0\" allowfullscreen></iframe></body></html>"
                                    loadData(embedHtml, "text/html", "utf-8")
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    
                    LaunchedEffect(video.id) {
                        viewModel.updateMediaProgress(video.id, 100, 0)
                    }
                } else {
                    // Physical Android VideoView MP4 local Player
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                            .border(1.dp, GoldPrimary, RoundedCornerShape(12.dp))
                    ) {
                        val path = video.fileUrl ?: video.externalUrl
                        if (!path.isNullOrBlank()) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        try {
                                            setVideoPath(path)
                                            val mc = MediaController(ctx)
                                            mc.setAnchorView(this)
                                            setMediaController(mc)
                                            
                                            // Auto resume seek
                                            val savedProgress = progressMap[video.id]
                                            val savedPos = savedProgress?.lastPositionSeconds ?: 0
                                            setOnPreparedListener { player ->
                                                seekTo(savedPos * 1000)
                                                start()
                                            }
                                        } catch (e: Exception) {
                                            Toast.makeText(ctx, "Failed to initialize video playback", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("No video file selected", color = Color.White, modifier = Modifier.align(Alignment.Center))
                        }
                    }
                }

                Text(video.title, fontWeight = FontWeight.Bold, color = GoldPrimary)
                Text(video.description, style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                HorizontalDivider(color = GlassBorderGold.copy(alpha = 0.3f), thickness = 1.dp)
            }

            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(videoResources) { video ->
                    val progress = progressMap[video.id]
                    val isCurrent = selectedVideo?.id == video.id
                    val cardBorder = if (isCurrent) GoldPrimary else GlassBorderGold.copy(alpha = 0.3f)

                    GlassCard(borderStrokeColor = cardBorder, onClick = { selectedVideo = video }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(imageVector = Icons.Default.VideoCall, tint = GoldPrimary, contentDescription = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(video.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text("Lesson • Format: ${video.type}", style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                            }
                            Text("${progress?.progressPercentage ?: 0}%", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}

// --- OFFLINE PDF RENDERER (Bitmap Extraction) ---

@Composable
fun InAppPdfReader(
    book: Book,
    resources: List<MediaResource>,
    allProgress: List<MediaProgress>,
    viewModel: StudyViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val pdfResources = remember(resources) { resources.filter { it.type == "PDF" || it.type == "Document" } }
    val progressMap = remember(allProgress) { allProgress.associateBy { it.resourceId } }

    var selectedPdf by remember { mutableStateOf<MediaResource?>(null) }
    var pageNumber by remember { mutableStateOf(1) }
    var totalPages by remember { mutableStateOf(1) }
    var pdfBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Render local PDF pages into raw Bitmaps using Android's offline PdfRenderer!
    LaunchedEffect(selectedPdf, pageNumber) {
        selectedPdf?.let { pdf ->
            val path = pdf.fileUrl
            if (!path.isNullOrBlank() && File(path).exists()) {
                try {
                    val file = File(path)
                    val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(fd)
                    totalPages = renderer.pageCount.coerceAtLeast(1)
                    val targetIdx = (pageNumber - 1).coerceIn(0, totalPages - 1)
                    
                    val page = renderer.openPage(targetIdx)
                    // Render page bitmap
                    val bmp = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pdfBitmap = bmp
                    
                    page.close()
                    renderer.close()
                    fd.close()
                } catch (e: Exception) {
                    pdfBitmap = null
                    e.printStackTrace()
                }
            } else {
                pdfBitmap = null
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = GoldPrimary)
            }
            Text("📄 PDF LECTURE SLIDES", style = MaterialTheme.typography.titleMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
        }

        if (pdfResources.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No PDF documents added. Upload files in the Creator Portal.", color = if (isDarkMode) TextMediumContrast else Color.Gray)
            }
        } else {
            selectedPdf?.let { pdf ->
                // Document Render Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.5f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, GoldPrimary, RoundedCornerShape(12.dp))
                        .padding(8.dp)
                ) {
                    pdfBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF Page image",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } ?: run {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(imageVector = Icons.Default.Book, contentDescription = null, tint = ObsidianDark, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No page loaded or offline rendering error", color = ObsidianDark)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { if (pageNumber > 1) pageNumber-- }) {
                        Text("← PREV PAGE", color = GoldPrimary, fontWeight = FontWeight.Bold)
                    }
                    Text("PAGE $pageNumber OF $totalPages", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { if (pageNumber < totalPages) pageNumber++ }) {
                        Text("NEXT PAGE →", color = GoldPrimary, fontWeight = FontWeight.Bold)
                    }
                }

                LaunchedEffect(pageNumber) {
                    val progress = ((pageNumber.toFloat() / totalPages.toFloat()) * 100).toInt()
                    viewModel.updateMediaProgress(pdf.id, progress, 0, pageNumber)
                }

                Text(pdf.title, fontWeight = FontWeight.Bold, color = GoldPrimary)
                HorizontalDivider(color = GlassBorderGold.copy(alpha = 0.3f), thickness = 1.dp)
            }

            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(pdfResources) { pdf ->
                    val progress = progressMap[pdf.id]
                    val isCurrent = selectedPdf?.id == pdf.id
                    val cardBorder = if (isCurrent) GoldPrimary else GlassBorderGold.copy(alpha = 0.3f)

                    GlassCard(borderStrokeColor = cardBorder, onClick = {
                        selectedPdf = pdf
                        pageNumber = progress?.lastPage ?: 1
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(imageVector = Icons.Default.Book, tint = GoldPrimary, contentDescription = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pdf.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text("PDF Guide • Resume Page ${progress?.lastPage ?: 1}", style = MaterialTheme.typography.bodySmall.copy(color = if (isDarkMode) TextMediumContrast else Color.Gray))
                            }
                            Text("${progress?.progressPercentage ?: 0}%", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}

// --- SECURE CONTENT MANAGER UPLOAD FORM ---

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
    var type by remember { mutableStateOf("Audio") } // Audio, Video, YouTube, PDF, Document
    var externalUrl by remember { mutableStateOf("") }
    var youtubeVideoId by remember { mutableStateOf("") }
    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileName by remember { mutableStateOf("") }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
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
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = GoldPrimary)
            }
            Text("＋ ADD STUDY MATERIAL", style = MaterialTheme.typography.titleMedium.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
        }

        // Dropdown Type selector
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
            label = { Text("Resource Title (e.g. Lecture 1 — Variables)", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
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
                value = youtubeVideoId,
                onValueChange = { youtubeVideoId = it },
                label = { Text("YouTube Video ID or Link", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary, unfocusedBorderColor = GlassBorderGold, focusedTextColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth()
            )
        } else if (type == "External") {
            OutlinedTextField(
                value = externalUrl,
                onValueChange = { externalUrl = it },
                label = { Text("External URL Web Link", color = if (isDarkMode) TextMediumContrast else Color.Gray) },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary, unfocusedBorderColor = GlassBorderGold, focusedTextColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            // Upload picker button
            Text("LOCAL FILE ARCHIVES", style = MaterialTheme.typography.labelSmall.copy(color = GoldPrimary, fontWeight = FontWeight.Bold))
            Button(
                onClick = {
                    val mime = when (type) {
                        "PDF" -> "application/pdf"
                        "Audio" -> "audio/*"
                        "Video" -> "video/*"
                        else -> "*/*"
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
                Text(selectedFileName, color = Color.Green, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = {
                if (title.isBlank()) {
                    Toast.makeText(context, "Title is required", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                
                // Parse youtube video ID from full URL link if inputted
                val finalYoutubeId = if (type == "YouTube") {
                    val cleanId = youtubeVideoId.substringAfter("v=").substringBefore("&").substringAfter("youtu.be/")
                    cleanId
                } else null

                viewModel.addMediaResource(
                    bookId = book.id,
                    title = title,
                    description = description,
                    type = type,
                    externalUrl = externalUrl.ifBlank { null },
                    youtubeVideoId = finalYoutubeId,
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
