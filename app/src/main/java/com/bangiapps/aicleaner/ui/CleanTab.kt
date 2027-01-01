package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.data.TrashEntry
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.CleanCategory
import com.bangiapps.aicleaner.model.FolderSize
import com.bangiapps.aicleaner.model.ScanFocus
import com.bangiapps.aicleaner.model.StorageFileType
import com.bangiapps.aicleaner.ui.common.BigRow
import com.bangiapps.aicleaner.ui.common.DeleteConfirmDialog
import com.bangiapps.aicleaner.ui.common.GiantNumber
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.MainButton
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.PageLabel
import com.bangiapps.aicleaner.ui.common.rememberGiantScale
import com.bangiapps.aicleaner.ui.robot.Robot
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.smart.ScanProgressBody
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import java.text.NumberFormat

/** What Home's "easy part is done" rows open (T5.1). */
internal data class HomeHardActions(
    val onOpenMedia: () -> Unit,
    val onOpenApps: () -> Unit,
    val onOpenFolder: (FolderSize?) -> Unit,
    val onOpenDuplicates: () -> Unit,
)

/**
 * Home (T5.1): one giant figure and one giant button on Accent. Without access
 * it shows how full the phone is and MAKE ROOM (the disclosure opens first,
 * no system screen opens by itself). While a scan runs it shows the bytes
 * found so far (measured, never animated up). With a plan it shows "Up to X"
 * and CLEAN UP; when the easy part is done it lists what is taking space and
 * never calls a full phone clean.
 */
@Composable
internal fun CleanTab(
    state: CleanerUiState,
    onAllowAccess: () -> Unit,
    onCancelScan: () -> Unit,
    onStartScan: () -> Unit,
    onClean: (Set<String>) -> Unit,
    onToggleItem: (String) -> Unit,
    onOpenFindings: () -> Unit,
    onOpenTrash: () -> Unit,
    hardActions: HomeHardActions,
    modifier: Modifier = Modifier,
    accessDeniedOnce: Boolean = false,
    onOpenSettings: () -> Unit = onAllowAccess,
    onOpenAppsSection: () -> Unit = onOpenFindings,
    /** A goal chip: bytes to free. */
    onGoal: (Long) -> Unit = {},
    /** Faz 3A-1 Z1: "Watch on · last check …" under the giant button. */
    watchLine: (@Composable () -> Unit)? = null,
    /** Faz 3A-1 Z1: this week's card or the one-time offer. */
    watchCard: (@Composable () -> Unit)? = null,
) {
    val showingPlan = state.scanFocus == ScanFocus.SMART && state.summary.scannedFileCount > 0
    val savedSummary = !showingPlan && state.dashboardSnapshotAtMillis > 0L
    val plan = state.summary.plan
    // C1: "up to X" is tier 1 plus the findings list (unused apps included),
    // from the same PlanFigures the findings screen and the Tools tiles read.
    val figures = state.planFigures()
    // Faz 6 (E1): what big apps hold beyond "up to X" (only apps still in use).
    val ownPackage = androidx.compose.ui.platform.LocalContext.current.packageName
    val appsMoreBytes = remember(state.installedApps, state.hasUsageAccess) {
        com.bangiapps.aicleaner.model.AppPlan.moreBytes(
            com.bangiapps.aicleaner.model.AppPlan.rows(state.installedApps, state.hasUsageAccess, ownPackage),
            state.findingsUnusedApps(),
        )
    }
    val potentialBytes = when {
        figures != null -> figures.homeMaxBytes
        savedSummary -> state.dashboardCleanableBytes + state.dashboardReviewBytes
        else -> 0L
    }
    val safeBytes = when {
        figures != null -> figures.safeBytes
        savedSummary -> state.dashboardCleanableBytes
        else -> 0L
    }
    val planIsTidy = potentialBytes < com.bangiapps.aicleaner.data.CleaningThresholds.PLAN_MIN_BYTES
    val usedPercent = HomeLogic.usedPercent(state.storage.totalBytes, state.storage.availableBytes)
    val mode = HomeLogic.mode(
        hasAccess = state.hasAllFilesAccess,
        scanning = state.scanning,
        hasPlan = showingPlan || savedSummary,
        planIsTidy = planIsTidy,
        usedPercent = usedPercent,
    )
    val baseScale = rememberGiantScale()
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val screenHeightDp = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    var confirmSafe by rememberSaveable { mutableStateOf(false) }

    PageFrame(modifier = modifier) {
        BoxWithConstraints {
            val viewport = maxHeight
            // D7: the scale fits the height left between the status bar and the
            // banner, one size smaller when the Trash line is shown.
            val scale = if (mode == HomeMode.PLAN || mode == HomeMode.TIDY) {
                com.bangiapps.aicleaner.ui.theme.GiantScale.forHome(
                    screenHeightDp = screenHeightDp,
                    availableHeightDp = viewport.value,
                    fontScale = fontScale,
                    trashLine = state.trashEntries.isNotEmpty(),
                    extraLinks = if (appsMoreBytes > 0L && showingPlan) 1 else 0,
                )
            } else {
                baseScale
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewport)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                when (mode) {
                    HomeMode.FIRST_RUN, HomeMode.READY -> FirstRunHome(
                        usedPercent = usedPercent,
                        state = state,
                        scale = scale,
                        onMakeRoom = when {
                            mode == HomeMode.READY -> onStartScan
                            accessDeniedOnce -> onOpenSettings
                            else -> onAllowAccess
                        },
                        deniedOnce = accessDeniedOnce && mode == HomeMode.FIRST_RUN,
                    )
                    HomeMode.SCANNING -> ScanProgressBody(state = state, scale = scale, onCancel = onCancelScan)
                    HomeMode.PLAN -> PlanHome(
                        potentialBytes = potentialBytes,
                        safeBytes = safeBytes,
                        scale = scale,
                        busy = state.cleanupInProgress,
                        state = state,
                        onOpenTrash = onOpenTrash,
                        onGoal = onGoal,
                        onCleanUp = {
                            when (HomeLogic.cleanAction(showingPlan, plan.selectedBytes)) {
                                HomeLogic.CleanAction.CONFIRM_SAFE -> confirmSafe = true
                                HomeLogic.CleanAction.OPEN_FINDINGS -> onOpenFindings()
                                HomeLogic.CleanAction.SCAN -> onStartScan()
                            }
                        },
                        onSeeRest = if (showingPlan && plan.reviewBytes > 0L) onOpenFindings else null,
                        appsMoreBytes = if (showingPlan) appsMoreBytes else 0L,
                        onOpenApps = onOpenAppsSection,
                        watchLine = watchLine,
                        watchCard = watchCard,
                    )
                    HomeMode.HARD -> HardHome(
                        state = state,
                        showingPlan = showingPlan,
                        usedPercent = usedPercent,
                        actions = hardActions,
                        onOpenTrash = onOpenTrash,
                    )
                    HomeMode.TIDY -> TidyHome(
                        scale = scale,
                        onCheckAgain = onStartScan,
                        trashEntries = state.trashEntries,
                        onOpenTrash = onOpenTrash,
                        watchLine = watchLine,
                        watchCard = watchCard,
                    )
                }
            }
        }
    }

    if (confirmSafe && mode == HomeMode.PLAN) {
        val items = plan.selectedItems
        // B1: the shared confirmation writes the real split (Trash vs permanent)
        // of these files; "see all" opens the list where files can be removed.
        // D2: group rows the user can untick or open; only the ticked ids are cleaned.
        DeleteConfirmDialog(
            items = items,
            inProgress = state.cleanupInProgress,
            onDismiss = { confirmSafe = false },
            onConfirm = { ids ->
                confirmSafe = false
                onClean(ids)
            },
        )
    }
}

@Composable
private fun percentText(percent: Int?): String {
    val locale = LocalConfiguration.current.locales[0]
    return if (percent == null) "…" else NumberFormat.getPercentInstance(locale).format(percent / 100.0)
}

@Composable
private fun FirstRunHome(
    usedPercent: Int?,
    state: CleanerUiState,
    scale: com.bangiapps.aicleaner.ui.theme.GiantScale,
    onMakeRoom: () -> Unit,
    deniedOnce: Boolean,
) {
    Column {
        HomeHeader()
        Spacer(Modifier.height(18.dp))
        HomeFigure(
            label = stringResource(R.string.home_first_label),
            figure = percentText(usedPercent),
            under = stringResource(R.string.home_first_sub, ByteFormatter.format(state.storage.availableBytes)),
            scale = scale,
            pose = RobotPose.HELLO,
        )
        Spacer(Modifier.height(18.dp))
        StorageMap(state.storage, emptyList(), height = scale.mapDp.dp)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(20.dp))
        if (deniedOnce) {
            // T2.1: back from Android's screen without access: one sentence and "Open settings".
            Text(
                stringResource(R.string.access_not_granted),
                color = Ink,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = AppWeights.Strong,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
        }
        MainButton(
            label = stringResource(if (deniedOnce) R.string.open_settings else R.string.home_cta_make_room),
            onClick = onMakeRoom,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.home_trust_line),
            color = InkSoft,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = AppWeights.Strong,
            textAlign = TextAlign.Center,
        )
    }
}

/** The robot's face of the app: its icon-sized figure and the app's name. */
@Composable
private fun HomeHeader() {
    Text(
        stringResource(R.string.app_name),
        color = Ink,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = AppWeights.Title,
        modifier = Modifier.fillMaxWidth().semantics { heading() },
    )
}

/** The page's one figure with the robot beside it. */
@Composable
private fun HomeFigure(
    label: String,
    figure: String,
    under: String,
    scale: com.bangiapps.aicleaner.ui.theme.GiantScale,
    pose: RobotPose,
) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Ink, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = AppWeights.Title)
            GiantNumber(figure, scale.copy(numberSp = scale.numberSp * 3 / 4), modifier = Modifier.fillMaxWidth(), align = TextAlign.Start, minSp = 34)
            Text(under, color = InkSoft, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = AppWeights.Strong)
        }
        Robot(pose, width = (scale.numberSp * 1.15f).dp)
    }
}

/** "How much space do you need?": a goal opens the plan that reaches it with the least risk. */
@Composable
private fun GoalChips(onGoal: (Long) -> Unit, onAll: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.plan_question),
            color = Ink,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = AppWeights.Title,
        )
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val goals = com.bangiapps.aicleaner.plan.PlanBuilder.PRESET_GB.take(2).map { it * com.bangiapps.aicleaner.plan.PlanBuilder.GB }
            goals.forEach { bytes -> GoalChip(ByteFormatter.format(bytes), Modifier.weight(1f)) { onGoal(bytes) } }
            GoalChip(stringResource(R.string.home_goal_all), Modifier.weight(1f), onAll)
        }
    }
}

@Composable
private fun GoalChip(text: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = com.bangiapps.aicleaner.ui.theme.CardBg,
        contentColor = com.bangiapps.aicleaner.ui.theme.Accent,
        shape = com.bangiapps.aicleaner.ui.common.MakeRoomShapes.Pill,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, com.bangiapps.aicleaner.ui.theme.CardLine),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 8.dp)) {
            Text(text, fontSize = 15.sp, fontWeight = AppWeights.Title, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun PlanHome(
    potentialBytes: Long,
    safeBytes: Long,
    scale: com.bangiapps.aicleaner.ui.theme.GiantScale,
    busy: Boolean,
    state: CleanerUiState,
    onOpenTrash: () -> Unit,
    onCleanUp: () -> Unit,
    onSeeRest: (() -> Unit)?,
    onGoal: (Long) -> Unit,
    appsMoreBytes: Long = 0L,
    onOpenApps: () -> Unit = {},
    watchLine: (@Composable () -> Unit)? = null,
    watchCard: (@Composable () -> Unit)? = null,
) {
    Column {
        HomeHeader()
        Spacer(Modifier.height(14.dp))
        HomeFigure(
            label = stringResource(R.string.home_plan_label),
            figure = ByteFormatter.format(potentialBytes),
            // Y1: "I can clear. The first X is ready:" above the button that cleans X.
            under = if (safeBytes > 0L) {
                stringResource(R.string.home_plan_sub_ready, ByteFormatter.format(safeBytes))
            } else {
                stringResource(R.string.home_plan_sub)
            },
            scale = scale,
            pose = RobotPose.ASKING,
        )
        Spacer(Modifier.height(14.dp))
        StorageMap(state.storage, state.summary.storageTypes, height = scale.mapDp.dp)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(14.dp))
        MainButton(
            label = stringResource(R.string.home_cta_clean),
            hint = if (safeBytes > 0L) ByteFormatter.format(safeBytes) else null,
            onClick = onCleanUp,
            busy = busy,
        )
        if (safeBytes > 0L) {
            val askBytes = (potentialBytes - safeBytes).coerceAtLeast(0L)
            Text(
                // Nothing left to ask about: no "the other 0 B" (Faz 4 store shots).
                if (askBytes > 0L) {
                    stringResource(R.string.home_plan_split, ByteFormatter.format(safeBytes), ByteFormatter.format(askBytes))
                } else {
                    stringResource(R.string.home_plan_all_now, ByteFormatter.format(safeBytes))
                },
                color = Ink,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = AppWeights.Strong,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        if (onSeeRest != null) {
            LinkButton(stringResource(R.string.home_review_rest), onClick = onSeeRest)
            GoalChips(onGoal = onGoal, onAll = onSeeRest)
            Spacer(Modifier.height(8.dp))
        }
        watchLine?.invoke()
        // E1: big apps the user still uses; never part of "up to X".
        if (appsMoreBytes > 0L) {
            LinkButton(
                stringResource(R.string.home_apps_line, ByteFormatter.format(appsMoreBytes)),
                onClick = onOpenApps,
                color = InkSoft,
            )
        }
        HomeTrashLine(state.trashEntries, onOpenTrash)
        watchCard?.invoke()
        // D7: at least 12 dp between the last line and the bottom bar.
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun HardHome(
    state: CleanerUiState,
    showingPlan: Boolean,
    usedPercent: Int?,
    actions: HomeHardActions,
    onOpenTrash: () -> Unit,
) {
    val summary = state.summary
    val mediaBytes = if (showingPlan) {
        summary.storageTypes
            .filter { it.type == StorageFileType.IMAGES || it.type == StorageFileType.VIDEOS }
            .sumOf { it.totalBytes }
            .takeIf { it > 0L }
    } else {
        null
    }
    val appBytes = if (state.hasUsageAccess) {
        state.installedApps.filterNot { it.systemApp }.sumOf { it.totalBytes }.takeIf { it > 0L }
    } else {
        null
    }
    val folder = if (showingPlan) summary.biggestFolders.firstOrNull() else null
    val duplicateBytes = (state.dashboardCategoryBytes[CleanCategory.DUPLICATE] ?: 0L).takeIf { it > 0L }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.home_hard_title),
            color = Ink,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = AppWeights.Giant,
        )
        if (usedPercent != null) {
            Text(
                stringResource(R.string.home_hard_sub, usedPercent),
                color = InkSoft,
                fontSize = 16.sp,
                fontWeight = AppWeights.Strong,
            )
        }
        Spacer(Modifier.height(4.dp))
        BigRow(
            icon = Icons.Outlined.PhotoLibrary,
            title = stringResource(R.string.home_hard_photos),
            value = mediaBytes?.let(ByteFormatter::format),
            onClick = actions.onOpenMedia,
        )
        BigRow(
            icon = Icons.Outlined.Apps,
            title = stringResource(R.string.home_hard_apps),
            value = appBytes?.let(ByteFormatter::format),
            onClick = actions.onOpenApps,
        )
        BigRow(
            icon = Icons.Outlined.Folder,
            title = stringResource(R.string.plan_biggest_folders),
            detail = folder?.name,
            value = folder?.bytes?.let(ByteFormatter::format),
            onClick = { actions.onOpenFolder(folder) },
        )
        BigRow(
            icon = Icons.Outlined.ContentCopy,
            title = stringResource(R.string.category_duplicates),
            value = duplicateBytes?.let(ByteFormatter::format),
            onClick = actions.onOpenDuplicates,
        )
    }
    HomeTrashLine(state.trashEntries, onOpenTrash)
}

@Composable
private fun TidyHome(
    scale: com.bangiapps.aicleaner.ui.theme.GiantScale,
    onCheckAgain: () -> Unit,
    trashEntries: List<TrashEntry>,
    onOpenTrash: () -> Unit,
    watchLine: (@Composable () -> Unit)? = null,
    watchCard: (@Composable () -> Unit)? = null,
) {
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(R.string.home_tidy_title),
        color = Ink,
        fontSize = (scale.numberSp * 0.36f).coerceAtLeast(26f).sp,
        lineHeight = (scale.numberSp * 0.44f).coerceAtLeast(32f).sp,
        fontWeight = AppWeights.Giant,
        textAlign = TextAlign.Center,
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Robot(RobotPose.DONE, width = scale.buttonDp.dp)
        Spacer(Modifier.height(20.dp))
        MainButton(label = stringResource(R.string.home_check_again), onClick = onCheckAgain)
        Spacer(Modifier.height(12.dp))
        watchLine?.invoke()
        HomeTrashLine(trashEntries, onOpenTrash)
        watchCard?.invoke()
    }
}

/** "Trash: 1.2 GB — empties in 6 days" under Home's actions. */
@Composable
private fun HomeTrashLine(entries: List<TrashEntry>, onOpen: () -> Unit) {
    if (entries.isEmpty()) return
    // Faz 6 (E2): a black chip "Trash: X · Empty now" that opens the Trash tab.
    Surface(
        onClick = onOpen,
        color = com.bangiapps.aicleaner.ui.theme.CardBg,
        contentColor = com.bangiapps.aicleaner.ui.theme.OnCard,
        shape = com.bangiapps.aicleaner.ui.common.MakeRoomShapes.Pill,
        modifier = Modifier.padding(top = 4.dp).heightIn(min = 48.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp)) {
            Text(
                stringResource(R.string.home_trash_chip, ByteFormatter.format(entries.sumOf(TrashEntry::sizeBytes))),
                color = com.bangiapps.aicleaner.ui.theme.Accent,
                fontSize = 14.sp,
                fontWeight = AppWeights.Title,
                maxLines = 1,
            )
        }
    }
}
