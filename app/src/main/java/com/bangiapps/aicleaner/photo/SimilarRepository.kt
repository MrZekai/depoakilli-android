package com.bangiapps.aicleaner.photo

import android.content.Context
import com.bangiapps.aicleaner.data.DeviceRepository
import com.bangiapps.aicleaner.model.CleanupGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONArray

sealed interface SimilarState {
    data object Idle : SimilarState
    data class Looking(val done: Int, val total: Int) : SimilarState
    data class Ready(val result: SimilarFinder.Result) : SimilarState
}

/** What the similar-photo feature remembers on this device (numbers and ids only). */
class SimilarStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("similar_photos", Context.MODE_PRIVATE)

    fun dismissed(): Set<String> = readSet(K_DISMISSED)

    fun dismiss(key: String) = writeSet(K_DISMISSED, (dismissed() + key).toList().takeLast(2_000).toSet())

    val groupsViewed: Int get() = prefs.getInt(K_VIEWED, 0)

    fun markViewed() = prefs.edit().putInt(K_VIEWED, groupsViewed + 1).apply()

    /**
     * Frames the last in-app look offered (MediaStore id -> bytes), for the
     * Watch: no model runs in the background.
     */
    /** Faz 3B-2: photos kept in a one-by-one review (ids); not asked again. */
    fun reviewedKeep(): Set<Long> = readSet(K_KEPT).mapNotNullTo(HashSet()) { it.toLongOrNull() }

    fun keep(id: Long) = writeSet(K_KEPT, (readSet(K_KEPT) + id.toString()).toList().takeLast(10_000).toSet())

    fun deletable(): Map<String, Long> = readSet(K_DELETABLE).associate { e ->
        e.substringBefore('|') to (e.substringAfter('|').toLongOrNull() ?: 0L)
    }

    fun setDeletable(frames: Map<String, Long>) =
        writeSet(K_DELETABLE, frames.entries.take(5_000).mapTo(LinkedHashSet()) { "${it.key}|${it.value}" })

    private fun readSet(key: String): Set<String> = runCatching {
        val a = JSONArray(prefs.getString(key, "[]"))
        (0 until a.length()).mapTo(LinkedHashSet()) { a.getString(it) }
    }.getOrDefault(emptySet())

    private fun writeSet(key: String, values: Set<String>) = prefs.edit().putString(key, JSONArray(values.toList()).toString()).apply()

    fun reset() = prefs.edit().clear().apply()

    private companion object {
        const val K_DISMISSED = "dismissed"
        const val K_VIEWED = "viewed"
        const val K_DELETABLE = "deletable"
        const val K_KEPT = "reviewed_keep"
    }
}

/**
 * Faz 3B-1 state for the screens. Looks only while the app is in front
 * ([pause] / [resume] from the activity lifecycle); no foreground service.
 * Moving to the Trash happens only from the user's tap.
 */
class SimilarRepository(private val appContext: Context) {
    private companion object {
        const val TAG = "CleanerPhotos"
    }

    private val scope = CoroutineScope(SupervisorJob() + com.bangiapps.aicleaner.work.QuietWork.dispatcher)
    private val finder = SimilarFinder(appContext)
    val store = SimilarStore(appContext)
    private val _state = MutableStateFlow<SimilarState>(SimilarState.Idle)
    val state: StateFlow<SimilarState> = _state.asStateFlow()

    private var job: Job? = null
    /** One flag per run, so a new run never revives the one that was told to stop. */
    private var stop = AtomicBoolean(false)
    @Volatile private var pausedAll: Boolean? = null
    private var lastAll = false

    fun start(all: Boolean = false) {
        val previous = job
        if (previous?.isActive == true && !stop.get()) return
        val mine = AtomicBoolean(false)
        stop = mine
        lastAll = all
        if (_state.value !is SimilarState.Ready || all) _state.value = SimilarState.Looking(0, 1)
        job = scope.launch {
            // A stopped run may still be on its last photo.
            previous?.join()
            val started = android.os.SystemClock.elapsedRealtime()
            val result = finder.find(
                all = all,
                dismissed = store.dismissed(),
                reviewedKeep = store.reviewedKeep(),
                onProgress = { p -> if (_state.value !is SimilarState.Ready || all) _state.value = SimilarState.Looking(p.done, p.total) },
                shouldStop = { mine.get() },
            )
            if (result.stopped) {
                if (stop === mine) pausedAll = all
                return@launch
            }
            pausedAll = null
            // Counts and time only (no names) so QA can read the run from logcat.
            android.util.Log.w(
                TAG,
                "similar: looked=${result.photosLooked} groups=${result.groups.size} frames=${result.trashCount} " +
                    "bytes=${result.trashBytes} ms=${android.os.SystemClock.elapsedRealtime() - started} model=${!result.modelMissing}",
            )
            publish(result)
        }
    }

    /** The app went to the background: stop between photos; the cache keeps the work. */
    fun pause() {
        if (job?.isActive == true) {
            stop.set(true)
            pausedAll = lastAll
        }
    }

    /** Back in front: continue a scan that [pause] stopped. */
    fun resume() {
        val all = pausedAll ?: return
        pausedAll = null
        start(all)
    }

    private fun publish(result: SimilarFinder.Result) {
        _state.value = SimilarState.Ready(result)
        store.setDeletable(result.groups.flatMap { g -> g.others.map { it.id.toString() to it.sizeBytes } }.toMap())
    }

    fun markViewed() = store.markViewed()

    /** "Not similar": this group is never offered again. */
    fun dismiss(group: SimilarGroup) {
        store.dismiss(group.key)
        drop(group)
    }

    /** Bytes moved, and how many chosen photos changed since the scan and stayed (audit 2.0 v64, item 3). */
    data class PhotoMove(val movedBytes: Long, val changed: Int, val moved: Int = 0)

    /**
     * Moves the chosen frames to the app's Trash (7 days, restorable). The
     * group's keeper never goes, whatever is passed in (item 4). Each photo is
     * checked against the scan right before it moves.
     */
    suspend fun moveToTrash(group: SimilarGroup, chosen: List<PhotoItem>): PhotoMove = withContext(Dispatchers.IO) {
        val safe = chosen.filter { it.id != group.keeper.id }
        if (!SimilarRules.keeperStillThere(group.keeper)) {
            drop(group)
            return@withContext PhotoMove(0L, safe.size)
        }
        val result = DeviceRepository(appContext).moveCheckedToTrash(safe.map(::scanned), CleanupGroup.SIMILAR_PHOTO)
        if (result.entries.isNotEmpty() || result.changed > 0) drop(group)
        PhotoMove(result.movedBytes, result.changed, result.entries.size)
    }

    private fun scanned(item: PhotoItem) = DeviceRepository.ScannedFile(item.path, item.scannedBytes, item.scannedModifiedMillis)

    private fun drop(group: SimilarGroup) {
        val ready = _state.value as? SimilarState.Ready ?: return
        publish(ready.result.copy(groups = ready.result.groups.filter { it.key != group.key }))
    }

    /** Faz 3B-2: one photo kept in a one-by-one review. */
    fun keepReviewed(photo: ReviewPhoto) {
        store.keep(photo.item.id)
        dropReview(photo)
    }

    /** Faz 3B-2: one photo to the app's Trash (7 days). Returns the moved bytes. */
    suspend fun trashReviewed(photo: ReviewPhoto): PhotoMove = withContext(Dispatchers.IO) {
        val group = if (photo.badKind != null) CleanupGroup.BAD_SHOT else CleanupGroup.PHOTO_TYPE
        val result = DeviceRepository(appContext).moveCheckedToTrash(listOf(scanned(photo.item)), group)
        if (result.entries.isNotEmpty() || result.changed > 0) dropReview(photo)
        PhotoMove(result.movedBytes, result.changed)
    }

    private fun dropReview(photo: ReviewPhoto) {
        val ready = _state.value as? SimilarState.Ready ?: return
        _state.value = SimilarState.Ready(
            ready.result.copy(
                badShots = ready.result.badShots.filter { it.item.id != photo.item.id },
                typed = ready.result.typed.filter { it.item.id != photo.item.id },
            ),
        )
    }

    fun reset() {
        store.reset()
        finder.clearCache()
        _state.value = SimilarState.Idle
    }
}
