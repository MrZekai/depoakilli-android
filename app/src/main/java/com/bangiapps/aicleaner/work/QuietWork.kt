package com.bangiapps.aicleaner.work

import android.os.Process
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher

/**
 * Where the phone's own AI reads and looks: two threads below the screen's
 * priority, so scrolling and opening pages always come first. Before, text
 * reading, similar photos and video checks each took the shared pool at full
 * priority right after a scan.
 */
object QuietWork {
    private const val THREADS = 2

    val dispatcher: CoroutineDispatcher = Executors.newFixedThreadPool(THREADS) { task ->
        Thread(
            {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                task.run()
            },
            "quiet-work",
        ).apply { isDaemon = true }
    }.asCoroutineDispatcher()
}
