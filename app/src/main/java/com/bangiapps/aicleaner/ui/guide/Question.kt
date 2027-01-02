package com.bangiapps.aicleaner.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.ui.common.MainButton
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.motion.PassingFiles
import com.bangiapps.aicleaner.ui.motion.SpokenTitle
import com.bangiapps.aicleaner.ui.motion.StageDisc
import com.bangiapps.aicleaner.ui.motion.enter
import com.bangiapps.aicleaner.ui.robot.Robot
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardLine
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.Turquoise

/** A button: what it says and what it does. */
internal class Answer(val label: String, val onClick: () -> Unit)

/** "Question 2 of 5". */
internal data class QuestionPlace(val index: Int, val total: Int)

private val STAGE_MIN = 112.dp
private val STAGE_MAX = 340.dp

/**
 * One page, one question: the robot on top, what it found, the answer it
 * suggests as the only big button and two quiet ones beside it. The robot takes
 * the room the words leave, so nothing has to be scrolled to answer.
 */
@Composable
internal fun Question(
    /** Height of the page; the question fills it. */
    page: Dp,
    pose: RobotPose,
    title: String,
    body: String?,
    main: Answer?,
    modifier: Modifier = Modifier,
    left: Answer? = null,
    right: Answer? = null,
    place: QuestionPlace? = null,
    busy: Boolean = false,
    searching: Boolean = false,
    extra: (@Composable () -> Unit)? = null,
    /** Names the question. While it stays, a new count in [title] changes the number and nothing else. */
    id: Any = title,
) {
    StageLayout(
        page = page,
        modifier = modifier,
        stage = { Stage(pose, gesture = id, searching = searching) },
    ) {
        if (place != null && place.total > 1) PlaceDots(place)
        // A new question comes in piece by piece; the robot itself stays.
        key(id) {
            SpokenTitle(title, Modifier.fillMaxWidth(), sizeSp = titleSize(title), id = id)
            if (body != null) {
                Text(
                    body,
                    color = InkSoft,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = AppWeights.Strong,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).enter(2),
                )
            }
            Spacer(Modifier.height(16.dp))
            extra?.invoke()
            if (main != null) MainButton(label = main.label, onClick = main.onClick, busy = busy, modifier = Modifier.enter(3))
            if (left != null || right != null) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp).enter(4), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOfNotNull(left, right).forEach {
                        PillButton(text = it.label, onClick = it.onClick, style = PillStyle.SOFT, enabled = !busy, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Long sentences and large letters get a smaller title, never a cut one. */
@Composable
private fun titleSize(title: String): Int {
    val roomy = LocalConfiguration.current.screenHeightDp / LocalDensity.current.fontScale
    return when {
        roomy < 600f || title.length > 90 -> 22
        roomy < 720f || title.length > 32 -> 25
        else -> 28
    }
}

/** The robot in front of its disc, as large as the room allows. */
@Composable
internal fun Stage(pose: RobotPose, gesture: Any?, searching: Boolean = false, beside: (@Composable androidx.compose.foundation.layout.BoxScope.() -> Unit)? = null) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = min(maxHeight, maxWidth).coerceAtMost(310.dp)
        StageDisc(side * .96f, beat = gesture)
        if (searching) PassingFiles(Modifier.fillMaxSize())
        if (beside == null) {
            Robot(pose, width = side * .74f, gesture = gesture)
        } else {
            Robot(pose, width = side * .62f, gesture = gesture, modifier = Modifier.align(Alignment.BottomStart).padding(start = (maxWidth - side) / 2, bottom = side * .06f))
            beside()
        }
    }
}

/** Words first: they take what they need, the stage gets the rest of [page]. */
@Composable
internal fun StageLayout(page: Dp, modifier: Modifier = Modifier, stage: @Composable () -> Unit, words: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Box { stage() }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, content = words)
        },
    ) { (stageBox, wordsBox), constraints ->
        val below = wordsBox.measure(Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth))
        val room = (page.roundToPx() - below.height - 8.dp.roundToPx()).coerceIn(STAGE_MIN.roundToPx(), STAGE_MAX.roundToPx())
        val above = stageBox.measure(Constraints.fixed(constraints.maxWidth, room))
        val gap = 8.dp.roundToPx()
        val all = room + gap + below.height
        val height = maxOf(all, page.roundToPx())
        layout(constraints.maxWidth, height) {
            val top = (height - all) / 2
            above.place(0, top)
            below.place(0, top + room + gap)
        }
    }
}

@Composable
private fun PlaceDots(place: QuestionPlace) {
    val label = stringResource(R.string.ask_step, place.index + 1, place.total)
    Row(
        Modifier.padding(bottom = 10.dp).clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(place.total) { index ->
            val width by animateDpAsState(if (index == place.index) 28.dp else 9.dp, label = "dot")
            Box(
                Modifier.height(9.dp).width(width).background(
                    when {
                        index < place.index -> Turquoise
                        index == place.index -> Accent
                        else -> CardLine
                    },
                    CircleShape,
                ),
            )
        }
    }
}
