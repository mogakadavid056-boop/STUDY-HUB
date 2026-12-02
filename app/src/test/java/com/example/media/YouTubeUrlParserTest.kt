package com.example.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeUrlParserTest {

    @Test
    fun parsesStandardWatchUrlWithTimestamp() {
        val result = YouTubeUrlParser.parse("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=2m15s")
        assertTrue(result.isValid)
        assertEquals("dQw4w9WgXcQ", result.videoId)
        assertEquals(135, result.startSeconds)
        val embed = result.buildEmbedUrl()!!
        assertTrue(embed.contains("youtube.com/embed/dQw4w9WgXcQ"))
        assertTrue(embed.contains("start=135"))
    }

    @Test
    fun parsesShortenedYoutuBeUrl() {
        val result = YouTubeUrlParser.parse("https://youtu.be/abcDEF12345?t=90")
        assertTrue(result.isValid)
        assertEquals("abcDEF12345", result.videoId)
        assertEquals(90, result.startSeconds)
    }

    @Test
    fun parsesShortsAndEmbedAndMobileUrls() {
        val shorts = YouTubeUrlParser.parse("https://youtube.com/shorts/xyz12345678?feature=share")
        assertTrue(shorts.isValid)
        assertEquals("xyz12345678", shorts.videoId)

        val embed = YouTubeUrlParser.parse("https://www.youtube-nocookie.com/embed/9bZkp7q19f0?start=42")
        assertTrue(embed.isValid)
        assertEquals("9bZkp7q19f0", embed.videoId)
        assertEquals(42, embed.startSeconds)

        val mobile = YouTubeUrlParser.parse("https://m.youtube.com/watch?v=M7lc1UVf-VE")
        assertTrue(mobile.isValid)
        assertEquals("M7lc1UVf-VE", mobile.videoId)
    }

    @Test
    fun parsesPlaylistUrlAndBareVideoId() {
        val playlistOnly = YouTubeUrlParser.parse("https://www.youtube.com/playlist?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf")
        assertTrue(playlistOnly.isValid)
        assertNull(playlistOnly.videoId)
        assertEquals("PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf", playlistOnly.playlistId)
        assertTrue(playlistOnly.buildEmbedUrl()!!.contains("videoseries?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"))

        val bareId = YouTubeUrlParser.parse("M7lc1UVf-VE")
        assertTrue(bareId.isValid)
        assertEquals("M7lc1UVf-VE", bareId.videoId)
        assertEquals("https://www.youtube.com/watch?v=M7lc1UVf-VE", bareId.buildWatchUrl())
    }

    @Test
    fun rejectsEmptyAndUnrecognizedUrlsCleanly() {
        assertFalse(YouTubeUrlParser.parse("").isValid)
        assertFalse(YouTubeUrlParser.parse("https://example.com/video.mp4").isValid)
        assertFalse(YouTubeUrlParser.parse("short").isValid)
    }
}
