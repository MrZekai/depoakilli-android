package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.data.TrashEntry
import com.bangiapps.aicleaner.guide.GuideExtra
import com.bangiapps.aicleaner.guide.GuideRules
import com.bangiapps.aicleaner.guide.GuideStep
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.CleanCategory
import com.bangiapps.aicleaner.model.FolderSize
import com.bangiapps.aicleaner.model.PlanFigures
import com.bangiapps.aicleaner.model.ScanFocus
import com.bangiapps.aicleaner.model.StorageFileType
import com.bangiapps.aicleaner.ui.common.CardDivider
import com.bangiapps.aicleaner.ui.common.CardRow
import com.bangiapps.aicleaner.ui.common.DeleteConfirmDialog
import com.bangiapps.aicleaner.ui.common.MainButton
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SurfaceCard
import com.bangiapps.aicleaner.ui.guide.GuideRest
import com.bangiapps.aicleaner.ui.guide.GuideSteps
import com.bangiapps.aicleaner.ui.guide.RobotSays
import com.bangiapps.aicleaner.ui.guide.SectionHead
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
 * Home: the robot leads. Without access it introduces itself and offers the
 * scan (the disclosure opens first, no system screen opens by itself). With a
 * plan it gives one step at a time with its advice and reason; when the easy
 * part is done it points at what takes the most space and never calls a full
 * phone clean. Below, the boxes show what fills the phone and open it.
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
    /** What the scan itself does not know: similar photos and videos that can be made smaller. */
    similar: GuideExtra? = null,
    shrink: GuideExtra? = null,
    /** Opens the page of a step; [GuideStep.Kind.SAFE] is confirmed right here. */
    onGuide: (GuideStep) -> Unit = {},
    /** A block of the storage map was tapped. */
    onMapPart: (MapPart.Key) -> Unit = {},
    /** Faz 3A-1 Z1: "Watch on · last check …" under the giant button. */
    watchLine: (@Composable () -> Unit)? = null,
    /** Faz 3A-1 Z1: this week's card or the one-time offer. */
    watchCard: (@Composable () -> Unit)? = null,
) {
    val showingPlan = state.scanFocus == ScanFocus.SMART && state.summary.scannedFileCount > 0
    val savedSummary = !showingPlan && state.dashboardSnapshotAtMillis > 0L
    val plan = state.summary.plan
    val usedPercent = HomeLogic.usedPercent(state.storage.totalBytes, state.storage.availableBytes)
    val unusedApps = remember(state.installedApps, state.hasUsageAccess) { state.findingsUnusedApps() }
    // C1: "up to X" comes from the same PlanFigures the findings screen and the Tools tiles read.
    val potentialBytes = remember(state.summary, state.planSummary, unusedApps, savedSummary) {
        state.smartSummary()?.let { PlanFigures.of(it.plan, unusedApps).homeMaxBytes }
            ?: (state.dashboardCleanableBytes + state.dashboardReviewBytes)
    }
    val steps = remember(state.summary, state.trashEntries, unusedApps, similar, shrink, usedPercent, showingPlan) {
        if (!showingPlan) {
            emptyList()
        } else {
            GuideRules.steps(
                plan = plan,
                similar = similar,
                shrink = shrink,
                unusedApps = unusedApps?.let { apps -> GuideExtra(apps.sumOf { it.totalBytes }, apps.size) },
                trash = GuideExtra(state.trashBytes, state.trashEntries.size),
                usedPercent = usedPercent,
            )
        }
    }
    var skipped by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val openSteps = GuideRules.open(steps, skipped.toSet())
    val mode = HomeLogic.mode(
        hasAccess = state.hasAllFilesAccess,
        scanning = state.scanning,
        hasPlan = showingPlan || savedSummary,
        planIsTidy = if (showingPlan) steps.isEmpty() else potentialBytes < com.bangiapps.aicleaner.data.CleaningThresholds.PLAN_MIN_BYTES,
        usedPercent = usedPercent,
    )
    var confirmSafe by rememberSaveable { mutableStateOf(false) }

    PageFrame(modifier = modifier) {
        BoxWithConstraints {
            val viewport = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewport)
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                when (mode) {
                    HomeMode.FIRST_RUN, HomeMode.READY -> FirstRunHome(
                        usedPercent = usedPercent,
                        state = state,
                        onMakeRoom = when {
                            mode == HomeMode.READY -> onStartScan
                            accessDeniedOnce -> onOpenSettings
                            else -> onAllowAccess
                        },
                        deniedOnce = accessDeniedOnce && mode == HomeMode.FIRST_RUN,
                    )
                    HomeMode.SCANNING -> Column { ScanProgressBody(state = state, onCancel = onCancelScan) }
                    HomeMode.PLAN -> Column {
                        when {
                            !showingPlan -> SavedPlanHome(potentialBytes, onStartScan)
                            openSteps.isEmpty() -> GuideRest(onAgain = { skipped = emptyList() }, onSeeAll = onOpenFindings)
                            else -> GuideSteps(
                                plan = plan,
                                steps = openSteps,
                                maxBytes = potentialBytes,
                                starting = skipped.isEmpty() && state.trashEntries.isEmpty(),
                                busy = state.cleanupInProgress,
                                onGo = { step -> if (step.kind == GuideStep.Kind.SAFE) confirmSafe = true else onGuide(step) },
                                onSkip = { step -> skipped = skipped + step.key },
                                onSeeAll = onOpenFindings,
                            )
                        }
                        MapSection(state, onMapPart)
                        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            watchLine?.invoke()
                            HomeTrashLine(state.trashEntries, onOpenTrash)
                            watchCard?.invoke()
                        }
                    }
                    HomeMode.HARD -> HardHome(
                        state = state,
                        showingPlan = showingPlan,
                        usedPercent = usedPercent,
                        actions = hardActions,
                        onOpenTrash = onOpenTrash,
                    )
                    HomeMode.TIDY -> TidyHome(
                        state = state,
                        onCheckAgain = onStartScan,
                        onMapPart = onMapPart,
                        onOpenTrash = onOpenTrash,
                        watchLine = watchLine,
                        watchCard = watchCard,
                    )
                }
            }
        }
    }

    if (confirmSafe && mode == HomeMode.PLAN) {
        val items = remember(plan) { GuideRules.safeItems(plan) }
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

/** Only last time's numbers are known: the robot looks again before it suggests anything. */
@Composable
private fun SavedPlanHome(bytes: Long, onStartScan: () -> Unit) {
    RobotSays(
        title = stringResource(R.string.guide_go_on),
        text = stringResource(R.string.guide_saved_say, ByteFormatter.format(bytes)),
        pose = RobotPose.SEARCHING,
    )
    Spacer(Modifier.height(14.dp))
    MainButton(label = stringResource(R.string.home_check_again), onClick = onStartScan)
}

@Composable
private fun FirstRunHome(
    usedPercent: Int?,
    state: CleanerUiState,
    onMakeRoom: () -> Unit,
    deniedOnce: Boolean,
) {
    Column {
        RobotSays(
            title = stringResource(R.string.guide_first_title),
            text = stringResource(R.string.guide_first_say),
            pose = RobotPose.HELLO,
            robot = 116.dp,
        )
        SectionHead(
            stringResource(R.string.guide_used, percentText(usedPercent)),
            stringResource(R.string.guide_left, ByteFormatter.format(state.storage.availableBytes)),
        )
        StorageMap(state.storage, emptyList())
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
        RobotSays(
            title = usedPercent?.let { stringResource(R.string.home_hard_sub, it) },
            text = mediaBytes?.let { stringResource(R.string.guide_hard_say, ByteFormatter.format(it)) } ?: stringResource(R.string.guide_go_on),
            pose = RobotPose.ASKING,
        )
        MainButton(label = stringResource(R.string.guide_go_show), onClick = actions.onOpenMedia)
        Spacer(Modifier.height(4.dp))
        SurfaceCard {
            CardRow(
                icon = Icons.Outlined.Apps,
                title = stringResource(R.string.home_hard_apps),
                status = appBytes?.let(ByteFormatter::format),
                onClick = actions.onOpenApps,
            )
            if (folder != null) {
                CardDivider()
                CardRow(
                    icon = Icons.Outlined.Folder,
                    title = stringResource(R.string.plan_biggest_folders),
                    detail = folder.name,
                    status = ByteFormatter.format(folder.bytes),
                    onClick = { actions.onOpenFolder(folder) },
                )
            }
            if (duplicateBytes != null) {
                CardDivider()
                CardRow(
                    icon = Icons.Outlined.ContentCopy,
                    title = stringResource(R.string.category_duplicates),
                    status = ByteFormatter.format(duplicateBytes),
                    onClick = actions.onOpenDuplicates,
                )
            }
        }
    }
    HomeTrashLine(state.trashEntries, onOpenTrash)
}

@Composable
private fun TidyHome(
    state: CleanerUiState,
    onCheckAgain: () -> Unit,
    onMapPart: (MapPart.Key) -> Unit,
    onOpenTrash: () -> Unit,
    watchLine: (@Composable () -> Unit)? = null,
    watchCard: (@Composable () -> Unit)? = null,
) {
    Column {
        RobotSays(
            title = stringResource(R.string.home_tidy_title),
            text = stringResource(R.string.guide_left, ByteFormatter.format(state.storage.availableBytes)),
            pose = RobotPose.DONE,
            robot = 116.dp,
        )
        Spacer(Modifier.height(16.dp))
        PillButton(stringResource(R.string.home_check_again), onClick = onCheckAgain, style = PillStyle.OUTLINE)
        MapSection(state, onMapPart)
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            watchLine?.invoke()
            HomeTrashLine(state.trashEntries, onOpenTrash)
            watchCard?.invoke()
        }
    }
}

/** Where the space goes; every block opens its files. */
@Composable
private fun MapSection(state: CleanerUiState, onMapPart: (MapPart.Key) -> Unit) {
    SectionHead(stringResource(R.string.guide_map_title), stringResource(R.string.guide_map_hint))
    StorageMap(state.storage, state.summary.storageTypes, onPart = onMapPart)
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
