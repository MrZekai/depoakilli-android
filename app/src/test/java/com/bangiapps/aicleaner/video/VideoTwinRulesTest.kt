package com.bangiapps.aicleaner.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoTwinRulesTest {
    private val original = VideoFacts("/a.mp4", 90_000_000, 60_000, 1920, 1080)
    private val sent = VideoFacts("/b.mp4", 9_000_000, 60_200, 848, 480)

    @Test
    fun `same length and shape is worth a look, other lengths, shapes and equal sizes are not`() {
        assertEquals(1, VideoTwinRules.pairs(listOf(original, sent)).size)
        assertTrue(VideoTwinRules.pairs(listOf(original, sent.copy(durationMs = 62_000))).isEmpty())
        assertTrue(VideoTwinRules.pairs(listOf(original, sent.copy(width = 480, height = 480))).isEmpty())
        assertTrue(VideoTwinRules.pairs(listOf(original, sent.copy(sizeBytes = original.sizeBytes))).isEmpty())
    }

    @Test
    fun `one different scene is enough to keep both videos`() {
        val a = listOf<Long?>(1L, 2L, 3L, 4L, 5L)
        assertTrue(VideoTwinRules.sameScenes(a, a))
        assertTrue(VideoTwinRules.sameScenes(a, listOf(1L, 2L, null, 4L, 5L)))
        assertFalse(VideoTwinRules.sameScenes(a, listOf(1L, 2L, -1L, 4L, 5L)))
        assertFalse("three frames prove nothing", VideoTwinRules.sameScenes(a, listOf(1L, 2L, null, null, 5L)))
        assertFalse(VideoTwinRules.sameScenes(emptyList(), emptyList()))
    }

    @Test
    fun `the sharper video always stays, also in a chain of three`() {
        val middle = VideoFacts("/c.mp4", 30_000_000, 60_100, 1280, 720)
        val copies = VideoTwinRules.copies(listOf(sent to original, middle to sent, original to middle))
        assertEquals(mapOf(sent to original, middle to original), copies)
    }

    @Test
    fun `a copy is never offered against a file that is itself a copy`() {
        val middle = VideoFacts("/c.mp4", 30_000_000, 60_100, 1280, 720)
        // sent ~ middle and middle ~ original were seen, sent ~ original was not.
        assertEquals(mapOf(middle to original), VideoTwinRules.copies(listOf(sent to middle, middle to original)))
    }
}
