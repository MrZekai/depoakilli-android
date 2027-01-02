package com.bangiapps.aicleaner.ui

import com.bangiapps.aicleaner.model.rowGroup
import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.data.DeviceRepository
import com.bangiapps.aicleaner.diagnostics.AppDiagnostics
import com.bangiapps.aicleaner.model.CleanableItem
import com.bangiapps.aicleaner.model.CleanupGroup
import com.bangiapps.aicleaner.model.ScanFocus
import com.bangiapps.aicleaner.model.StorageReviewSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Layer of [CleanerViewModel] (T3.5): Scan state and actions.
 * The layers form one inheritance chain so the public API stays on
 * CleanerViewModel while each concern lives in its own file.
 */
abstract class CleanerScanLayer(
    application: Application,
    repository: DeviceRepository,
) : CleanerAppCacheLayer(application, repository) {
    fun queueScanAfterPermission(focus: ScanFocus) {
        _state.update {
            it.copy(
                scanFocus = focus,
                pendingScanFocus = focus,
                smartCategoryReview = null,
                smartCategoryReviewIds = null,
            )
        }
    }

    fun refreshDashboard() {
        val current = _state.value
        if (
            current.dashboardRefreshing ||
            current.scanning ||
            current.whatsAppScanning ||
            current.cleanupInProgress
        ) return

        _state.update { it.copy(dashboardRefreshing = true, message = null) }
        refreshDeviceState()

        if (repository.hasAllFilesAccess()) {
            scan(ScanFocus.SMART)
        } else {
            _state.update { it.copy(dashboardRefreshing = false) }
        }
    }

    fun resumePendingScanAfterPermission() {
        val focus = _state.value.pendingScanFocus ?: return
        if (!repository.hasAllFilesAccess()) return
        _state.update { it.copy(pendingScanFocus = null) }
        scan(focus)
    }

    internal val shieldApp get() = getApplication<Application>() as? com.bangiapps.aicleaner.CleanerApplication

    /** [summary] with documents taken out and every other file marked (also after new answers). */
    internal fun shielded(summary: com.bangiapps.aicleaner.model.ScanSummary): com.bangiapps.aicleaner.model.ScanSummary {
        val app = shieldApp ?: return summary
        val split = app.shield.split(summary.items + summary.protectedItems)
        val learner = app.preferences.state.value
        return summary.copy(
            items = split.items
                .map { item ->
                    val kept = learner.preselect(item.rowGroup.name) == false
                    if (item.usuallyKept == kept) item else item.copy(usuallyKept = kept)
                }
                .sortedByDescending(CleanableItem::sizeBytes),
            protectedItems = split.protectedItems.sortedByDescending(CleanableItem::sizeBytes),
        )
    }

    /** The last look before a delete: drops what the shield protects right now, even if the list has not caught up. */
    internal fun unprotected(items: List<CleanableItem>): List<CleanableItem> {
        val shield = shieldApp?.shield ?: return items
        return items.filterNot { shield.isProtected(it.uri, it.sizeBytes, it.modifiedAtMillis) }
    }

    /** Works the plan's sums out before the screen asks for them, so no page waits for a few thousand files. */
    internal fun com.bangiapps.aicleaner.model.ScanSummary.prepared(): com.bangiapps.aicleaner.model.ScanSummary = apply {
        plan.suggestedBytes
        plan.askBytes
        plan.autoItems
        selectedBytes
        reviewBytes
        byCategory
    }

    /**
     * Changes the scanned lists off the main thread; [change] also learns
     * whether a list is the plan (a tool's own list is not). Waits for a running
     * scan or cleanup, and starts over when the list changed in the meantime.
     */
    internal suspend fun changeSummaries(
        change: (summary: com.bangiapps.aicleaner.model.ScanSummary, plan: Boolean) -> com.bangiapps.aicleaner.model.ScanSummary,
    ) {
        while (true) {
            val before = _state.first { !it.cleanupInProgress && !it.scanning }
            val (summary, plan) = withContext(Dispatchers.Default) {
                fun changed(input: com.bangiapps.aicleaner.model.ScanSummary, isPlan: Boolean) =
                    change(input, isPlan).let { if (it !== input) it.prepared() else it }
                changed(before.summary, before.scanFocus == ScanFocus.SMART) to
                    before.planSummary?.let { changed(it, true) }
            }
            var done = false
            _state.update { state ->
                done = state.summary === before.summary && state.planSummary === before.planSummary &&
                    !state.cleanupInProgress && !state.scanning
                if (done) state.copy(summary = summary, planSummary = plan) else state
            }
            if (done) return
        }
    }

    private var videoCopyJob: Job? = null

    /** After the plan is on screen: the same video saved twice. Joins the plan as files to ask about. */
    private fun findVideoCopies() {
        videoCopyJob?.cancel()
        videoCopyJob = viewModelScope.launch {
            runSuspendCatching {
                val twins = withContext(com.bangiapps.aicleaner.work.QuietWork.videoDispatcher) {
                    val job = kotlin.coroutines.coroutineContext[Job]
                    com.bangiapps.aicleaner.video.VideoTwinFinder(getApplication()).find(shouldStop = { job?.isActive == false })
                }
                if (twins.isEmpty()) return@runSuspendCatching
                val found = repository.videoCopies(twins)
                fun joined(summary: com.bangiapps.aicleaner.model.ScanSummary): com.bangiapps.aicleaner.model.ScanSummary {
                    val copies = repository.stillJoinable(found)
                    val uris = copies.mapTo(HashSet(), CleanableItem::uri)
                    // An exact copy or an installer keeps its own, stronger reason.
                    val auto = summary.items.filter { it.assessment.group.auto || it.protectedDuplicateUri != null }.mapTo(HashSet(), CleanableItem::uri)
                    return summary.copy(
                        items = (summary.items.filter { it.uri !in uris || it.uri in auto } + copies.filter { it.uri !in auto })
                            .sortedByDescending(CleanableItem::sizeBytes),
                    )
                }
                changeSummaries { summary, plan -> if (plan) joined(summary) else summary }
            }
        }
    }

    internal var scanJob: Job? = null

    /** Cancels a running scan; the screen closes immediately and a new scan can start. */
    fun cancelScan() {
        scanJob?.cancel()
        scanJob = null
        _state.update(CleanerStateReducers::scanCancelled)
    }

    /**
     * Quick plan scan on app open (T1.10): only with all-files access, never
     * while another scan runs, and only when there is no plan or it is older
     * than [QUICK_SCAN_MAX_AGE_HOURS]. Nothing is ever deleted automatically.
     */
    fun onAppOpened() {
        viewModelScope.launch {
            // Wait for the saved dashboard so a fresh summary is not rescanned.
            restoreJob?.join()
            val current = _state.value
            val hasPlan = current.planSummary != null ||
                (current.scanFocus == ScanFocus.SMART && current.lastScanCompleted)
            if (
                AutoScanPolicy.shouldScan(
                    hasAccess = repository.hasAllFilesAccess(),
                    scanning = current.scanning,
                    hasPlan = hasPlan,
                    planScannedAtElapsed = current.planScannedAtElapsed,
                    nowElapsed = SystemClock.elapsedRealtime(),
                    savedSummaryAtMillis = current.dashboardSnapshotAtMillis,
                    nowMillis = System.currentTimeMillis(),
                )
            ) {
                scan(ScanFocus.SMART)
            }
        }
    }

    /** Brings the Smart plan back after a tool scan replaced the shown results. */
    fun showPlan() {
        _state.update { state ->
            val stashed = state.planSummary
            if (state.scanning || state.scanFocus == ScanFocus.SMART || stashed == null) {
                state
            } else {
                state.copy(
                    summary = stashed,
                    planSummary = null,
                    scanFocus = ScanFocus.SMART,
                    lastScanCompleted = true,
                    smartCategoryReview = null,
                    smartCategoryReviewIds = null,
                )
            }
        }
    }

    /**
     * "Refresh" on a tool screen (B4): drops the cached storage index so the
     * same tool scans the storage again.
     */
    fun refreshToolScan() {
        if (_state.value.scanning) return
        repository.invalidateStorageIndex()
        scan(_state.value.scanFocus)
    }

    fun scan(focus: ScanFocus = ScanFocus.SMART) {
        if (_state.value.scanning) return
        if (!repository.hasAllFilesAccess()) {
            _state.update {
                it.copy(
                    scanFocus = focus,
                    message = getApplication<Application>().getString(R.string.message_all_files_required),
                )
            }
            return
        }
        appCacheRefreshJob?.cancel()
        // A new scan replaces the result set, so any sub-list opened on the
        // previous results is closed. A stale review left behind here kept its
        // title ("Old downloads") on the next tool's screen (QA v43 #06).
        storageReviewGeneration++
        storageReviewJob?.cancel()
        storageReviewJob = null
        val scanStartedAtElapsed = SystemClock.elapsedRealtime()
        AppDiagnostics.breadcrumb("scan_started", mapOf("focus" to focus.name))
        _state.update {
            // Keep the Smart plan while a tool scan borrows the results area.
            val stash = when {
                focus == ScanFocus.SMART -> null
                it.scanFocus == ScanFocus.SMART && it.lastScanCompleted -> it.summary
                else -> it.planSummary
            }
            it.copy(
                planSummary = stash,
                scanHashing = false,
                scanHashDoneBytes = 0L,
                scanHashTotalBytes = 0L,
                scanFoundByCategory = null,
                smartCategoryReview = null,
                smartCategoryReviewIds = null,
                storageReview = StorageReviewSummary(),
                storageReviewProgressFiles = 0,
                storageReviewProgressDirectories = 0,
                scanning = true,
                scanProgressFiles = 0,
                scanProgressDirectories = 0,
                scanFocus = focus,
                pendingScanFocus = null,
                lastScanCompleted = false,
                message = null,
            )
        }
        scanJob = viewModelScope.launch {
            runSuspendCatching {
                repository.scan(
                    focus = focus,
                    onProgress = { directories, files ->
                        _state.update { current ->
                            current.copy(
                                scanProgressDirectories = directories,
                                scanProgressFiles = files,
                            )
                        }
                    },
                    onHashProgress = { done, total ->
                        _state.update { current ->
                            current.copy(scanHashing = true, scanHashDoneBytes = done, scanHashTotalBytes = total)
                        }
                    },
                    onClassified = { found ->
                        _state.update { current -> current.copy(scanFoundByCategory = found) }
                    },
                )
            }.onSuccess { scanned ->
                // Documents leave the list before anything is shown.
                val summary = withContext(Dispatchers.Default) { shielded(scanned).prepared() }
                AppDiagnostics.breadcrumb(
                    "scan_completed",
                    mapOf(
                        "focus" to focus.name,
                        "files" to summary.scannedFileCount,
                        "bytes" to summary.scannedBytes,
                        "ms" to (SystemClock.elapsedRealtime() - scanStartedAtElapsed),
                        "limit_reached" to summary.scanLimitReached,
                    ),
                )
                val comprehensive = focus == ScanFocus.SMART || focus == ScanFocus.DEEP
                val recordsStorageChange = comprehensive || focus == ScanFocus.ANALYZE
                val analyzedAtMillis = if (recordsStorageChange) System.currentTimeMillis() else 0L
                val storageSnapshot = ioStorageSnapshot()
                val memorySnapshot = ioMemorySnapshot()
                val hasAllFilesAccess = repository.hasAllFilesAccess()
                // hasWhatsAppAccess() stats the WhatsApp media roots on disk.
                val hasWhatsAppAccess = withContext(Dispatchers.IO) { repository.hasWhatsAppAccess() }
                val storageChangeReport = if (recordsStorageChange) {
                    storageChangeStore.recordFileSnapshot(
                        storage = storageSnapshot,
                        storageTypes = summary.storageTypes,
                        analyzedAtMillis = analyzedAtMillis,
                    )
                } else {
                    _state.value.storageChange
                }

                _state.update {
                    it.copy(
                        lastScanFromCache = summary.fromCachedIndex,
                        summary = if (focus == ScanFocus.ANALYZE) {
                            it.summary.copy(
                                scannedFileCount = summary.scannedFileCount,
                                scannedBytes = summary.scannedBytes,
                                limitedAccess = summary.limitedAccess,
                                scanLimitReached = summary.scanLimitReached,
                                storageTypes = summary.storageTypes,
                                storagePreviews = summary.storagePreviews,
                                smartMediaTypes = summary.smartMediaTypes,
                            )
                        } else {
                            summary
                        },
                        dashboardCleanableBytes = if (comprehensive) {
                            summary.safeSuggestedBytes
                        } else {
                            it.dashboardCleanableBytes
                        },
                        dashboardReviewBytes = if (comprehensive) {
                            summary.reviewBytes
                        } else {
                            it.dashboardReviewBytes
                        },
                        dashboardCategoryBytes = if (comprehensive) {
                            summary.byCategory.mapValues { (_, items) -> items.sumOf(CleanableItem::sizeBytes) }
                        } else {
                            it.dashboardCategoryBytes
                        },
                        dashboardScannedFileCount = if (comprehensive) {
                            summary.scannedFileCount
                        } else {
                            it.dashboardScannedFileCount
                        },
                        dashboardScannedBytes = if (comprehensive) {
                            summary.scannedBytes
                        } else {
                            it.dashboardScannedBytes
                        },
                        dashboardSnapshotAtMillis = if (comprehensive) {
                            analyzedAtMillis
                        } else {
                            it.dashboardSnapshotAtMillis
                        },
                        storageChange = if (recordsStorageChange) {
                            storageChangeReport
                        } else {
                            it.storageChange
                        },
                        scanning = false,
                        dashboardRefreshing = false,
                        scanHashing = false,
                        lastScanCompleted = true,
                        planScannedAtElapsed = if (focus == ScanFocus.SMART) {
                            SystemClock.elapsedRealtime()
                        } else {
                            it.planScannedAtElapsed
                        },
                        storage = storageSnapshot,
                        memory = memorySnapshot,
                        hasAllFilesAccess = hasAllFilesAccess,
                        hasWhatsAppAccess = hasWhatsAppAccess,
                    )
                }
                if (comprehensive) {
                    persistDashboardSnapshot()
                }
                shieldApp?.shield?.read(summary.items)
                if (focus == ScanFocus.SMART) findVideoCopies()

                if (
                    recordsStorageChange &&
                    withContext(Dispatchers.Default) { repository.hasUsageAccess() }
                ) {
                    // Enrich the real storage snapshot asynchronously with
                    // Android-reported per-app cache values.
                    captureAppCacheForStorageChange = true
                    refreshAppCaches(force = true)
                }
            }.onFailure { error ->
                // A cancelled scan (ViewModel cleared, or a newer scan started)
                // is not a crash: reporting it would flood diagnostic logs and show a
                // false "scan failed" message.
                if (error is CancellationException) return@onFailure
                AppDiagnostics.captureException(
                    error,
                    "scan_failed",
                    mapOf("focus" to focus.name),
                )
                _state.update { current ->
                    current.copy(
                        scanning = false,
                        dashboardRefreshing = false,
                        scanHashing = false,
                        message = getApplication<Application>().getString(R.string.message_scan_failed),
                    )
                }
            }
        }
    }

    /**
     * "Select all" on look-alikes (D1): checks every unverified file in [ids]
     * byte for byte first (no ad), then selects the exact copies and leaves
     * each original; files that differ are marked "Not a copy". Already
     * verified files in [ids] are selected directly.
     */
    fun verifyAndSelectCopies(ids: Set<String>) {
        val current = _state.value
        if (current.verifySelectPercent != null || current.scanning || current.cleanupInProgress) return
        val targets = current.summary.items.filter {
            it.id in ids && it.assessment.group == CleanupGroup.DUPLICATE_UNVERIFIED && !it.verifiedDifferent
        }
        val direct = ids - targets.mapTo(HashSet(), CleanableItem::id)
        if (direct.isNotEmpty()) {
            _state.update { state ->
                state.copy(summary = state.summary.copy(items = PlanSelection.setItemsSelected(state.summary.items, direct, true, false)))
            }
        }
        if (targets.isEmpty()) return
        val total = targets.sumOf { it.sizeBytes * 2L }.coerceAtLeast(1L)
        _state.update { it.copy(verifySelectPercent = 0, verifyFeedback = null) }
        viewModelScope.launch {
            val results = LinkedHashMap<String, CleanableItem?>()
            var done = 0L
            for (item in targets) {
                val verified = runSuspendCatching {
                    repository.verifyDuplicate(item) { hashed, _ ->
                        val percent = (((done + hashed) * 100L) / total).toInt().coerceIn(0, 99)
                        _state.update { state -> state.copy(verifySelectPercent = percent) }
                    }
                }.getOrNull()
                results[item.id] = verified
                done += item.sizeBytes * 2L
            }
            _state.update { state ->
                val items = PlanSelection.selectVerifiedCopies(state.summary.items, results)
                val selected = PlanSelection.exactCopiesSelected(items, results)
                val app = getApplication<Application>()
                // K3: always say what happened, in all three cases, on the page
                // itself (a snackbar can sit under the page and go unseen).
                val feedback = if (selected == 0) {
                    app.getString(R.string.verify_none_exact)
                } else {
                    app.resources.getQuantityString(R.plurals.verify_selected_exact, selected, selected)
                }
                state.copy(
                    verifySelectPercent = null,
                    summary = state.summary.copy(items = items),
                    verifyFeedback = feedback,
                    message = feedback,
                )
            }
        }
    }

    /** Full content check of one look-alike copy; a mismatch removes it from the list. */
    fun verifyDuplicate(id: String) {
        val item = _state.value.summary.items.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val verified = runSuspendCatching { repository.verifyDuplicate(item) }.getOrNull()
            _state.update { state ->
                state.copy(summary = state.summary.copy(items = PlanSelection.applyVerification(state.summary.items, id, verified)))
            }
        }
    }

    /**
     * Deep duplicate check (T1B.6): full verification of the largest
     * look-alike groups. Started by the user only, never during a scan.
     */
    fun runDeepDuplicateCheck() {
        val current = _state.value
        if (current.deepCheckRunning || current.scanning || current.cleanupInProgress) return
        _state.update { it.copy(deepCheckRunning = true) }
        viewModelScope.launch {
            val results = runSuspendCatching { repository.verifyLargeDuplicateGroups(current.summary.items) }
                .getOrDefault(emptyMap())
            _state.update { state ->
                state.copy(
                    deepCheckRunning = false,
                    summary = state.summary.copy(items = PlanSelection.applyVerifications(state.summary.items, results)),
                )
            }
        }
    }

}
