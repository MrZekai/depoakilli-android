package com.bangiapps.aicleaner.lab

/** Frames of one page. Pure, so the sums are easy to check. */
internal class FrameStats {
    private val bins = IntArray(LAST_BIN + 1)
    var frames = 0
        private set

    /** Frames that missed the time the display gave them. */
    var late = 0
        private set

    /** Frames so late that the eye sees the stop. */
    var stuck = 0
        private set
    var worst = 0f
        private set
    private var movingFrames = 0
    private var movingNanos = 0L
    private var runStart = 0L
    private var runLast = 0L
    private var runFrames = 0

    fun add(vsyncNanos: Long, millis: Float, budgetMillis: Float) {
        frames++
        bins[millis.toInt().coerceIn(0, LAST_BIN)]++
        if (millis > budgetMillis * 1.05f) late++
        if (millis > STUCK_MILLIS) stuck++
        if (millis > worst) worst = millis
        // Frames close together are one movement; only there "frames per second" means something.
        if (runFrames > 0 && vsyncNanos - runLast > RUN_GAP_NANOS) closeRun()
        if (runFrames == 0) runStart = vsyncNanos
        runLast = vsyncNanos
        runFrames++
    }

    private fun closeRun() {
        if (runLast - runStart >= RUN_MIN_NANOS) {
            movingFrames += runFrames - 1
            movingNanos += runLast - runStart
        }
        runFrames = 0
    }

    /** Frames per second while something moves; null before there was any movement. */
    fun fps(): Int? {
        val openNanos = (runLast - runStart).takeIf { runFrames > 1 && it >= RUN_MIN_NANOS } ?: 0L
        val nanos = movingNanos + openNanos
        if (nanos <= 0L) return null
        val all = movingFrames + if (openNanos > 0L) runFrames - 1 else 0
        return Math.round(all * 1e9 / nanos).toInt()
    }

    fun percentile(part: Float): Int {
        if (frames == 0) return 0
        var left = (frames * part).toInt().coerceAtLeast(1)
        bins.forEachIndexed { millis, count ->
            left -= count
            if (left <= 0) return millis
        }
        return LAST_BIN
    }

    val latePercent: Int get() = if (frames == 0) 0 else late * 100 / frames

    private companion object {
        const val LAST_BIN = 1_000
        const val STUCK_MILLIS = 100f
        const val RUN_GAP_NANOS = 100_000_000L
        const val RUN_MIN_NANOS = 250_000_000L
    }
}

/** File names stay on the phone: "fatura_mart.pdf" becomes "<dosya.pdf>". */
internal fun maskFiles(text: String): String = FILE_NAME.replace(text) { "<dosya." + it.groupValues[1].lowercase() + ">" }

private val FILE_NAME = Regex("[^\\s|/]+(?:[ _-][^\\s|/]+)*\\.([A-Za-z][A-Za-z0-9]{1,4})(?![A-Za-z0-9])")
