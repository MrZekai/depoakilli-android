package com.bangiapps.aicleaner.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Environment
import android.provider.MediaStore
import com.bangiapps.aicleaner.data.TrashStore
import com.bangiapps.aicleaner.photo.PhotoMath
import com.bangiapps.aicleaner.photo.SimilarRules
import java.io.File

/** A smaller copy and the bigger file it was compared with. */
data class VideoTwin(val copyPath: String, val keptPath: String)

/** Looks for the same video saved twice by comparing five frames. Reads only; nothing is moved. */
class VideoTwinFinder(private val context: Context) {
    private val hashes = HashMap<String, FrameHashes>()

    fun find(shouldStop: () -> Boolean): List<VideoTwin> {
        if (!Environment.isExternalStorageManager()) return emptyList()
        val pairs = VideoTwinRules.pairs(videos()).take(MAX_PAIRS)
        val confirmed = pairs.filter { (a, b) ->
            if (shouldStop()) return emptyList()
            VideoTwinRules.sameScenes(framesOf(a), framesOf(b))
        }
        return VideoTwinRules.copies(confirmed).map { (copy, kept) -> VideoTwin(copy.path, kept.path) }
    }

    private fun videos(): List<VideoFacts> {
        val out = mutableListOf<VideoFacts>()
        val columns = MediaStore.Video.Media.DATA to arrayOf(
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
                columns.second,
                "${MediaStore.Video.Media.SIZE} >= ?",
                arrayOf(VideoTwinRules.MIN_BYTES.toString()),
                "${MediaStore.Video.Media.SIZE} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext() && out.size < MAX_VIDEOS) {
                    val file = File(cursor.getString(0) ?: continue)
                    if (!file.isFile || file.path.contains("/${TrashStore.TRASH_DIRECTORY}/")) continue
                    out += VideoFacts(file.path, file.length(), cursor.getLong(1), cursor.getInt(2), cursor.getInt(3))
                }
            }
        }
        return out
    }

    private fun framesOf(video: VideoFacts): FrameHashes =
        hashes.getOrPut("${video.path}|${video.sizeBytes}") { readFrames(video) }

    private fun readFrames(video: VideoFacts): FrameHashes {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(video.path)
            VideoTwinRules.MOMENTS.map { part ->
                val atMicros = (video.durationMs * part * 1000).toLong()
                retriever.getScaledFrameAtTime(atMicros, MediaMetadataRetriever.OPTION_CLOSEST, 72, 72)?.let(::hash)
            }
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun hash(frame: Bitmap): Long? {
        val small = Bitmap.createScaledBitmap(frame, 9, 8, true)
        val pixels = IntArray(72)
        small.getPixels(pixels, 0, 9, 0, 0, 9, 8)
        if (small !== frame) small.recycle()
        frame.recycle()
        val gray = IntArray(72) { PhotoMath.luma(pixels[it]) }
        if (gray.max() - gray.min() < VideoTwinRules.MIN_CONTRAST) return null
        return SimilarRules.dHash(gray)
    }

    private companion object {
        const val MAX_VIDEOS = 1_500
        const val MAX_PAIRS = 300
    }
}
