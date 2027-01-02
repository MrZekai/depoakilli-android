package com.bangiapps.aicleaner.video

import com.bangiapps.aicleaner.photo.SimilarRules

/** One video as the twin check sees it: numbers only. */
data class VideoFacts(val path: String, val sizeBytes: Long, val durationMs: Long, val width: Int, val height: Int) {
    val pixels: Long get() = width.toLong() * height
}

/** Hashes of the frames looked at; null where a frame was blank or could not be read. */
typealias FrameHashes = List<Long?>

/**
 * "The same video twice": the same length and the same scenes in two files of
 * different size (sent, downloaded or re-saved). Files of equal size are the
 * duplicate finder's work. Pure; unit-tested.
 */
object VideoTwinRules {
    const val MIN_BYTES = 3_000_000L
    const val MIN_DURATION_MS = 3_000L
    private const val LENGTH_TOLERANCE_MS = 700L
    private const val FRAME_MAX_DISTANCE = 10
    private const val MIN_COMPARED = 4

    /** Where the frames are taken, as parts of the length. */
    val MOMENTS = listOf(0.08, 0.27, 0.46, 0.65, 0.84)

    /** A frame this even (black, white, a fade) says nothing. */
    const val MIN_CONTRAST = 24

    /** Pairs worth looking at: almost the same length, the same shape, another size. */
    fun pairs(videos: List<VideoFacts>): List<Pair<VideoFacts, VideoFacts>> {
        val sorted = videos.filter { it.sizeBytes >= MIN_BYTES && it.durationMs >= MIN_DURATION_MS }.sortedBy(VideoFacts::durationMs)
        val out = mutableListOf<Pair<VideoFacts, VideoFacts>>()
        for (i in sorted.indices) {
            var j = i + 1
            while (j < sorted.size && sorted[j].durationMs - sorted[i].durationMs <= LENGTH_TOLERANCE_MS) {
                if (sorted[i].sizeBytes != sorted[j].sizeBytes && sameShape(sorted[i], sorted[j])) out += sorted[i] to sorted[j]
                j++
            }
        }
        return out
    }

    private fun sameShape(a: VideoFacts, b: VideoFacts): Boolean {
        if (a.pixels <= 0L || b.pixels <= 0L) return false
        fun ratio(v: VideoFacts) = maxOf(v.width, v.height).toDouble() / minOf(v.width, v.height)
        return kotlin.math.abs(ratio(a) - ratio(b)) < 0.05
    }

    /** Every frame both videos have must match, and there must be at least four of them. */
    fun sameScenes(a: FrameHashes, b: FrameHashes): Boolean {
        val compared = a.zip(b).mapNotNull { (x, y) -> if (x != null && y != null) SimilarRules.hamming(x, y) else null }
        return compared.size >= MIN_COMPARED && compared.all { it <= FRAME_MAX_DISTANCE }
    }

    /** More pixels win, then more bytes: (the one that stays, the smaller copy). */
    fun keepAndCopy(a: VideoFacts, b: VideoFacts): Pair<VideoFacts, VideoFacts> =
        if (compareValuesBy(a, b, VideoFacts::pixels, VideoFacts::sizeBytes) >= 0) a to b else b to a

    /**
     * Turns confirmed pairs into (copy -> the one that stays). The best file of
     * a chain always stays; a file that stays for one pair is never offered as a copy of a
     * worse one.
     */
    fun copies(confirmed: List<Pair<VideoFacts, VideoFacts>>): Map<VideoFacts, VideoFacts> {
        val better = HashMap<VideoFacts, VideoFacts>()
        confirmed.forEach { (a, b) ->
            val (keep, copy) = keepAndCopy(a, b)
            val current = better[copy]
            if (current == null || keepAndCopy(current, keep).first == keep) better[copy] = keep
        }
        // Only direct, looked-at pairs count, and the keeper must itself stay.
        return better.filterValues { it !in better }
    }
}
