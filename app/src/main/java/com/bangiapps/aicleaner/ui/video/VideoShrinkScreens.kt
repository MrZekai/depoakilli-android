package com.bangiapps.aicleaner.ui.video

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.ui.common.AccentProgressBar
import com.bangiapps.aicleaner.ui.common.CardDivider
import com.bangiapps.aicleaner.ui.common.GiantNumber
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.PermanentDeleteSheet
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SurfaceCard
import com.bangiapps.aicleaner.ui.common.rememberGiantScale
import com.bangiapps.aicleaner.ui.guide.RobotSays
import com.bangiapps.aicleaner.ui.guide.Stage
import com.bangiapps.aicleaner.ui.guide.StageLayout
import com.bangiapps.aicleaner.ui.media.rememberThumbnail
import com.bangiapps.aicleaner.ui.motion.Confetti
import com.bangiapps.aicleaner.ui.motion.motionOn
import com.bangiapps.aicleaner.ui.motion.runningBytes
import com.bangiapps.aicleaner.ui.rewards.RewardBadge
import com.bangiapps.aicleaner.ui.robot.Robot
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.smart.enterOnce
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.CardLine
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.Turquoise
import com.bangiapps.aicleaner.video.Candidate
import com.bangiapps.aicleaner.video.DeviceBlock
import com.bangiapps.aicleaner.video.InAppShrink
import com.bangiapps.aicleaner.video.PendingOutput
import com.bangiapps.aicleaner.video.PendingRules
import com.bangiapps.aicleaner.video.ShrinkJobs
import com.bangiapps.aicleaner.video.ShrinkOutcome
import com.bangiapps.aicleaner.video.VideoCompressionService
import com.bangiapps.aicleaner.video.VideoFinderState
import com.bangiapps.aicleaner.video.VideoQueue
import com.bangiapps.aicleaner.video.VideoRules
import com.bangiapps.aicleaner.video.VideoRunMode
import com.bangiapps.aicleaner.video.VideoShrinkRepository
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/** What the shrinking flow needs from the app. */
internal data class VideoShrinkActions(
    /** The first shrunk video needs no ad. */
    val videoTrialUsed: Boolean,
    /** Rounds earned with a video and not used yet. */
    val roundsLeft: Int,
    val freeBytes: () -> Long,
    /** Asks for one more round; the argument runs once it is there. */
    val onEarnRound: (() -> Unit) -> Unit,
    val onRoundUsed: () -> Unit,
    val onDeleteOriginalsNow: (List<String>) -> Unit,
    val onDone: () -> Unit,
    /** Faz 4.1/6: the result of at least one approved copy was closed (review moment). */
    val onVideosApproved: () -> Unit = {},
)

/**
 * Z5–Z8 in one place: the list (Z5), the running round (Z6), watching and
 * approving each copy (Z7) and the result (Z8). Which one shows follows the
 * round's state, so leaving and coming back lands on the right screen.
 */
@Composable
internal fun VideoShrinkFlow(repo: VideoShrinkRepository, actions: VideoShrinkActions, modifier: Modifier = Modifier) {
    val finder by repo.state.collectAsState()
    val job by ShrinkJobs.state.collectAsState()
    val pending by repo.pending.state.collectAsState()
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var showResult by rememberSaveable { mutableStateOf(false) }
    val approvedIds = remember { mutableStateListOf<String>() }
    var approvedBytes by rememberSaveable { mutableStateOf(0L) }
    var approvedCount by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { repo.refresh() }
    // A finished round goes straight to watching and approving.
    LaunchedEffect(job.running, job.results.size) {
        if (!job.running && job.results.isNotEmpty()) {
            if (job.results.any { it.outcome == ShrinkOutcome.SHRUNK }) actions.onRoundUsed()
            if (pending.isNotEmpty()) reviewing = true else showResult = true
        }
    }

    // The last copy was approved or dropped: show what was gained (or the list
    // again when every original was kept), with fresh figures.
    LaunchedEffect(reviewing, pending.isEmpty()) {
        if (reviewing && pending.isEmpty()) {
            reviewing = false
            showResult = showResult || approvedCount > 0
            repo.refresh()
        }
    }

    PageFrame(modifier = modifier) {
        when {
            job.running -> ShrinkProgressScreen()
            reviewing && pending.isNotEmpty() -> CompareScreen(
                pending = pending,
                onApprove = { item, onDone ->
                    approvedBytes += item.savedBytes
                    approvedCount++
                    // Shown once the last copy is handled (Compare comes first while copies remain).
                    showResult = true
                    onDone()
                },
                approve = { item -> repo.approve(item)?.also { approvedIds += it } },
                keep = { item -> repo.keepOriginal(item) },
                onClose = {
                    reviewing = false
                    showResult = approvedCount > 0
                },
            )
            showResult -> ShrinkResultScreen(
                approvedBytes = approvedBytes,
                approvedCount = approvedCount,
                skipped = job.results.filter { it.outcome != ShrinkOutcome.SHRUNK }.map { it.outcome },
                estimate = job.results.filter { it.outcome == ShrinkOutcome.SHRUNK }.sumOf { it.candidate.estimatedSavingBytes },
                onDeleteNow = {
                    actions.onDeleteOriginalsNow(approvedIds.toList())
                    approvedIds.clear()
                },
                canDeleteNow = approvedIds.isNotEmpty(),
                onDone = {
                    val approved = approvedCount > 0
                    showResult = false
                    approvedBytes = 0L
                    approvedCount = 0
                    ShrinkJobs.reset()
                    repo.refresh()
                    actions.onDone()
                    if (approved) actions.onVideosApproved()
                },
            )
            else -> CandidatesScreen(
                finder = finder,
                pending = pending,
                actions = actions,
                lastBlock = job.blocked,
                onReviewPending = { reviewing = true },
            )
        }
    }
}

// ------------------------------------------------------------------ Z5

@Composable
private fun CandidatesScreen(
    finder: VideoFinderState,
    pending: List<PendingOutput>,
    actions: VideoShrinkActions,
    lastBlock: DeviceBlock?,
    onReviewPending: () -> Unit,
) {
    val context = LocalContext.current
    val result = (finder as? VideoFinderState.Ready)?.result
    val candidates = result?.candidates.orEmpty()
    val selected = remember(candidates) { mutableStateListOf<String>().apply { addAll(candidates.map { it.meta.path }) } }
    var notice by remember { mutableStateOf<String?>(null) }
    val chosen = candidates.filter { it.meta.path in selected }
    val noRoomText = stringResource(R.string.video_no_room, ByteFormatter.format(VideoQueue.RESERVE_BYTES))
    // The figure lives above the list, so scrolling does not run it again.
    val saving by runningBytes(chosen.sumOf(Candidate::estimatedSavingBytes))
    val lowBatteryText = stringResource(R.string.video_low_battery)
    val hotText = stringResource(R.string.video_too_hot)

    fun start(list: List<Candidate>) {
        val plan = VideoQueue.plan(list, actions.freeBytes())
        if (plan.noRoom) {
            notice = noRoomText
            return
        }
        val battery = context.getSystemService(android.os.BatteryManager::class.java)
        val thermal = context.getSystemService(android.os.PowerManager::class.java)?.currentThermalStatus ?: 0
        when (
            VideoQueue.block(
                battery?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100,
                battery?.isCharging == true,
                thermal >= android.os.PowerManager.THERMAL_STATUS_SEVERE,
            )
        ) {
            DeviceBlock.LOW_BATTERY -> notice = lowBatteryText
            DeviceBlock.TOO_HOT -> notice = hotText
            null -> VideoCompressionService.startFromUserTap(context, plan.now, plan.nextRound)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (pending.isNotEmpty()) {
            item(key = "pending") {
                SurfaceCard(contentPadding = PaddingValues(18.dp)) {
                    Text(
                        pluralStringResource(R.plurals.video_pending_title, pending.size, pending.size),
                        color = OnCard,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = AppWeights.Title,
                    )
                    Text(stringResource(R.string.video_pending_note), color = OnCardSoft, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(10.dp))
                    PillButton(text = stringResource(R.string.video_pending_review), onClick = onReviewPending, style = PillStyle.PRIMARY)
                }
            }
        }
        when {
            finder is VideoFinderState.Looking || finder is VideoFinderState.Idle -> item(key = "looking") {
                Row(Modifier.padding(vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = Ink, modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.video_looking), color = Ink, fontSize = 16.sp, fontWeight = AppWeights.Strong)
                }
            }
            candidates.isEmpty() -> item(key = "none") {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text(
                        stringResource(R.string.video_none_title),
                        color = Ink,
                        fontSize = 28.sp,
                        lineHeight = 33.sp,
                        fontWeight = AppWeights.Giant,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(stringResource(R.string.video_none_body, ByteFormatter.format(VideoRules.MIN_VIDEO_BYTES)), color = InkSoft, fontSize = 15.sp, lineHeight = 21.sp)
                }
            }
            else -> {
                item(key = "head") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RobotSays(
                            title = stringResource(R.string.video_head_label),
                            text = pluralStringResource(R.plurals.video_head_body, chosen.size, chosen.size),
                            pose = RobotPose.ASKING,
                            // Ticking a video changes the words; the robot does not start over.
                            gesture = "head",
                        )
                        GiantNumber(ByteFormatter.format(saving), rememberGiantScale(), modifier = Modifier.fillMaxWidth())
                    }
                }
                item(key = "list") {
                    SurfaceCard {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                pluralStringResource(
                                    R.plurals.video_list_label,
                                    candidates.size,
                                    candidates.size,
                                    ByteFormatter.format(candidates.sumOf { it.meta.sizeBytes }),
                                ),
                                color = Accent,
                                fontSize = 13.sp,
                                fontWeight = AppWeights.Giant,
                                modifier = Modifier.weight(1f),
                            )
                            val all = selected.size == candidates.size
                            LinkButton(
                                stringResource(if (all) R.string.video_select_none else R.string.video_select_all),
                                onClick = {
                                    selected.clear()
                                    if (!all) selected.addAll(candidates.map { it.meta.path })
                                },
                                color = OnCardSoft,
                            )
                        }
                        candidates.forEachIndexed { index, candidate ->
                            if (index > 0) CardDivider()
                            key(candidate.meta.path) {
                                Box(Modifier.enterOnce(index)) {
                                    CandidateRow(
                                        candidate = candidate,
                                        checked = candidate.meta.path in selected,
                                        onChecked = { on ->
                                            if (on) selected.add(candidate.meta.path) else selected.remove(candidate.meta.path)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "notes") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.video_note_originals), color = Ink, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = AppWeights.Strong)
                        Text(stringResource(R.string.video_note_backup), color = InkSoft, fontSize = 13.sp, lineHeight = 18.sp)
                        val message = notice ?: when (lastBlock) {
                            DeviceBlock.LOW_BATTERY -> lowBatteryText
                            DeviceBlock.TOO_HOT -> hotText
                            null -> null
                        }
                        if (message != null) {
                            Text(message, color = Ink, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = AppWeights.Title)
                        }
                    }
                }
                item(key = "buttons") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (actions.roundsLeft > 0) {
                            PillButton(
                                text = pluralStringResource(R.plurals.video_shrink_button, chosen.size, chosen.size),
                                onClick = { start(chosen) },
                                style = PillStyle.PAGE_ACTION,
                                enabled = chosen.isNotEmpty(),
                            )
                        } else {
                            Box(contentAlignment = Alignment.CenterStart) {
                                PillButton(
                                    text = pluralStringResource(R.plurals.video_shrink_button, chosen.size, chosen.size),
                                    onClick = {
                                        val round = chosen
                                        actions.onEarnRound { start(round) }
                                    },
                                    style = PillStyle.PAGE_ACTION,
                                    enabled = chosen.isNotEmpty(),
                                )
                                RewardBadge(modifier = Modifier.padding(start = 22.dp))
                            }
                            if (!actions.videoTrialUsed) {
                                LinkButton(
                                    stringResource(R.string.video_try_one),
                                    onClick = { chosen.firstOrNull()?.let { start(listOf(it)) } },
                                    enabled = chosen.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CandidateRow(candidate: Candidate, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val meta = candidate.meta
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChecked)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoThumb(meta.path, Modifier.size(width = 64.dp, height = 56.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(videoTitle(meta.modifiedMillis, meta.relativeFolder), color = OnCard, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = AppWeights.Title, maxLines = 1)
            Text(
                resolutionLabel(meta.shortSide) + " · " + durationLabel(meta.durationMs),
                color = OnCardSoft,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ByteFormatter.format(meta.sizeBytes) + " → ", color = OnCard, fontSize = 13.sp, fontWeight = AppWeights.Title, maxLines = 1)
                Text(
                    stringResource(R.string.video_about, ByteFormatter.format(candidate.estimatedOutputBytes)),
                    color = Accent,
                    fontSize = 13.sp,
                    fontWeight = AppWeights.Title,
                    maxLines = 1,
                )
            }
        }
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = Accent, checkmarkColor = CardBg, uncheckedColor = OnCardSoft),
        )
    }
}

@Composable
private fun VideoThumb(path: String, modifier: Modifier, playSign: Boolean = true) {
    val uri = remember(path) { Uri.fromFile(File(path)).toString() }
    val bitmap by rememberThumbnail(uri, "video/mp4")
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(CardChip), contentAlignment = Alignment.Center) {
        bitmap?.let {
            androidx.compose.foundation.Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (playSign) Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = OnCard, modifier = Modifier.size(22.dp))
    }
}

// ------------------------------------------------------------------ Z6

@Composable
private fun ShrinkProgressScreen() {
    val context = LocalContext.current
    val job by ShrinkJobs.state.collectAsState()
    val current = job.current
    val inApp = VideoRunMode.stopsOnLeave(VideoRunMode.VIDEO_COMPRESSION_FGS)
    if (inApp) {
        // Without the foreground service the round runs only on this screen:
        // the screen stays on, and the app going to the background stops it.
        val view = LocalView.current
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        DisposableEffect(view, lifecycle) {
            view.keepScreenOn = true
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP && ShrinkJobs.state.value.running) InAppShrink.stop(byUser = false)
            }
            lifecycle.addObserver(observer)
            onDispose {
                view.keepScreenOn = false
                lifecycle.removeObserver(observer)
            }
        }
    }
    // The robot works on top, what is known about the round stands below it.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val page = maxHeight - 24.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp)) {
            StageLayout(
                page = page,
                stage = {
                    Stage(RobotPose.SWEEPING, gesture = job.index) {
                        if (current != null) PressedVideo(current.meta.path, job.progress / 100f, Modifier.align(Alignment.CenterEnd))
                    }
                },
            ) {
                SurfaceCard(contentPadding = PaddingValues(20.dp)) {
                    Text(stringResource(R.string.video_progress_label), color = Accent, fontSize = 13.sp, fontWeight = AppWeights.Giant)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${job.index + 1}", color = OnCard, fontSize = 48.sp, lineHeight = 54.sp, fontWeight = AppWeights.Giant)
                        Text(" / ${job.total}", color = OnCardSoft, fontSize = 48.sp, lineHeight = 54.sp, fontWeight = AppWeights.Giant)
                    }
                    AccentProgressBar(progress = job.overallProgress, trackColor = CardLine, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
                    if (job.savedSoFar > 0L) {
                        Text(
                            stringResource(R.string.video_progress_so_far, ByteFormatter.format(job.savedSoFar)),
                            color = OnCard,
                            fontSize = 18.sp,
                            lineHeight = 23.sp,
                            fontWeight = AppWeights.Title,
                        )
                    }
                    job.remainingMs?.let { remaining ->
                        Text(
                            stringResource(R.string.video_progress_remaining, durationLabel(remaining)),
                            color = OnCardSoft,
                            fontSize = 14.sp,
                        )
                    }
                    if (current != null) {
                        Spacer(Modifier.height(12.dp))
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CardChip).padding(14.dp),
                        ) {
                            Text(
                                videoTitle(current.meta.modifiedMillis, current.meta.relativeFolder),
                                color = OnCard,
                                fontSize = 16.sp,
                                fontWeight = AppWeights.Title,
                                maxLines = 1,
                            )
                            Text(
                                resolutionLabel(current.meta.shortSide) + " · " + durationLabel(current.meta.durationMs) + " · " +
                                    java.text.NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0]).format(job.progress / 100.0),
                                color = OnCardSoft,
                                fontSize = 13.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(if (inApp) R.string.video_progress_note_screen else R.string.video_progress_note), color = OnCardSoft, fontSize = 14.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(16.dp))
                    PillButton(text = stringResource(R.string.video_stop), onClick = { VideoCompressionService.stop(context) }, style = PillStyle.OUTLINE)
                    Text(
                        stringResource(R.string.video_stop_note),
                        color = OnCardSoft,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

/** The smallest the picture of the video gets, when its shrinking is done. */
private const val PRESSED_SCALE = .55f

/**
 * The video being shrunk, pressed from both sides: it gets smaller as the real
 * [progress] grows. Only the drawing changes; with animations off it jumps.
 */
@Composable
private fun PressedVideo(path: String, progress: Float, modifier: Modifier = Modifier) {
    val moving = motionOn()
    val shown = animateFloatAsState(progress.coerceIn(0f, 1f), if (moving) tween(900) else snap(), label = "pressed")
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        val side = min(min(maxHeight, maxWidth), 310.dp)
        val wide = side * .34f
        val tall = wide * 1.36f
        val bar = 12.dp
        val gap = 5.dp
        // Both bars are alike, so the picture is the same in a right-to-left language.
        Row(
            Modifier.padding(end = (maxWidth - side) / 2),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            PressBar(bar, tall * .56f) { travel(wide.toPx(), shown.value) * if (rtl) -1f else 1f }
            VideoThumb(
                path,
                Modifier.size(wide, tall).graphicsLayer {
                    scaleX = 1f - (1f - PRESSED_SCALE) * shown.value
                    scaleY = scaleX
                },
                playSign = false,
            )
            PressBar(bar, tall * .56f) { -travel(wide.toPx(), shown.value) * if (rtl) -1f else 1f }
        }
    }
}

/** How far one edge of the picture has moved inwards. */
private fun travel(width: Float, progress: Float): Float = width * (1f - PRESSED_SCALE) * progress / 2f

@Composable
private fun PressBar(width: Dp, height: Dp, shift: GraphicsLayerScope.() -> Float) {
    Box(
        Modifier
            .size(width, height)
            .graphicsLayer { translationX = shift() }
            .background(Turquoise, CircleShape),
    )
}

// ------------------------------------------------------------------ Z7

@Composable
private fun CompareScreen(
    pending: List<PendingOutput>,
    onApprove: (PendingOutput, () -> Unit) -> Unit,
    approve: suspend (PendingOutput) -> String?,
    keep: suspend (PendingOutput) -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val item = pending.first()
    var playedSmall by remember(item.outputPath) { mutableStateOf(false) }
    var approvedByHand by rememberSaveable { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember(item.outputPath) { mutableStateOf(false) }
    val original = File(item.originalPath)

    SurfaceCard(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.video_compare_label, pending.size, videoTitle(original.lastModified(), "")),
                    color = Accent,
                    fontSize = 13.sp,
                    fontWeight = AppWeights.Giant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                LinkButton(stringResource(R.string.video_compare_later), onClick = onClose, color = OnCardSoft)
            }
            Text(
                stringResource(R.string.video_compare_title),
                color = OnCard,
                fontSize = 28.sp,
                lineHeight = 33.sp,
                fontWeight = AppWeights.Giant,
                modifier = Modifier.padding(top = 6.dp, bottom = 14.dp).semantics { heading() },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompareSide(
                    label = stringResource(R.string.video_original),
                    bytes = item.originalBytes,
                    path = item.originalPath,
                    accent = OnCard,
                    modifier = Modifier.weight(1f),
                    onPlayed = {},
                )
                CompareSide(
                    label = stringResource(R.string.video_smaller),
                    bytes = item.outputBytes,
                    path = item.outputPath,
                    accent = Accent,
                    modifier = Modifier.weight(1f),
                    onPlayed = { playedSmall = true },
                )
            }
            Spacer(Modifier.height(12.dp))
            FactRow(stringResource(R.string.video_fact_resolution), stringResource(R.string.video_fact_same))
            FactRow(stringResource(R.string.video_fact_gain), ByteFormatter.format(item.savedBytes))
            if (!playedSmall) {
                Text(
                    stringResource(R.string.video_compare_play_first),
                    color = OnCardSoft,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (failed) {
                Text(stringResource(R.string.video_compare_failed), color = OnCard, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(18.dp))
            PillButton(
                text = stringResource(R.string.video_approve),
                onClick = {
                    busy = true
                    scope.launch {
                        val id = approve(item)
                        busy = false
                        if (id != null) {
                            approvedByHand++
                            onApprove(item) {}
                        } else {
                            failed = true
                        }
                    }
                },
                style = PillStyle.PRIMARY,
                enabled = PendingRules.canApprove(playedSmall) && !busy,
                busy = busy,
            )
            val rest = pending.size - 1
            if (rest > 0) {
                Spacer(Modifier.height(10.dp))
                PillButton(
                    text = pluralStringResource(R.plurals.video_apply_rest, rest, rest),
                    onClick = {
                        busy = true
                        scope.launch {
                            pending.drop(1).forEach { next ->
                                if (approve(next) != null) onApprove(next) {}
                            }
                            busy = false
                        }
                    },
                    style = PillStyle.INK_OUTLINE,
                    enabled = PendingRules.canApplyToRest(approvedByHand, rest) && !busy,
                )
            }
            LinkButton(
                stringResource(R.string.video_keep_original),
                onClick = {
                    busy = true
                    scope.launch {
                        keep(item)
                        busy = false
                    }
                },
                enabled = !busy,
                color = OnCard,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.video_compare_note),
                color = OnCardSoft,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CompareSide(label: String, bytes: Long, path: String, accent: Color, modifier: Modifier, onPlayed: () -> Unit) {
    var started by remember(path) { mutableStateOf(false) }
    var playing by remember(path) { mutableStateOf(false) }
    val action = if (playing) stringResource(R.string.smart_video_pause) else stringResource(R.string.video_play, label)
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.8f).clip(RoundedCornerShape(16.dp)).background(CardChip),
            contentAlignment = Alignment.Center,
        ) {
            if (started) {
                InlinePlayer(path, playing, onStopped = { playing = false }, onPlayed = onPlayed)
            } else {
                VideoThumb(path, Modifier.fillMaxSize())
            }
            // The whole picture starts and pauses the video.
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(role = Role.Button) {
                        started = true
                        playing = !playing
                    }
                    .semantics { contentDescription = action },
                contentAlignment = Alignment.Center,
            ) {
                if (!playing) {
                    Box(Modifier.size(52.dp).background(CardBg, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = OnCard)
                    }
                }
            }
        }
        Text(label, color = OnCardSoft, fontSize = 12.sp, fontWeight = AppWeights.Title, modifier = Modifier.padding(top = 8.dp))
        Text(ByteFormatter.format(bytes), color = accent, fontSize = 24.sp, fontWeight = AppWeights.Giant)
    }
}

/** The video in place, without controls of its own: [playing] is decided by the taps. */
@Composable
private fun InlinePlayer(path: String, playing: Boolean, onStopped: () -> Unit, onPlayed: () -> Unit) {
    val context = LocalContext.current
    val player = remember(path) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
            prepare()
        }
    }
    val stopped by rememberUpdatedState(onStopped)
    LaunchedEffect(player, playing) {
        // A video that ran to its end starts over.
        if (playing && player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        player.playWhenReady = playing
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) onPlayed()
            }

            // The end, a phone call or a broken file: the play sign comes back.
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) stopped()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady) stopped()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    AndroidView(
        factory = {
            PlayerView(it).apply {
                useController = false
                this.player = player
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun FactRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = OnCardSoft, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = OnCard, fontSize = 14.sp, fontWeight = AppWeights.Title)
    }
}

// ------------------------------------------------------------------ Z8

@Composable
private fun ShrinkResultScreen(
    approvedBytes: Long,
    approvedCount: Int,
    skipped: List<ShrinkOutcome>,
    estimate: Long,
    canDeleteNow: Boolean,
    onDeleteNow: () -> Unit,
    onDone: () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        PermanentDeleteSheet(
            bytes = approvedBytes,
            body = stringResource(R.string.video_delete_now_confirm, ByteFormatter.format(approvedBytes)),
            onDismiss = { confirm = false },
            onDeletePermanently = {
                confirm = false
                onDeleteNow()
            },
        )
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // The cheering stays up here: nothing falls over the end of the page.
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Robot(RobotPose.DONE, width = 132.dp, gesture = approvedCount)
                GiantNumber(ByteFormatter.format(approvedBytes), rememberGiantScale(), modifier = Modifier.fillMaxWidth())
                Text(
                    stringResource(R.string.video_result_title),
                    color = Ink,
                    fontSize = 20.sp,
                    lineHeight = 25.sp,
                    fontWeight = AppWeights.Giant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
            }
            if (approvedCount > 0) Confetti(Modifier.matchParentSize())
        }
        SurfaceCard(contentPadding = PaddingValues(18.dp)) {
            Text(stringResource(R.string.video_result_what), color = Accent, fontSize = 13.sp, fontWeight = AppWeights.Giant)
            FactRow(pluralStringResource(R.plurals.video_result_shrunk, approvedCount, approvedCount), ByteFormatter.format(approvedBytes))
            val low = skipped.count { it == ShrinkOutcome.TOO_LITTLE_GAIN }
            val failed = skipped.count { it == ShrinkOutcome.COULD_NOT }
            if (low > 0) FactRow(pluralStringResource(R.plurals.video_result_skipped, low, low), stringResource(R.string.video_skip_low_gain))
            if (failed > 0) FactRow(pluralStringResource(R.plurals.video_result_skipped, failed, failed), stringResource(R.string.video_skip_failed))
            if (estimate > 0L) FactRow(stringResource(R.string.video_result_estimate), stringResource(R.string.video_about, ByteFormatter.format(estimate)))
        }
        if (approvedCount > 0) {
            SurfaceCard(contentPadding = PaddingValues(18.dp)) {
                Text(stringResource(R.string.video_result_trash_note), color = OnCard, fontSize = 15.sp, lineHeight = 21.sp)
                if (canDeleteNow) {
                    Spacer(Modifier.height(12.dp))
                    PillButton(text = stringResource(R.string.video_delete_now), onClick = { confirm = true }, style = PillStyle.DANGER_OUTLINE)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        PillButton(text = stringResource(R.string.video_done), onClick = onDone, style = PillStyle.PAGE_ACTION)
    }
}

// ------------------------------------------------------------------ labels

@Composable
private fun videoTitle(modifiedMillis: Long, folder: String): String {
    val locale = LocalConfiguration.current.locales[0]
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(modifiedMillis))
    val place = folder.trim('/').substringAfterLast('/')
    return if (place.isBlank()) date else "$place · $date"
}

private fun resolutionLabel(shortSide: Int): String = when {
    shortSide >= 2160 -> "4K"
    shortSide >= 1440 -> "1440p"
    shortSide >= 1080 -> "1080p"
    shortSide >= 720 -> "720p"
    else -> "${shortSide}p"
}

@Composable
private fun durationLabel(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return when {
        hours > 0 -> stringResource(R.string.video_duration_hm, hours.toInt(), minutes.toInt())
        minutes > 0 -> stringResource(R.string.video_duration_ms, minutes.toInt(), seconds.toInt())
        else -> stringResource(R.string.video_duration_s, seconds.toInt())
    }
}
