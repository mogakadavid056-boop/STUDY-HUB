package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.diagnostics.CrashDiagnostics
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianDark
import kotlinx.coroutines.delay
import java.io.File

private val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

internal fun resolveMediaUri(pathOrUrl: String): Uri? {
    val clean = pathOrUrl.trim()
    if (clean.isBlank()) return null
    return when {
        clean.startsWith("http://", true) ||
            clean.startsWith("https://", true) ||
            clean.startsWith("content://", true) ||
            clean.startsWith("file://", true) -> Uri.parse(clean)
        else -> Uri.fromFile(File(clean))
    }
}

internal fun formatPlaybackSeconds(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%02d:%02d", m, s)
}

/**
 * Media3 ExoPlayer native video player for local MP4/MKV/WebM or remote HTTPS videos,
 * with playback speeds (0.5x..2.0x), resume saving, 10s skip, and fullscreen view.
 */
@OptIn(UnstableApi::class)
@Composable
fun ExoVideoPlayerCard(
    mediaPathOrUrl: String,
    title: String,
    initialPositionSeconds: Int,
    onProgressChanged: (progressPercent: Int, positionSeconds: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mediaUri = remember(mediaPathOrUrl) { resolveMediaUri(mediaPathOrUrl) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isMuted by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var errorText by remember(mediaPathOrUrl) { mutableStateOf<String?>(null) }

    if (mediaUri == null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
        ) {
            Text(
                text = "Video file or stream URL missing.",
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.error
            )
        }
        return
    }

    val player = remember(mediaUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            if (initialPositionSeconds > 0) {
                seekTo(initialPositionSeconds * 1000L)
            }
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                errorText = error.localizedMessage ?: "Cannot play video format or stream."
                CrashDiagnostics.record("MEDIA_PLAYER", "ExoPlayer video error: ${error.errorCodeName}", severity = "WARN", throwable = error)
            }
        }
        player.addListener(listener)
        onDispose {
            try {
                val durSec = (player.duration.coerceAtLeast(1000L) / 1000L).toInt().coerceAtLeast(1)
                val posSec = (player.currentPosition / 1000L).toInt().coerceAtLeast(0)
                val pct = ((posSec.toFloat() / durSec.toFloat()) * 100f).toInt().coerceIn(0, 100)
                onProgressChanged(pct, posSec)
            } catch (_: Throwable) {
            }
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player, playbackSpeed) {
        player.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(player, isMuted) {
        player.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(player) {
        while (true) {
            delay(2000)
            if (player.isPlaying && player.duration > 0) {
                val durSec = (player.duration / 1000L).toInt().coerceAtLeast(1)
                val posSec = (player.currentPosition / 1000L).toInt().coerceAtLeast(0)
                val pct = ((posSec.toFloat() / durSec.toFloat()) * 100f).toInt().coerceIn(0, 100)
                onProgressChanged(pct, posSec)
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
        ) {
            if (!isFullscreen) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = true
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { pv -> pv.player = player },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (errorText != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianDark.copy(alpha = 0.9f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(errorText.orEmpty(), color = Color.White, style = MaterialTheme.typography.bodySmall)
                        Button(onClick = {
                            errorText = null
                            player.prepare()
                            player.play()
                        }) {
                            Text("Retry")
                        }
                    }
                }
            }
        }

        // Controls row: -10s, +10s, Mute, Fullscreen
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L)) }) {
                    Icon(Icons.Default.Replay10, contentDescription = "Rewind 10 seconds", tint = GoldPrimary)
                }
                IconButton(onClick = { player.seekTo(player.currentPosition + 10_000L) }) {
                    Icon(Icons.Default.Forward10, contentDescription = "Forward 10 seconds", tint = GoldPrimary)
                }
                IconButton(onClick = { isMuted = !isMuted }) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = GoldPrimary
                    )
                }
            }

            OutlinedButton(
                onClick = { isFullscreen = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Fullscreen", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Playback speed pills
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(PLAYBACK_SPEEDS) { spd ->
                val selected = playbackSpeed == spd
                FilterChip(
                    selected = selected,
                    onClick = { playbackSpeed = spd },
                    label = { Text("${spd}x", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }

    if (isFullscreen) {
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { isFullscreen = false }) {
                            Text("Exit Fullscreen", color = GoldPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                this.player = player
                                useController = true
                            }
                        },
                        update = { pv -> pv.player = player },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Media3 ExoPlayer audio player supporting local MP3/WAV/M4A/AAC/OGG files and streams
 * without blocking the main thread, with 0.5x..2.0x speed, 10s skip, mute, prev/next,
 * shuffle/repeat, and persistent resume progress.
 */
@Composable
fun ExoAudioPlayerPanel(
    mediaPathOrUrl: String,
    title: String,
    subtitle: String,
    initialPositionSeconds: Int,
    hasPrevious: Boolean,
    hasNext: Boolean,
    shuffleEnabled: Boolean,
    repeatOne: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onTrackEnded: () -> Unit,
    onProgressChanged: (progressPercent: Int, positionSeconds: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mediaUri = remember(mediaPathOrUrl) { resolveMediaUri(mediaPathOrUrl) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionSec by remember(mediaPathOrUrl) { mutableIntStateOf(initialPositionSeconds.coerceAtLeast(0)) }
    var durationSec by remember(mediaPathOrUrl) { mutableIntStateOf(1) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isMuted by remember { mutableStateOf(false) }
    var errorText by remember(mediaPathOrUrl) { mutableStateOf<String?>(null) }

    if (mediaUri == null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
        ) {
            Text(
                text = "Audio file or URL is missing.",
                modifier = Modifier.padding(14.dp),
                color = MaterialTheme.colorScheme.error
            )
        }
        return
    }

    val player = remember(mediaUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            if (initialPositionSeconds > 0) {
                seekTo(initialPositionSeconds * 1000L)
            }
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY && player.duration > 0) {
                    durationSec = (player.duration / 1000L).toInt().coerceAtLeast(1)
                } else if (state == Player.STATE_ENDED) {
                    onProgressChanged(100, durationSec)
                    if (repeatOne) {
                        player.seekTo(0)
                        player.play()
                    } else {
                        onTrackEnded()
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                errorText = error.localizedMessage ?: "Audio format or stream failed to load."
                CrashDiagnostics.record("MEDIA_PLAYER", "ExoPlayer audio error: ${error.errorCodeName}", severity = "WARN", throwable = error)
            }
        }
        player.addListener(listener)
        onDispose {
            try {
                val dur = (player.duration.coerceAtLeast(1000L) / 1000L).toInt().coerceAtLeast(1)
                val pos = (player.currentPosition / 1000L).toInt().coerceAtLeast(0)
                val pct = ((pos.toFloat() / dur.toFloat()) * 100f).toInt().coerceIn(0, 100)
                onProgressChanged(pct, pos)
            } catch (_: Throwable) {
            }
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player, playbackSpeed) {
        player.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(player, isMuted) {
        player.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(player, isPlaying) {
        while (isPlaying) {
            val dur = (player.duration.coerceAtLeast(1000L) / 1000L).toInt().coerceAtLeast(1)
            val pos = (player.currentPosition / 1000L).toInt().coerceAtLeast(0)
            durationSec = dur
            positionSec = pos
            val pct = ((pos.toFloat() / dur.toFloat()) * 100f).toInt().coerceIn(0, 100)
            onProgressChanged(pct, pos)
            delay(1000)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GoldPrimary),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldPrimary)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (errorText != null) {
                Text(errorText.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = {
                    errorText = null
                    player.prepare()
                    player.play()
                }) {
                    Text("Retry Audio")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = positionSec.toFloat().coerceIn(0f, durationSec.toFloat().coerceAtLeast(1f)),
                    onValueChange = { target ->
                        positionSec = target.toInt()
                        player.seekTo(target.toLong() * 1000L)
                    },
                    valueRange = 0f..durationSec.toFloat().coerceAtLeast(1f),
                    colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatPlaybackSeconds(positionSec), style = MaterialTheme.typography.labelSmall)
                    Text(formatPlaybackSeconds(durationSec), style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(enabled = hasPrevious, onClick = onPrevious) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous track", tint = if (hasPrevious) GoldPrimary else Color.Gray)
                }
                IconButton(onClick = {
                    val target = (positionSec - 10).coerceAtLeast(0)
                    positionSec = target
                    player.seekTo(target * 1000L)
                }) {
                    Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s", tint = GoldPrimary)
                }
                IconButton(
                    onClick = {
                        if (player.isPlaying) player.pause() else player.play()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(GoldPrimary, CircleShape)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = ObsidianDark
                    )
                }
                IconButton(onClick = {
                    val target = (positionSec + 10).coerceAtMost(durationSec)
                    positionSec = target
                    player.seekTo(target * 1000L)
                }) {
                    Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = GoldPrimary)
                }
                IconButton(enabled = hasNext, onClick = onNext) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next track", tint = if (hasNext) GoldPrimary else Color.Gray)
                }
            }

            // Secondary row: Shuffle, Repeat, Mute, Speed badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(Icons.Default.Shuffle, contentDescription = "Shuffle", tint = if (shuffleEnabled) GoldPrimary else Color.Gray)
                    }
                    IconButton(onClick = onToggleRepeat) {
                        Icon(Icons.Default.RepeatOne, contentDescription = "Repeat one", tint = if (repeatOne) GoldPrimary else Color.Gray)
                    }
                    IconButton(onClick = { isMuted = !isMuted }) {
                        Icon(if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Mute", tint = GoldPrimary)
                    }
                }

                // Cycle speed compact chip
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                    color = GoldPrimary.copy(alpha = 0.12f),
                    modifier = Modifier.clickable {
                        val idx = PLAYBACK_SPEEDS.indexOf(playbackSpeed)
                        playbackSpeed = PLAYBACK_SPEEDS[(idx + 1) % PLAYBACK_SPEEDS.size]
                    }
                ) {
                    Text(
                        text = "Speed ${playbackSpeed}x",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = GoldPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
