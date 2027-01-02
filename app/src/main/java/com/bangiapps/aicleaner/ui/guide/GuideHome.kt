package com.bangiapps.aicleaner.ui.guide

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.guide.GuideStep
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.CleanupPlan
import com.bangiapps.aicleaner.model.rowGroup
import com.bangiapps.aicleaner.ui.motion.motionOn
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.smart.askReasonRes
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import kotlinx.coroutines.delay

/**
 * The robot leads: it asks about one thing at a time, in its own order. "Yes"
 * is the answer it suggests; nothing is deleted without it.
 */
@Composable
internal fun GuideQuestion(
    page: Dp,
    plan: CleanupPlan,
    steps: List<GuideStep>,
    place: QuestionPlace,
    busy: Boolean,
    onYes: (GuideStep) -> Unit,
    onShow: (GuideStep) -> Unit,
    onLater: (GuideStep) -> Unit,
    onSeeAll: () -> Unit,
    /** The question before this one; null at the first. */
    onBack: (() -> Unit)? = null,
) {
    val step = steps.first()
    // "Later" gets a nod before the next question comes.
    var nodding by remember { mutableStateOf<GuideStep?>(null) }
    val moving = motionOn()
    LaunchedEffect(nodding) {
        nodding?.let {
            if (moving) delay(NOD_MILLIS)
            onLater(it)
            nodding = null
        }
    }
    val later = { if (nodding == null) nodding = step }
    val back = rememberUpdatedState(onBack)
    val next = rememberUpdatedState(later)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Question(
        id = step.key,
        // The dots look like pages, so a sideways swipe turns them: on to the next question or back to the last.
        modifier = Modifier.pointerInput(rtl) {
            var moved = 0f
            detectHorizontalDragGestures(
                onDragStart = { moved = 0f },
                onDragEnd = {
                    val forward = if (rtl) moved else -moved
                    if (forward > TURN.toPx()) next.value() else if (forward < -TURN.toPx()) back.value?.invoke()
                },
            ) { change, amount ->
                change.consume()
                moved += amount
            }
        },
        page = page,
        pose = if (nodding != null) RobotPose.NODDING else if (busy) RobotPose.SWEEPING else RobotPose.ASKING,
        title = step.question(),
        body = step.because(plan),
        main = Answer(stringResource(if (step.kind == GuideStep.Kind.SAFE) R.string.ask_yes_trash else if (step.kind == GuideStep.Kind.TRASH) R.string.guide_go_trash else R.string.ask_yes_look)) { onYes(step) },
        left = if (step.kind == GuideStep.Kind.SAFE) Answer(stringResource(R.string.ask_show)) { onShow(step) } else Answer(stringResource(R.string.ask_all), onSeeAll),
        right = Answer(stringResource(R.string.ask_later)) { later() },
        place = place,
        busy = busy,
    )
}

private const val NOD_MILLIS = 520L
private val TURN = 56.dp

/** Every step was put off: the robot stops asking and offers to start over. */
@Composable
internal fun GuideRest(page: Dp, onAgain: () -> Unit, onSeeAll: () -> Unit) {
    Question(
        page = page,
        pose = RobotPose.WAITING,
        title = stringResource(R.string.guide_done_title),
        body = stringResource(R.string.guide_done_body),
        main = Answer(stringResource(R.string.guide_done_again), onAgain),
        left = Answer(stringResource(R.string.guide_all), onSeeAll),
    )
}

@Composable
internal fun SectionHead(text: String, hint: String? = null) {
    Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 8.dp)) {
        Text(text, color = Ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = AppWeights.Title, modifier = Modifier.semantics { heading() })
        if (hint != null) Text(hint, color = InkSoft, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = AppWeights.Strong)
    }
}

/** The question itself: what was found and what the robot would do with it. */
@Composable
private fun GuideStep.question(): String = when (kind) {
    GuideStep.Kind.SAFE -> pluralStringResource(R.plurals.ask_safe, count, count)
    GuideStep.Kind.PICKS -> pluralStringResource(R.plurals.ask_picks, count, count)
    GuideStep.Kind.SIMILAR -> pluralStringResource(R.plurals.ask_similar, count, count)
    GuideStep.Kind.SHRINK -> pluralStringResource(R.plurals.ask_shrink, count, count)
    GuideStep.Kind.APPS -> pluralStringResource(R.plurals.ask_apps, count, count)
    GuideStep.Kind.REVIEW -> stringResource(R.string.ask_review, stringResource(group?.titleRes ?: R.string.home_map_files), ByteFormatter.format(bytes))
    GuideStep.Kind.TRASH -> stringResource(R.string.ask_trash, ByteFormatter.format(bytes))
}

/** Why, how much, and what happens then. */
@Composable
private fun GuideStep.because(plan: CleanupPlan): String {
    val size = ByteFormatter.format(bytes)
    val total = stringResource(R.string.ask_size, size)
    return when (kind) {
        GuideStep.Kind.SAFE -> stringResource(R.string.ask_safe_body, size)
        GuideStep.Kind.PICKS -> stringResource(
            R.string.guide_picks_say,
            plan.suggestedItems.groupBy { it.rowGroup }.entries
                .sortedByDescending { (_, items) -> items.sumOf { it.sizeBytes } }
                .take(2)
                .map { (group, _) -> inSentence(stringResource(group.titleRes), LocalConfiguration.current.locales[0]) }
                .joinToString(", "),
        ) + " " + total
        GuideStep.Kind.SIMILAR -> stringResource(R.string.guide_similar_say) + " " + total
        GuideStep.Kind.REVIEW -> askReasonRes(group)?.let { stringResource(it) } ?: stringResource(R.string.guide_review_say)
        GuideStep.Kind.SHRINK -> stringResource(R.string.tools_shrink_say, size)
        GuideStep.Kind.APPS -> stringResource(R.string.ask_apps_body, size)
        GuideStep.Kind.TRASH -> stringResource(R.string.guide_trash_say)
    }
}

/** A title inside a sentence starts small; German nouns and names like "WhatsApp" keep their capital. */
internal fun inSentence(title: String, locale: java.util.Locale): String =
    if (locale.language == "de" || title.startsWith("WhatsApp") || title.getOrNull(1)?.isUpperCase() == true) {
        title
    } else {
        title.replaceFirstChar { it.lowercase(locale) }
    }
