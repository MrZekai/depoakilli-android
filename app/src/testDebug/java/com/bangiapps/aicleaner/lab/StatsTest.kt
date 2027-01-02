package com.bangiapps.aicleaner.lab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatsTest {
    @Test
    fun framesPerSecondCountsOnlyMovement() {
        val stats = FrameStats()
        repeat(61) { stats.add(it * 16_666_667L, 8f, 16.7f) }
        // Five quiet seconds, then a lone frame.
        stats.add(6_000_000_000L, 120f, 16.7f)
        assertEquals(60, stats.fps())
        assertEquals(1, stats.late)
        assertEquals(1, stats.stuck)
        assertEquals(8, stats.percentile(.5f))
    }

    @Test
    fun aStillPageHasNoRate() {
        val stats = FrameStats()
        stats.add(0L, 5f, 16f)
        assertNull(stats.fps())
    }

    @Test
    fun fileNamesAreHidden() {
        assertEquals("<dosya.pdf> | 2 MB", maskFiles("fatura_mart.pdf | 2 MB"))
        assertEquals("Evet, çöpe at", maskFiles("Evet, çöpe at"))
        assertEquals("2.6 GB", maskFiles("2.6 GB"))
    }
}
