package com.bangiapps.aicleaner.video

import android.content.Context
import java.io.File

/**
 * Audit 2.0, item 6: the path of the copy being written is noted before the
 * work starts and removed when it ends. A note still there at the next app
 * start means the work was cut off (process killed, phone off); that file is
 * deleted then. Only noted paths are touched: no folder is scanned, and only
 * names of the app's own unfinished copies (".<name>.<token>.sc.tmp") pass.
 */
class VideoTempJournal(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun record(file: File) {
        prefs.edit().putStringSet(KEY_PATHS, paths() + file.absolutePath).commit()
    }

    fun forget(file: File) {
        val current = paths()
        if (file.absolutePath in current) prefs.edit().putStringSet(KEY_PATHS, current - file.absolutePath).commit()
    }

    /** At app start, before any new work: deletes noted unfinished copies and clears the notes. */
    fun cleanUp(): Int {
        val noted = paths()
        if (noted.isEmpty()) return 0
        var deleted = 0
        noted.map(::File).filter { VideoRules.isTempName(it.name) }.forEach { file ->
            if (file.exists() && OutputFiles.deleteOutput(file)) deleted++
        }
        prefs.edit().remove(KEY_PATHS).commit()
        return deleted
    }

    private fun paths(): Set<String> = prefs.getStringSet(KEY_PATHS, emptySet()).orEmpty().toSet()

    private companion object {
        const val PREFS = "video_temp_journal"
        const val KEY_PATHS = "unfinished_paths"
    }
}
