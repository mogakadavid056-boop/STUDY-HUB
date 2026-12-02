package com.example.media

import java.net.URI
import java.net.URLDecoder

data class YouTubeParseResult(
    val videoId: String? = null,
    val playlistId: String? = null,
    val startSeconds: Int = 0
) {
    val isValid: Boolean get() = !videoId.isNullOrBlank() || !playlistId.isNullOrBlank()

    fun buildEmbedUrl(autoplay: Boolean = false): String? {
        val auto = if (autoplay) 1 else 0
        val startPart = if (startSeconds > 0) "&start=$startSeconds" else ""
        return when {
            !videoId.isNullOrBlank() && !playlistId.isNullOrBlank() ->
                "https://www.youtube.com/embed/$videoId?list=$playlistId&enablejsapi=1&playsinline=1&rel=0&modestbranding=1&autoplay=$auto$startPart"
            !videoId.isNullOrBlank() ->
                "https://www.youtube.com/embed/$videoId?enablejsapi=1&playsinline=1&rel=0&modestbranding=1&autoplay=$auto$startPart"
            !playlistId.isNullOrBlank() ->
                "https://www.youtube.com/embed/videoseries?list=$playlistId&enablejsapi=1&playsinline=1&rel=0&autoplay=$auto"
            else -> null
        }
    }

    fun buildWatchUrl(): String? = when {
        !videoId.isNullOrBlank() && !playlistId.isNullOrBlank() ->
            "https://www.youtube.com/watch?v=$videoId&list=$playlistId"
        !videoId.isNullOrBlank() ->
            "https://www.youtube.com/watch?v=$videoId"
        !playlistId.isNullOrBlank() ->
            "https://www.youtube.com/playlist?list=$playlistId"
        else -> null
    }
}

/**
 * Parses standard watch URLs, shortened youtu.be links, Shorts, Embed URLs, playlists,
 * mobile links, and bare 11-character YouTube video IDs.
 */
object YouTubeUrlParser {

    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    private val PLAYLIST_ID_REGEX = Regex("^[A-Za-z0-9_-]{10,64}$")

    fun parse(rawInput: String?): YouTubeParseResult {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isBlank()) return YouTubeParseResult()

        // Allow bare 11-char video ID directly
        if (VIDEO_ID_REGEX.matches(trimmed)) {
            return YouTubeParseResult(videoId = trimmed)
        }

        val normalizedUrl = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else if (trimmed.contains("youtube.com", true) || trimmed.contains("youtu.be", true)) {
            "https://$trimmed"
        } else {
            return YouTubeParseResult()
        }

        return try {
            val uri = URI(normalizedUrl)
            val host = uri.host?.lowercase().orEmpty()
            val queryParams = parseQueryParams(uri.rawQuery)
            val pathSegments = uri.path.orEmpty()
                .split('/')
                .filter { it.isNotBlank() }

            val playlistId = queryParams["list"]?.takeIf { PLAYLIST_ID_REGEX.matches(it) }
            val startSeconds = parseTimestampSeconds(queryParams["t"] ?: queryParams["start"])

            val rawVideoId = when {
                host == "youtu.be" || host.endsWith(".youtu.be") -> {
                    pathSegments.firstOrNull()
                }
                host.contains("youtube.com") || host.contains("youtube-nocookie.com") -> {
                    when {
                        pathSegments.firstOrNull() == "watch" -> queryParams["v"]
                        pathSegments.firstOrNull() in listOf("shorts", "embed", "live", "v") ->
                            pathSegments.getOrNull(1)
                        else -> queryParams["v"]
                    }
                }
                else -> null
            }?.takeIf { VIDEO_ID_REGEX.matches(it) }

            YouTubeParseResult(
                videoId = rawVideoId,
                playlistId = playlistId,
                startSeconds = startSeconds
            )
        } catch (_: Exception) {
            YouTubeParseResult()
        }
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = mutableMapOf<String, String>()
        rawQuery.split('&').forEach { pair ->
            val eqIdx = pair.indexOf('=')
            if (eqIdx > 0) {
                val key = URLDecoder.decode(pair.substring(0, eqIdx), "UTF-8")
                val value = URLDecoder.decode(pair.substring(eqIdx + 1), "UTF-8")
                result[key] = value
            }
        }
        return result
    }

    internal fun parseTimestampSeconds(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        raw.toIntOrNull()?.let { return it.coerceAtLeast(0) }
        val h = Regex("(\\d+)h").find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val m = Regex("(\\d+)m").find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val s = Regex("(\\d+)s").find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return (h * 3600 + m * 60 + s).coerceAtLeast(0)
    }
}
