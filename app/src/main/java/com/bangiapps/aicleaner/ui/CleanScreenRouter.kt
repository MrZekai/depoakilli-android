package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.bangiapps.aicleaner.model.CleanCategory
import com.bangiapps.aicleaner.model.ScanFocus
import com.bangiapps.aicleaner.ui.tools.PremiumCleanerToolScreen

@Composable
internal fun CleanScreen(
    state: CleanerUiState,
    onRequestAllFilesAccess: () -> Unit,
    onScan: () -> Unit,
    onToggleItem: (String) -> Unit,
    onToggleCategory: (CleanCategory) -> Unit,
    onSetItemsSelected: (ids: Set<String>, selected: Boolean, bulk: Boolean) -> Unit,
    onOpenCategoryReview: (CleanCategory, Set<String>?) -> Unit,
    onOpenStorageReview: (com.bangiapps.aicleaner.model.StorageFileType, Boolean) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRefreshInstalledApps: () -> Unit,
    onUninstallApp: (String) -> Unit,
    onToggleStorageReviewItem: (String) -> Unit,
    onToggleAllStorageReviewItems: () -> Unit,
    onClean: (Set<String>?) -> Unit,
    onCleanStorage: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleGroup: (com.bangiapps.aicleaner.model.CleanupGroup) -> Unit = {},
    onClearAppCaches: () -> Unit = {},
    viewModel: CleanerViewModel? = null,
    onDeepCheck: () -> Unit = {},
    onOpenFolder: (com.bangiapps.aicleaner.model.FolderSize) -> Unit = {},
    onOpenAppInfo: (String) -> Unit = {},
    onCloseSwipe: () -> Unit = {},
    autoOpenSuggestion: Boolean = false,
    onSuggestionOpened: () -> Unit = {},
    scrollToApps: Boolean = false,
    onScrolledToApps: () -> Unit = {},
    onMoreDecisions: () -> Unit = {},
) {
    if (
        state.scanFocus == ScanFocus.SMART ||
        (state.scanFocus == ScanFocus.ANALYZE && state.storageReview.type != null)
    ) {
        SmartCleanResultsScreen(
            state = state,
            onRequestAllFilesAccess = onRequestAllFilesAccess,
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
            onToggleGroup = onToggleGroup,
            onClearAppCaches = onClearAppCaches,
            onOpenSwipeReview = { group -> viewModel?.openSwipeReview(group) },
            onOpenPlanGrid = { group, items -> viewModel?.openPlanGroupGrid(group, items) },
            onSwipeMark = { delete -> viewModel?.swipeMark(delete) },
            onSwipeUndo = { viewModel?.swipeUndo() },
            onSwipeGrid = { viewModel?.switchSwipeToGrid() },
            onSwipeFinished = { viewModel?.closeSwipeReview(clearMarks = true) },
            onCancelScan = { viewModel?.cancelScan() },
            onDeepCheck = onDeepCheck,
            onOpenFolder = { folder ->
                viewModel?.openFolderReview(folder)
                onOpenFolder(folder)
            },
            onOpenAppInfo = onOpenAppInfo,
            onCloseSwipe = onCloseSwipe,
            autoOpenSuggestion = autoOpenSuggestion,
            onSuggestionOpened = onSuggestionOpened,
            onVerifyAndSelect = { ids -> viewModel?.verifyAndSelectCopies(ids) },
            scrollToApps = scrollToApps,
            onScrolledToApps = onScrolledToApps,
            onExcludeFolder = { root, path -> viewModel?.excludeFolder(root, path) },
            onMoreDecisions = onMoreDecisions,
        )
        return
    }

    if (state.scanFocus == ScanFocus.ANALYZE) {
        StorageAnalyzerScreen(
            state = state,
            onRequestAllFilesAccess = onRequestAllFilesAccess,
            onScan = onScan,
            onReviewType = { type -> onOpenStorageReview(type, false) },
            modifier = modifier,
            onRefresh = { viewModel?.refreshToolScan() },
        )
        return
    }

    // Every remaining focus is a tool scan (the old generic results list is removed, T3.1).
    PremiumCleanerToolScreen(
        state = state,
        onRequestAllFilesAccess = onRequestAllFilesAccess,
        onScan = onScan,
        onToggleItem = onToggleItem,
        onSetItemsSelected = onSetItemsSelected,
        onClean = onClean,
        modifier = modifier,
        onCancelScan = { viewModel?.cancelScan() },
        onRefresh = { viewModel?.refreshToolScan() },
        onVerifyAndSelect = { ids -> viewModel?.verifyAndSelectCopies(ids) },
    )
}
