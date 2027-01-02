package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.AppPlan
import com.bangiapps.aicleaner.model.CleanCategory
import com.bangiapps.aicleaner.model.CleanableItem
import com.bangiapps.aicleaner.model.CleanupGroup
import com.bangiapps.aicleaner.model.FolderSize
import com.bangiapps.aicleaner.model.IndexedFile
import com.bangiapps.aicleaner.model.InstalledAppEntry
import com.bangiapps.aicleaner.model.PlanFigures
import com.bangiapps.aicleaner.model.ScanSummary
import com.bangiapps.aicleaner.model.StorageFileType
import com.bangiapps.aicleaner.model.StorageReviewSummary
import com.bangiapps.aicleaner.model.swipeItemsFor
import com.bangiapps.aicleaner.rewards.RewardRules
import com.bangiapps.aicleaner.rewards.RewardStore
import com.bangiapps.aicleaner.ui.common.DeleteConfirmDialog
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.media.MediaPreviewFile
import com.bangiapps.aicleaner.ui.review.SwipeReviewScreen
import com.bangiapps.aicleaner.ui.review.SwipeReviewState
import com.bangiapps.aicleaner.ui.smart.*
import com.bangiapps.aicleaner.ui.smart.PLAN_APPS_KEY
import com.bangiapps.aicleaner.ui.smart.PlanTiers
import com.bangiapps.aicleaner.ui.smart.cleanupPlanItems

/** Faz 5 palette for the smart screens: Accent page, black cards, Accent accent. */
internal val SmartBackground = com.bangiapps.aicleaner.ui.theme.PageBg
internal val SmartCard = com.bangiapps.aicleaner.ui.theme.CardBg
internal val SmartCardAlt = com.bangiapps.aicleaner.ui.theme.CardChip
internal val SmartTextSecondary = com.bangiapps.aicleaner.ui.theme.OnCardSoft
internal val SmartCyan = com.bangiapps.aicleaner.ui.theme.Accent
internal val SmartGreen = com.bangiapps.aicleaner.ui.theme.Accent

internal data class SmartPreviewFile(
    val uri: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val modifiedAtMillis: Long,
    val relativePath: String,
)

internal fun CleanableItem.toSmartPreview() = SmartPreviewFile(
    uri = uri,
    name = name,
    sizeBytes = sizeBytes,
    mimeType = mimeType,
    modifiedAtMillis = modifiedAtMillis,
    relativePath = relativePath,
)

internal fun SmartPreviewFile.toMediaPreview() = MediaPreviewFile(
    uri = uri,
    name = name,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
)

internal fun IndexedFile.toSmartPreview() = SmartPreviewFile(
    uri = uri,
    name = name,
    sizeBytes = sizeBytes,
    mimeType = mimeType,
    modifiedAtMillis = modifiedAtMillis,
    relativePath = relativePath,
)

@Composable
internal fun SmartCleanResultsScreen(
    state: CleanerUiState,
    onRequestAllFilesAccess: () -> Unit,
    onScan: () -> Unit,
    onToggleItem: (String) -> Unit,
    onToggleCategory: (CleanCategory) -> Unit,
    onSetItemsSelected: (ids: Set<String>, selected: Boolean, bulk: Boolean) -> Unit,
    onOpenCategoryReview: (CleanCategory, Set<String>?) -> Unit,
    onOpenStorageReview: (StorageFileType, Boolean) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRefreshInstalledApps: () -> Unit,
    onUninstallApp: (String) -> Unit,
    onToggleStorageReviewItem: (String) -> Unit,
    onToggleAllStorageReviewItems: () -> Unit,
    onClean: (Set<String>?) -> Unit,
    onCleanStorage: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleGroup: (CleanupGroup) -> Unit = {},
    onClearAppCaches: () -> Unit = {},
    planHeader: LazyListScope.() -> Unit = {},
    onCancelScan: () -> Unit = {},
    onOpenSwipeReview: (CleanupGroup) -> Unit = {},
    onOpenPlanGrid: (CleanupGroup?, List<CleanableItem>) -> Unit = { _, items ->
        if (items.isNotEmpty()) {
            onOpenCategoryReview(items.first().assessment.category, items.mapTo(linkedSetOf(), CleanableItem::id))
        }
    },
    onSwipeMark: (Boolean) -> Unit = {},
    onSwipeUndo: () -> Unit = {},
    onSwipeGrid: () -> Unit = {},
    onSwipeFinished: () -> Unit = {},
    onDeepCheck: () -> Unit = {},
    onOpenFolder: (FolderSize) -> Unit = {},
    onOpenAppInfo: (String) -> Unit = {},
    onExcludeFolder: (volumeRoot: String, relativePath: String) -> Unit = { _, _ -> },
    onCloseSwipe: () -> Unit = {},
    autoOpenSuggestion: Boolean = false,
    onSuggestionOpened: () -> Unit = {},
    onVerifyAndSelect: (Set<String>) -> Unit = {},
    scrollToApps: Boolean = false,
    onScrolledToApps: () -> Unit = {},
    onMoreDecisions: () -> Unit = {},
) {
    val swipeGroup = state.swipeReviewGroup
    val swipe = swipeGroup?.let(state.swipeStates::get)
    if (swipe != null && state.hasAllFilesAccess && !state.scanning) {
        SwipeReviewScreen(
            review = swipe,
            items = remember(swipeGroup, state.summary.items) { swipeItemsFor(swipeGroup, state.summary.items) },
            onMark = onSwipeMark,
            onUndo = onSwipeUndo,
            onShowGrid = onSwipeGrid,
            onConfirmClean = { ids ->
                onSetItemsSelected(ids, true, false)
                onClean(ids)
                onSwipeFinished()
            },
            modifier = modifier,
            groupTitle = stringResource(swipeGroup.titleRes),
            onClose = onCloseSwipe,
            dailyUsed = state.rewards.decisionsToday(RewardStore.today()),
            dailyLimit = state.rewards.decisionLimit(RewardStore.today()),
            onMoreDecisions = onMoreDecisions,
        )
        return
    }
    when {
        !state.hasAllFilesAccess -> SmartAccessRequired(
            onRequest = onRequestAllFilesAccess,
            modifier = modifier,
        )

        state.scanning -> SmartScanningState(state = state, onCancel = onCancelScan, modifier = modifier)
        !state.lastScanCompleted -> SmartEmptyState(onScan = onScan, modifier = modifier)
        else -> SmartResultsContent(
            summary = state.summary,
            activeCategoryReview = state.smartCategoryReview,
            activeCategoryReviewIds = state.smartCategoryReviewIds,
            installedApps = state.installedApps,
            loadingApps = state.loadingApps,
            hasUsageAccess = state.hasUsageAccess,
            storageReview = state.storageReview,
            storageReviewProgressFiles = state.storageReviewProgressFiles,
            storageReviewProgressDirectories = state.storageReviewProgressDirectories,
            cleanupInProgress = state.cleanupInProgress,
            onScan = onScan,
            onToggleItem = onToggleItem,
            onToggleCategory = onToggleCategory,
            onSetItemsSelected = onSetItemsSelected,
            onOpenCategoryReview = onOpenCategoryReview,
            onOpenStorageReview = onOpenStorageReview,
            onRequestUsageAccess = onRequestUsageAccess,
            onRefreshInstalledApps = onRefreshInstalledApps,
            onUninstallApp = onUninstallApp,
            onToggleStorageReviewItem = onToggleStorageReviewItem,
            onToggleAllStorageReviewItems = onToggleAllStorageReviewItems,
            onClean = onClean,
            onCleanStorage = onCleanStorage,
            modifier = modifier,
            appCacheBytes = state.appCache.totalCacheBytes.takeIf { state.hasUsageAccess },
            onToggleGroup = onToggleGroup,
            onClearAppCaches = onClearAppCaches,
            planHeader = planHeader,
            onOpenSwipeReview = onOpenSwipeReview,
            onOpenPlanGrid = onOpenPlanGrid,
            deepCheckRunning = state.deepCheckRunning,
            onDeepCheck = onDeepCheck,
            onOpenFolder = onOpenFolder,
            onOpenAppInfo = onOpenAppInfo,
            onExcludeFolder = onExcludeFolder,
            sharedFigures = remember(
                state.scanFocus,
                state.summary,
                state.planSummary,
                state.installedApps,
                state.hasUsageAccess,
            ) { state.planFigures() },
            autoOpenSuggestion = autoOpenSuggestion,
            onSuggestionOpened = onSuggestionOpened,
            onVerifyAndSelect = onVerifyAndSelect,
            verifySelectPercent = state.verifySelectPercent,
            verifyFeedback = state.verifyFeedback,
            scrollToApps = scrollToApps,
            onScrolledToApps = onScrolledToApps,
            decisionsToday = state.rewards.decisionLimit(RewardStore.today()),
        )
    }
}

@Composable
internal fun SmartResultsContent(
    summary: ScanSummary,
    activeCategoryReview: CleanCategory?,
    activeCategoryReviewIds: Set<String>?,
    installedApps: List<InstalledAppEntry>,
    loadingApps: Boolean,
    hasUsageAccess: Boolean,
    storageReview: StorageReviewSummary,
    storageReviewProgressFiles: Int,
    storageReviewProgressDirectories: Int,
    cleanupInProgress: Boolean,
    onScan: () -> Unit,
    onToggleItem: (String) -> Unit,
    onToggleCategory: (CleanCategory) -> Unit,
    onSetItemsSelected: (ids: Set<String>, selected: Boolean, bulk: Boolean) -> Unit,
    onOpenCategoryReview: (CleanCategory, Set<String>?) -> Unit,
    onOpenStorageReview: (StorageFileType, Boolean) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRefreshInstalledApps: () -> Unit,
    onUninstallApp: (String) -> Unit,
    onToggleStorageReviewItem: (String) -> Unit,
    onToggleAllStorageReviewItems: () -> Unit,
    onClean: (Set<String>?) -> Unit,
    onCleanStorage: () -> Unit,
    modifier: Modifier,
    appCacheBytes: Long?,
    onToggleGroup: (CleanupGroup) -> Unit,
    onClearAppCaches: () -> Unit,
    planHeader: LazyListScope.() -> Unit,
    onOpenSwipeReview: (CleanupGroup) -> Unit,
    onOpenPlanGrid: (CleanupGroup?, List<CleanableItem>) -> Unit,
    deepCheckRunning: Boolean,
    onDeepCheck: () -> Unit,
    onOpenFolder: (FolderSize) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onExcludeFolder: (volumeRoot: String, relativePath: String) -> Unit,
    sharedFigures: PlanFigures? = null,
    autoOpenSuggestion: Boolean = false,
    onSuggestionOpened: () -> Unit = {},
    onVerifyAndSelect: (Set<String>) -> Unit = {},
    verifySelectPercent: Int? = null,
    verifyFeedback: String? = null,
    scrollToApps: Boolean = false,
    onScrolledToApps: () -> Unit = {},
    decisionsToday: Int = RewardRules.DAILY_DECISIONS,
) {
    var previewItemId by remember { mutableStateOf<String?>(null) }
    var previewStorageItemId by remember { mutableStateOf<String?>(null) }
    var showUnusedAppsReview by remember { mutableStateOf(false) }

    // V8: the largest-apps rows need the app list once Usage Access is on.
    LaunchedEffect(hasUsageAccess) {
        if (hasUsageAccess && installedApps.isEmpty() && !loadingApps) onRefreshInstalledApps()
    }

    val unusedApps = remember(installedApps, hasUsageAccess) {
        unusedAppsForSmartReview(installedApps, hasUsageAccess)
    }

    val category = activeCategoryReview
    if (category != null) {
        val reviewItems = remember(summary, category, activeCategoryReviewIds) {
            summary.byCategory[category].orEmpty().let { allItems ->
                activeCategoryReviewIds?.let { ids -> allItems.filter { it.id in ids } } ?: allItems
            }
        }
        CategoryDetailPage(
            category = category,
            items = reviewItems,
            cleanupInProgress = cleanupInProgress,
            onToggleCategory = {
                // D1: the user's "Select all" works both ways; look-alikes are checked first.
                val candidates = PlanSelection.selectAllCandidates(reviewItems)
                val ids = candidates.mapTo(linkedSetOf(), CleanableItem::id)
                if (PlanSelection.needsVerification(reviewItems)) {
                    onVerifyAndSelect(ids)
                } else {
                    onSetItemsSelected(ids, PlanSelection.selectAllTarget(reviewItems), false)
                }
            },
            verifyingPercent = verifySelectPercent,
            verifyFeedback = verifyFeedback,
            onToggleItem = onToggleItem,
            onPreview = { previewItemId = it.id },
            onCleanSelected = { ids -> onClean(ids) },
            modifier = modifier,
        )
        previewItemId?.let { itemId ->
            summary.items.firstOrNull { it.id == itemId }?.let { item ->
                FilePreviewDialog(
                    file = item.toSmartPreview(),
                    selected = item.selected,
                    reason = assessmentReason(item.assessment),
                    onToggleSelection = { onToggleItem(item.id) },
                    onDismiss = { previewItemId = null },
                    onExcludeFolder = if (item.assessment.group.auto || !canExcludeFolder(item.relativePath)) {
                        null
                    } else {
                        {
                            previewItemId = null
                            onExcludeFolder(item.volumeRoot, item.relativePath)
                        }
                    },
                )
            }
        }
        return
    }

    val storageType = storageReview.type
    if (storageType != null) {
        StorageDetailPage(
            type = storageType,
            review = storageReview,
            progressFiles = storageReviewProgressFiles,
            progressDirectories = storageReviewProgressDirectories,
            cleanupInProgress = cleanupInProgress,
            onToggleItem = onToggleStorageReviewItem,
            onToggleAll = onToggleAllStorageReviewItems,
            onPreview = { previewStorageItemId = it.id },
            onCleanSelected = onCleanStorage,
            modifier = modifier,
        )
        previewStorageItemId?.let { itemId ->
            storageReview.items.firstOrNull { it.id == itemId }?.let { item ->
                FilePreviewDialog(
                    file = item.file.toSmartPreview(),
                    selected = item.selected,
                    reason = stringResource(R.string.storage_review_manual_reason),
                    onToggleSelection = { onToggleStorageReviewItem(item.id) },
                    onDismiss = { previewStorageItemId = null },
                    onExcludeFolder = if (canExcludeFolder(item.file.relativePath)) {
                        {
                            previewStorageItemId = null
                            onExcludeFolder(item.file.volumeRoot, item.file.relativePath)
                        }
                    } else {
                        null
                    },
                )
            }
        }
        return
    }

    val plan = summary.plan
    val deepCheck = remember(summary.items) { PlanSelection.deepCheckCandidates(summary.items) }
    val findingsApps = if (hasUsageAccess && installedApps.isNotEmpty()) unusedApps else null
    // C1: the same figures Home reads (no second calculation here).
    val figures = sharedFigures ?: PlanFigures.of(plan, findingsApps)
    // C2: "My pick" asks once through the shared confirmation, list visible on request.
    var suggestConfirm by rememberSaveable { mutableStateOf(false) }
    var suggestShowList by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoOpenSuggestion) {
        if (autoOpenSuggestion) {
            if (figures.showsSuggestion) suggestConfirm = true
            onSuggestionOpened()
        }
    }
    if (suggestConfirm) {
        val suggested = plan.suggestedItems
        DeleteConfirmDialog(
            items = suggested,
            inProgress = cleanupInProgress,
            initiallyShowAll = suggestShowList,
            onDismiss = {
                suggestConfirm = false
                suggestShowList = false
            },
            onConfirm = { ids ->
                suggestConfirm = false
                suggestShowList = false
                // The app's own pick: bulk = true keeps camera files and look-alikes out (D1).
                onSetItemsSelected(ids, true, true)
                onClean(ids)
            },
        )
    }
    // Y7 tier 1 on the plan page: the same confirmation as Home's big button.
    var safeConfirm by rememberSaveable { mutableStateOf(false) }
    val safeItems = remember(plan) { plan.autoItems.filter(CleanableItem::selected) }
    if (safeConfirm && safeItems.isNotEmpty()) {
        DeleteConfirmDialog(
            items = safeItems,
            inProgress = cleanupInProgress,
            onDismiss = { safeConfirm = false },
            onConfirm = { ids ->
                safeConfirm = false
                onClean(ids)
            },
        )
    }
    // E1: the apps section (real icons, Android's own uninstall or settings screens).
    val context = androidx.compose.ui.platform.LocalContext.current
    val appRows = remember(installedApps, hasUsageAccess) {
        AppPlan.rows(installedApps, hasUsageAccess, context.packageName)
    }
    val appsNotePrefs = remember { context.getSharedPreferences("plan_apps", android.content.Context.MODE_PRIVATE) }
    // The one-line note shows until the user has actually had it on screen once
    // (marked from the note item itself, not merely when rows exist).
    val showAppsNote = remember { !appsNotePrefs.getBoolean("note_seen", false) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // Home's "Apps hold X more" line lands on this section.
    LaunchedEffect(scrollToApps) {
        if (!scrollToApps) return@LaunchedEffect
        repeat(40) {
            val target = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == PLAN_APPS_KEY }
            if (target != null) {
                listState.animateScrollToItem(target.index)
                onScrolledToApps()
                return@LaunchedEffect
            }
            if (!listState.canScrollForward) {
                onScrolledToApps()
                return@LaunchedEffect
            }
            listState.scrollBy(500f)
        }
        onScrolledToApps()
    }
    PageFrame(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            planHeader(this)
            cleanupPlanItems(
                plan = plan,
                figures = figures,
                onConfirmSuggested = { suggestConfirm = true },
                onSeeSuggested = {
                    suggestShowList = true
                    suggestConfirm = true
                },
                appCacheBytes = appCacheBytes,
                unusedApps = findingsApps,
                onOpenRow = { row ->
                    val group = row.group
                    if (group != null && group in SwipeReviewState.SWIPE_GROUPS) {
                        onOpenSwipeReview(group)
                    } else {
                        onOpenPlanGrid(group, row.items)
                    }
                },
                onClearAppCaches = onClearAppCaches,
                onOpenUnusedApps = {
                    if (!hasUsageAccess) onRequestUsageAccess() else showUnusedAppsReview = true
                },
                onScanAgain = onScan,
                deepCheck = deepCheck,
                deepCheckRunning = deepCheckRunning,
                onDeepCheck = onDeepCheck,
                biggestFolders = summary.biggestFolders,
                hiddenKeptCount = summary.hiddenKeptCount,
                onOpenFolder = onOpenFolder,
                appRows = appRows,
                onOpenAppInfo = onOpenAppInfo,
                onUninstallApp = onUninstallApp,
                onRequestUsageAccess = onRequestUsageAccess,
                showAppsNote = showAppsNote,
                onAppsNoteShown = { appsNotePrefs.edit().putBoolean("note_seen", true).apply() },
                tiers = PlanTiers(
                    safeItems = safeItems,
                    onCleanSafe = { safeConfirm = true },
                    decisionsToday = decisionsToday,
                ),
            )
        }
    }

    previewItemId?.let { itemId ->
        summary.items.firstOrNull { it.id == itemId }?.let { item ->
            FilePreviewDialog(
                file = item.toSmartPreview(),
                selected = item.selected,
                reason = assessmentReason(item.assessment),
                onToggleSelection = { onToggleItem(item.id) },
                onDismiss = { previewItemId = null },
                onExcludeFolder = if (item.assessment.group.auto || !canExcludeFolder(item.relativePath)) {
                    null
                } else {
                    {
                        previewItemId = null
                        onExcludeFolder(item.volumeRoot, item.relativePath)
                    }
                },
            )
        }
    }

    if (showUnusedAppsReview) {
        UnusedAppsReviewDialog(
            apps = unusedApps,
            onUninstallApp = onUninstallApp,
            onDismiss = { showUnusedAppsReview = false },
        )
    }
}

internal val PERSONAL_STORAGE_TYPES = setOf(StorageFileType.IMAGES, StorageFileType.VIDEOS, StorageFileType.DOCUMENTS)

/** V8: the five biggest apps the user installed (system apps left out). */
internal fun largestUserApps(apps: List<InstalledAppEntry>, limit: Int = 5): List<InstalledAppEntry> =
    apps.asSequence()
        .filterNot(InstalledAppEntry::systemApp)
        .filter { it.totalBytes > 0L }
        .sortedByDescending(InstalledAppEntry::totalBytes)
        .take(limit)
        .toList()
