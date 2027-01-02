package com.bangiapps.aicleaner.shield

import android.content.Context
import android.net.Uri
import com.bangiapps.aicleaner.model.CleanableItem
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the screens show while the shield reads. [generation] changes whenever answers were added. */
data class ShieldState(
    val reading: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val generation: Int = 0,
    val modelMissing: Boolean = false,
)

/**
 * The document shield. Reads only while the app is in front, never behind a
 * video, and never moves or deletes a file.
 */
class ShieldRepository(private val context: Context) {
    val store = ShieldStore.create(context)
    private val scope = CoroutineScope(SupervisorJob() + com.bangiapps.aicleaner.work.QuietWork.dispatcher)
    private val _state = MutableStateFlow(ShieldState())
    val state: StateFlow<ShieldState> = _state.asStateFlow()

    private var job: Job? = null
    private var queue: List<CleanableItem> = emptyList()
    @Volatile private var stopRequested = false

    /** False on a phone set to another alphabet, where "nothing found" proves nothing. */
    fun nothingFoundCounts(): Boolean {
        val locales = context.resources.configuration.locales
        return DocumentRules.trustsNothingFound((0 until locales.size()).map { locales[it].language })
    }

    fun split(items: List<CleanableItem>): ShieldRules.Split = ShieldRules.apply(items, nothingFoundCounts(), store::get)

    fun isProtected(uri: String, sizeBytes: Long, modifiedAtMillis: Long): Boolean =
        store.get(ShieldRules.key(uri, sizeBytes, modifiedAtMillis))?.verdict == ShieldVerdict.DOCUMENT

    /** Reads the files of [items] that wait for it. A call while reading only changes what comes next. */
    @Synchronized
    fun read(items: List<CleanableItem>) {
        queue = ShieldRules.readingOrder(items)
        if (job?.isActive == true && !stopRequested) return
        if (queue.isEmpty()) return
        val previous = job
        stopRequested = false
        job = scope.launch {
            previous?.join()
            run()
        }
    }

    private fun run() {
        var done = 0
        var published = android.os.SystemClock.elapsedRealtime()
        var modelMissing = false
        val counts = java.util.EnumMap<ShieldVerdict, Int>(ShieldVerdict::class.java)
        DocumentReader().use { reader ->
            while (!stopRequested) {
                val next = next() ?: break
                // The line on the plan page moves in steps; one update per file redrew the page for nothing.
                if (done % SHOW_EVERY == 0) _state.update { it.copy(reading = true, done = done, total = done + queue.size + 1) }
                val path = Uri.parse(next.uri).path
                val file = path?.let(::File)?.takeIf { it.isFile && it.length() == next.sizeBytes }
                val answer = if (file == null) ShieldAnswer(ShieldVerdict.UNREADABLE) else reader.read(file, next.mimeType)
                if (answer != null) {
                    store.put(ShieldRules.key(next), answer)
                    counts.merge(answer.verdict, 1, Int::plus)
                }
                done++
                // Every publish recounts the plan and redraws what is on screen. What was just read is
                // safe meanwhile: a delete asks the store itself, not the list.
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - published >= PUBLISH_MILLIS) {
                    published = now
                    store.save()
                    _state.update { it.copy(generation = it.generation + 1) }
                }
                if (reader.modelMissing) {
                    modelMissing = true
                    break
                }
            }
        }
        store.save()
        // Counts only (no names, no text), so a test run can read them from logcat.
        android.util.Log.w("CleanerShield", "shield: read=$done answers=$counts model=${!modelMissing}")
        _state.update { it.copy(reading = false, done = done, total = done, generation = it.generation + 1, modelMissing = modelMissing) }
    }

    @Synchronized
    private fun next(): CleanableItem? {
        while (queue.isNotEmpty()) {
            val head = queue.first()
            queue = queue.drop(1)
            if (store.get(ShieldRules.key(head)) == null) return head
        }
        return null
    }

    /** The app went to the background. */
    fun pause() {
        stopRequested = true
    }

    /** "It's not a document": asked about from now on, still never suggested. */
    fun release(item: CleanableItem) {
        store.put(ShieldRules.key(item), ShieldAnswer(ShieldVerdict.RELEASED))
        scope.launch { store.save() }
        _state.update { it.copy(generation = it.generation + 1) }
    }

    private companion object {
        const val PUBLISH_MILLIS = 30_000L
        const val SHOW_EVERY = 10
    }
}
