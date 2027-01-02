package com.bangiapps.aicleaner.ui.robot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.CardLine
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.Mint
import com.bangiapps.aicleaner.ui.theme.Turquoise
import kotlinx.coroutines.delay

/** What the robot is doing on the page it stands on. */
enum class RobotPose {
    /** Waves: the start page. */
    HELLO,

    /** Holds a magnifier: a scan is running. */
    SEARCHING,

    /** Speech bubble with a question mark: the user decides. */
    ASKING,

    /** Holds a document: files it keeps out of every delete list. */
    GUARDING,

    /** Arms up: the work is done. */
    DONE,
}

/**
 * The app's own robot: a phone for a body, a brush to stand on. Drawn here on
 * a 220 x 212 grid (docs/APP_ICON.md), decoration only, so it has no
 * content description; the text beside it says what happens.
 */
@Composable
fun Robot(
    pose: RobotPose,
    width: Dp,
    modifier: Modifier = Modifier,
    /** The robot moves once whenever this changes (what it says, for example). */
    gesture: Any? = null,
) {
    // Both run only for a moment and are read while drawing, so the page is never composed again for them.
    val blink = remember { Animatable(0f) }
    val hop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(BLINK_EVERY_MILLIS)
            blink.animateTo(1f, tween(BLINK_MILLIS))
            blink.animateTo(0f, tween(BLINK_MILLIS))
        }
    }
    LaunchedEffect(gesture, pose) {
        hop.snapTo(1f)
        hop.animateTo(0f, tween(HOP_MILLIS))
    }
    Canvas(modifier.size(width = width, height = width * (GRID_H / GRID_W))) {
        scale(scale = size.width / GRID_W, pivot = Offset.Zero) {
            // A small nod that dies away: three quarters of a swing, then still.
            val t = 1f - hop.value
            val lean = if (hop.value > 0f) kotlin.math.sin(t * 3f * Math.PI.toFloat()) * 5f * hop.value else 0f
            rotate(lean, pivot = Offset(100f, 196f)) { robot(pose, blink.value) }
        }
    }
}

private const val BLINK_EVERY_MILLIS = 3_800L
private const val BLINK_MILLIS = 90
private const val HOP_MILLIS = 700

private const val GRID_W = 220f
private const val GRID_H = 212f

private fun DrawScope.robot(pose: RobotPose, blink: Float) {
    when (pose) {
        RobotPose.DONE -> {
            arm(50f to 104f, 24f to 74f)
            arm(150f to 104f, 176f to 74f)
        }
        else -> {
            arm(50f to 104f, 26f to 126f)
            when (pose) {
                RobotPose.HELLO -> arm(150f to 104f, 176f to 76f)
                RobotPose.SEARCHING -> magnifier()
                RobotPose.ASKING -> question()
                else -> Unit
            }
        }
    }
    body(pose, blink)
    if (pose == RobotPose.GUARDING) document()
}

private fun DrawScope.body(pose: RobotPose, blink: Float) {
    for (x in 51..149 step 14) {
        line(x.toFloat() to 178f, 100f + (x - 100f) * 1.09f to 200f, CardLine, 12f)
    }
    box(38f, 164f, 124f, 22f, 10f, Turquoise)
    box(88f, 152f, 24f, 18f, 0f, Turquoise)
    box(50f, 18f, 100f, 140f, 30f, Accent)
    box(56f, 24f, 88f, 128f, 25f, Color.White)
    box(90f, 31f, 20f, 5f, 2.5f, CardLine)
    box(64f, 42f, 72f, 56f, 20f, Ink)
    when (pose) {
        RobotPose.DONE -> {
            curve(76f to 69f, 85f to 56f, 94f to 69f, 6f)
            curve(106f to 69f, 115f to 56f, 124f to 69f, 6f)
        }
        else -> {
            val shift = if (pose == RobotPose.SEARCHING) 6.5f else 0f
            val open = 8f * (1f - 0.85f * blink)
            for (x in listOf(85f, 115f)) drawOval(Mint, Offset(x + shift - 8f, 66f - open), Size(16f, open * 2f))
        }
    }
    curve(92f to 84f, 100f to 90f, 108f to 84f, 4f)
    box(84f, 108f, 15f, 15f, 4f, Accent)
    box(102f, 108f, 15f, 15f, 4f, CardLine)
    box(84f, 126f, 15f, 15f, 4f, CardLine)
    box(102f, 126f, 15f, 15f, 4f, Turquoise)
}

private fun DrawScope.magnifier() {
    arm(150f to 104f, 172f to 84f)
    line(172f to 84f, 178f to 72f, Ink, 8f)
    drawCircle(Color.White, 20f, Offset(186f, 52f))
    drawCircle(Ink, 20f, Offset(186f, 52f), style = Stroke(8f))
}

private fun DrawScope.document() {
    box(158f, 84f, 46f, 58f, 8f, Color.White)
    drawRoundRect(Accent, Offset(158f, 84f), Size(46f, 58f), CornerRadius(8f), style = Stroke(5f))
    line(169f to 100f, 193f to 100f, Accent, 5f)
    line(169f to 112f, 193f to 112f, Accent, 5f)
    line(169f to 124f, 182f to 124f, Accent, 5f)
    arm(150f to 104f, 166f to 128f)
}

private fun DrawScope.question() {
    arm(150f to 104f, 176f to 78f)
    box(156f, 8f, 58f, 46f, 12f, Accent)
    val tail = Path().apply {
        moveTo(174f, 50f)
        lineTo(174f, 66f)
        lineTo(188f, 52f)
        close()
    }
    drawPath(tail, Accent)
    val mark = Path().apply {
        moveTo(177f, 25f)
        quadraticTo(178f, 17f, 186f, 17f)
        quadraticTo(195f, 17f, 195f, 25f)
        quadraticTo(195f, 30f, 186f, 34f)
    }
    drawPath(mark, Color.White, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(Color.White, 3.4f, Offset(186f, 44f))
}

private fun DrawScope.arm(from: Pair<Float, Float>, to: Pair<Float, Float>) = line(from, to, Turquoise, 13f)

private fun DrawScope.line(from: Pair<Float, Float>, to: Pair<Float, Float>, color: Color, width: Float) =
    drawLine(color, Offset(from.first, from.second), Offset(to.first, to.second), width, StrokeCap.Round)

private fun DrawScope.curve(from: Pair<Float, Float>, via: Pair<Float, Float>, to: Pair<Float, Float>, width: Float) {
    val path = Path().apply {
        moveTo(from.first, from.second)
        quadraticTo(via.first, via.second, to.first, to.second)
    }
    drawPath(path, Mint, style = Stroke(width, cap = StrokeCap.Round))
}

private fun DrawScope.box(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Color) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(radius))
