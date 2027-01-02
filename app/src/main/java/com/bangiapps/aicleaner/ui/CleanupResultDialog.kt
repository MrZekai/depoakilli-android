package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import com.bangiapps.aicleaner.ui.guide.Stage
import com.bangiapps.aicleaner.ui.motion.Bin
import com.bangiapps.aicleaner.ui.motion.Confetti
import com.bangiapps.aicleaner.ui.motion.FlyingFiles
import com.bangiapps.aicleaner.ui.motion.enter
import com.bangiapps.aicleaner.ui.motion.motionOn
import com.bangiapps.aicleaner.ui.motion.runningBytes
import com.bangiapps.aicleaner.ui.robot.RobotPose
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.ads.CleanupResultAdSurface
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.PlanGroup
import com.bangiapps.aicleaner.ui.common.GiantNumber
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.PageLabel
import com.bangiapps.aicleaner.ui.common.PermanentDeleteSheet
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SurfaceCard
import com.bangiapps.aicleaner.ui.common.rememberGiantScale
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.OnCard

/**
 * Result (T5.6): full-screen Accent. A black circle with a check, the giant
 * amount moved to Trash and when that space is really freed; "X freed" only
 * for bytes actually deleted. No percentage claims. Buttons: black "Done",
 * outlined "Free the space now" (the permanent-delete sheet comes first) and
 * "Undo".
 */
@Composable
internal fun CleanupResultDialog(
    result: CleanupResult,
    onSystemDismiss: () -> Unit,
    onDone: () -> Unit,
    onUndo: () -> Unit = {},
    onEmptyTrash: () -> Unit = {},
    nextReview: PlanGroup? = null,
    onReviewNext: () -> Unit = {},
    nextSuggestedBytes: Long = 0L,
    onOpenSuggested: () -> Unit = {},
    /** Opens the one-time purchase while ads show; null hides the row. */
    onAdFree: (() -> Unit)? = null,
) {
    var confirmEmptyTrash by remember { mutableStateOf(false) }
    val partial = result.failedCount > 0 || result.cancelledCount > 0
    val figures = ResultFigures.of(result)
    val scale = rememberGiantScale()
    // First the robot sweeps what was just moved into the bin, then it tells the result.
    val moving = motionOn()
    val sweeps = moving && figures.headline != ResultFigures.Headline.NOTHING
    val sweep = remember { Animatable(if (sweeps) 0f else 1f) }
    var finished by remember { mutableStateOf(!sweeps) }
    val movedBytes = if (figures.headline == ResultFigures.Headline.TRASHED) result.trashedBytes else result.deletedBytes
    LaunchedEffect(Unit) {
        if (!finished) {
            sweep.animateTo(1f, tween(SWEEP_MILLIS, easing = LinearEasing))
            finished = true
        }
    }

    if (confirmEmptyTrash) {
        PermanentDeleteSheet(
            bytes = result.trashedBytes,
            body = stringResource(R.string.result_empty_trash_confirm, ByteFormatter.format(result.trashedBytes)),
            onDismiss = { confirmEmptyTrash = false },
            onDeletePermanently = {
                confirmEmptyTrash = false
                onEmptyTrash()
            },
        )
    }

    Dialog(
        onDismissRequest = onSystemDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val shownBytes by runningBytes(movedBytes, millis = SWEEP_MILLIS)
        PageFrame(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // D6: the scroll area itself ends above the navigation bar, so the
                    // ad card never runs under the system buttons.
                    .systemBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ResultStage(figures.headline, partial, sweep = { sweep.value }, finished = finished)

                when (figures.headline) {
                    ResultFigures.Headline.TRASHED -> {
                        GiantNumber(ByteFormatter.format(shownBytes), scale, modifier = Modifier.fillMaxWidth())
                        PageLabel(stringResource(if (finished) R.string.result_moved_to_trash else R.string.result_sweeping), strong = true)
                        if (finished) PageLabel(stringResource(R.string.result_space_note), modifier = Modifier.enter(1))
                        if (figures.showFreed) {
                            PageLabel(
                                stringResource(R.string.result_freed_for_good, ByteFormatter.format(result.deletedBytes)),
                                strong = true,
                            )
                        }
                    }
                    ResultFigures.Headline.FREED -> {
                        GiantNumber(ByteFormatter.format(shownBytes), scale, modifier = Modifier.fillMaxWidth())
                        PageLabel(
                            stringResource(
                                if (result.kind != CleanupResultKind.FILES) {
                                    // C6: "of cache cleared", no paragraph under it.
                                    R.string.result_cache_cleared
                                } else {
                                    R.string.result_freed
                                },
                            ),
                            strong = true,
                        )
                        // E2: the free space measured before and after; hidden unless it really grew.
                        figures.freeSpaceChange?.let { (before, after) ->
                            Box(
                                modifier = Modifier
                                    .clip(com.bangiapps.aicleaner.ui.common.MakeRoomShapes.Pill)
                                    .background(CardBg)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    stringResource(
                                        R.string.result_free_space_change,
                                        ByteFormatter.format(before),
                                        ByteFormatter.format(after),
                                    ),
                                    color = Accent,
                                    fontSize = 15.sp,
                                    fontWeight = AppWeights.Title,
                                )
                            }
                        }
                    }
                    ResultFigures.Headline.NOTHING -> {
                        PageLabel(resultTitle(result, partial), strong = true)
                        PageLabel(
                            stringResource(
                                if (result.kind != CleanupResultKind.FILES) {
                                    R.string.cleanup_result_system_cache_unmeasured
                                } else {
                                    R.string.cleanup_result_zero
                                },
                            ),
                        )
                    }
                }
                // Nothing to press while the robot sweeps; then the answers come in together.
                if (finished) Column(
                    Modifier.fillMaxWidth().enter(2),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (figures.headline != ResultFigures.Headline.NOTHING && result.kind == CleanupResultKind.APP_CACHE) {
                        PageLabel(resultTitle(result, partial))
                    }

                    ResultDetails(result)

                    // C2: after tier 1, the next step is the "My pick" card.
                    if (nextSuggestedBytes > 0L) {
                        SurfaceCard(contentPadding = PaddingValues(18.dp)) {
                            Text(
                                stringResource(R.string.plan_suggest_title),
                                color = OnCard,
                                fontSize = 16.sp,
                                lineHeight = 21.sp,
                                fontWeight = AppWeights.Title,
                            )
                            PillButton(
                                text = stringResource(R.string.plan_suggest_action, ByteFormatter.format(nextSuggestedBytes)),
                                onClick = onOpenSuggested,
                                style = PillStyle.PRIMARY,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    }
                    // V9: the biggest group still left in the plan, one line above "Done".
                    val nextGroup = nextReview?.group
                    if (nextSuggestedBytes <= 0L && nextReview != null && nextGroup != null) {
                        LinkButton(
                            text = stringResource(
                                R.string.result_next_group,
                                stringResource(nextGroup.titleRes),
                                ByteFormatter.format(nextReview.bytes),
                            ) + " · " + stringResource(R.string.result_review_next),
                            onClick = onReviewNext,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Faz 6 (E2): when files wait in Trash the first button frees them now
                    // (the permanent-delete sheet with its big "Cancel" still comes first),
                    // then an outlined "Done", then "Undo". Otherwise only "Done".
                    if (figures.canEmptyTrash) {
                        PillButton(
                            text = stringResource(R.string.result_free_now_bytes, ByteFormatter.format(result.trashedBytes)),
                            onClick = { confirmEmptyTrash = true },
                            style = PillStyle.PAGE_ACTION,
                        )
                    }
                    PillButton(
                        text = stringResource(R.string.result_done),
                        onClick = onDone,
                        style = if (figures.canEmptyTrash) PillStyle.INK_OUTLINE else PillStyle.PAGE_ACTION,
                    )
                    if (figures.canEmptyTrash) {
                        LinkButton(
                            text = stringResource(R.string.result_undo),
                            onClick = onUndo,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (onAdFree != null) {
                        LinkButton(
                            text = stringResource(R.string.buy_title),
                            onClick = onAdFree,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    // The labelled ad sits last, 24 dp below the buttons, in a slot of fixed height.
                    CleanupResultAdSurface(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(24.dp))
                }
            }
            if (finished && !partial && figures.headline != ResultFigures.Headline.NOTHING) Confetti()
        }
    }
}

private const val SWEEP_MILLIS = 2_400

/** The robot and the bin: files fly in when they went to Trash, the bin shakes itself empty when they are gone for good. */
@Composable
private fun ResultStage(headline: ResultFigures.Headline, partial: Boolean, sweep: () -> Float, finished: Boolean) {
    val withBin = headline != ResultFigures.Headline.NOTHING
    val trashed = headline == ResultFigures.Headline.TRASHED
    Box(Modifier.fillMaxWidth().height(230.dp)) {
        Stage(
            pose = when {
                !finished -> RobotPose.SWEEPING
                partial -> RobotPose.ASKING
                !withBin -> RobotPose.WAITING
                else -> RobotPose.DONE
            },
            gesture = finished,
            beside = if (!withBin) null else {
                {
                    Bin(
                        size = 118.dp,
                        open = { if (!trashed) 0f else (sweep() / .1f).coerceIn(0f, 1f) * ((1f - sweep()) / .08f).coerceIn(0f, 1f) },
                        shake = { if (trashed || sweep() >= 1f) 0f else sweep() },
                        squash = { if (!trashed || sweep() !in .3f..< 1f) 0f else kotlin.math.abs(kotlin.math.sin(sweep() * 48f)) },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 8.dp),
                    )
                    if (trashed) {
                        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
                        FlyingFiles(
                            progress = sweep,
                            from = { Offset(size.width * (if (rtl) .7f else .3f), size.height * .8f) },
                            to = { Offset(if (rtl) 77.dp.toPx() else size.width - 77.dp.toPx(), size.height - 104.dp.toPx()) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            },
        )
    }
}

/** Which giant figure the result shows (pure; covered by unit tests). */
internal data class ResultFigures(
    val headline: Headline,
    /** "X freed" line under a Trash headline: only for bytes really deleted. */
    val showFreed: Boolean,
    val canEmptyTrash: Boolean,
    /** E2: free space before → after, only when both were measured and it grew. */
    val freeSpaceChange: Pair<Long, Long>? = null,
) {
    enum class Headline { TRASHED, FREED, NOTHING }

    companion object {
        fun of(result: CleanupResult): ResultFigures {
            val trashed = result.kind == CleanupResultKind.FILES &&
                result.trashedBytes > 0L &&
                result.trashEntryIds.isNotEmpty()
            val headline = when {
                trashed -> Headline.TRASHED
                result.deletedBytes > 0L -> Headline.FREED
                else -> Headline.NOTHING
            }
            val measured = result.beforeAvailableBytes > 0L &&
                result.afterAvailableBytes > result.beforeAvailableBytes
            return ResultFigures(
                headline = headline,
                showFreed = trashed && result.deletedBytes > 0L,
                canEmptyTrash = trashed,
                freeSpaceChange = if (headline == Headline.FREED && result.kind == CleanupResultKind.FILES && measured) {
                    result.beforeAvailableBytes to result.afterAvailableBytes
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun resultTitle(result: CleanupResult, partial: Boolean): String = when {
    result.kind == CleanupResultKind.APP_CACHE ->
        stringResource(
            R.string.cleanup_result_app_cache_title,
            result.subjectLabel ?: stringResource(R.string.app_name),
        )
    result.kind == CleanupResultKind.SYSTEM_CACHE ->
        stringResource(R.string.cleanup_result_system_cache_title)
    partial -> stringResource(R.string.cleanup_result_partial_title)
    else -> stringResource(R.string.cleanup_result_title)
}

/** Counts that matter (files, skipped, restored, cancelled) in one black card. */
@Composable
private fun ResultDetails(result: CleanupResult) {
    val lines = buildList {
        if (result.kind == CleanupResultKind.FILES && result.deletedCount > 0) {
            // D6: files that went to Trash were moved; "deleted" only for permanent deletes.
            val moved = result.trashEntryIds.size.coerceAtMost(result.deletedCount)
            val removed = result.deletedCount - moved
            if (moved > 0) add(pluralStringResource(R.plurals.result_files_moved, moved, moved))
            if (removed > 0) add(pluralStringResource(R.plurals.cleanup_result_files_removed, removed, removed))
        }
        if (result.deletedBytes > 0L && result.beforeAvailableBytes > 0L && result.afterAvailableBytes > 0L) {
            add(
                stringResource(
                    R.string.cleanup_result_storage_snapshot,
                    ByteFormatter.format(result.beforeAvailableBytes),
                    ByteFormatter.format(result.afterAvailableBytes),
                ),
            )
        }
        if (result.changedCount > 0) {
            add(pluralStringResource(R.plurals.result_changed, result.changedCount, result.changedCount))
        }
        val notDeleted = (result.failedCount - result.changedCount).coerceAtLeast(0)
        if (notDeleted > 0) add(pluralStringResource(R.plurals.result_not_deleted, notDeleted, notDeleted))
        if (result.restoredCount > 0) {
            add(pluralStringResource(R.plurals.result_restored, result.restoredCount, result.restoredCount))
        }
        if (result.cancelledCount > 0) {
            add(pluralStringResource(R.plurals.cleanup_result_cancelled, result.cancelledCount, result.cancelledCount))
        }
    }
    if (lines.isEmpty()) return
    SurfaceCard(contentPadding = PaddingValues(16.dp)) {
        lines.forEach { line ->
            Text(
                line,
                color = OnCard,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = AppWeights.Strong,
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }
    }
}
