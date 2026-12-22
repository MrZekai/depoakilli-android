package com.bangiapps.aicleaner.ui

import com.bangiapps.aicleaner.model.InstalledAppEntry
import com.bangiapps.aicleaner.model.PlanFigures
import com.bangiapps.aicleaner.model.ScanFocus
import com.bangiapps.aicleaner.model.ScanSummary
import com.bangiapps.aicleaner.ui.smart.unusedAppsForSmartReview

/**
 * The Smart scan result, wherever it currently lives: the results area after a
 * Smart scan, or the stash a tool scan keeps while it borrows that area.
 */
internal fun CleanerUiState.smartSummary(): ScanSummary? = when {
    scanFocus == ScanFocus.SMART && summary.scannedFileCount > 0 -> summary
    else -> planSummary?.takeIf { it.scannedFileCount > 0 }
}

/** Unused apps on the findings list: only with Usage access and a loaded app list. */
internal fun CleanerUiState.findingsUnusedApps(): List<InstalledAppEntry>? =
    if (hasUsageAccess && installedApps.isNotEmpty()) unusedAppsForSmartReview(installedApps, true) else null

/** C1: Home, the findings list and the Tools tiles all read these figures. */
internal fun CleanerUiState.planFigures(): PlanFigures? =
    smartSummary()?.let { PlanFigures.of(it.plan, findingsUnusedApps()) }
