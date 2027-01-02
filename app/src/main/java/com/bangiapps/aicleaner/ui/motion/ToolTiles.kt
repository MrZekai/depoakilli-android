package com.bangiapps.aicleaner.ui.motion

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.CardLine
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.Mint
import com.bangiapps.aicleaner.ui.theme.Turquoise

/*
 * The small looping scenes on top of the Tools tiles. Decoration only: no
 * semantics. Time is read while drawing, so a page never composes again.
 */

/** Similar photos: three cards fan out, the side ones fall away, the middle one is kept. */
@Composable
internal fun SimilarScene(modifier: Modifier = Modifier) {
    val time = loop(4_000, still = .62f)
    Scene(modifier) {
        val t = time.value
        for (side in intArrayOf(-1, 1)) {
            val x = track(t, 0f to 0f, .2f to 0f, .35f to 44f, 1f to 44f)
            val y = track(t, 0f to 0f, .2f to 0f, .35f to 5f, .7f to 5f, .85f to 70f, 1f to 70f)
            val turn = track(t, 0f to 0f, .2f to 0f, .35f to 12f, .7f to 12f, .85f to 30f, 1f to 30f)
            val alpha = track(t, 0f to 1f, .7f to 1f, .85f to 0f, 1f to 0f)
            place(side * x, y, side * turn) { photo(54f, 68f, if (side < 0) CardChip else CardLine, alpha) }
        }
        val grow = track(t, 0f to 1f, .25f to 1f, .4f to 1.16f, .9f to 1.16f, 1f to 1f)
        place(0f, 0f, 0f, grow) { photo(54f, 68f, CardChip, 1f) }
        val ok = track(t, 0f to 0f, .4f to 0f, .5f to 1.25f, .56f to 1f, .92f to 1f, 1f to 0f)
        if (ok > 0f) place(24f, -30f, 0f, ok) { check() }
    }
}

/** Downloads: little files drop onto a blue tray. */
@Composable
internal fun DownloadsScene(modifier: Modifier = Modifier) {
    val moving = motionOn()
    val time = loop(3_000, still = 0f)
    val files = filePainters()
    Scene(modifier) {
        val xs = floatArrayOf(-32f, 2f, 34f)
        val rest = floatArrayOf(10f, -16f, 2f)
        repeat(3) { index ->
            val t = (time.value - index / 3f + 1f) % 1f
            val y = if (moving) track(t, 0f to -50f, .55f to 8f, .72f to 8f, .9f to 22f, 1f to 22f) else rest[index]
            val alpha = if (moving) track(t, 0f to 0f, .25f to 1f, .72f to 1f, .9f to 0f, 1f to 0f) else 1f
            val side = 48.dp.toPx()
            translate(center.x + xs[index].dp.toPx() - side / 2f, center.y + y.dp.toPx() - side / 2f) {
                with(files[index % files.size]) { draw(Size(side, side), alpha = alpha) }
            }
        }
        box(center.x - 56.dp.toPx(), size.height - 14.dp.toPx(), 112f, 12f, 6f, Accent)
    }
}

/** Apps: three app squares asleep, breathing, with "z" letters rising. */
@Composable
internal fun AppsScene(modifier: Modifier = Modifier) {
    val moving = motionOn()
    // 7.2 s holds two breaths and three "z"s.
    val time = loop(7_200, still = 0f)
    val z = remember { Path() }
    Scene(modifier) {
        val colors = listOf(Accent, Turquoise, Ink)
        val xs = floatArrayOf(-30f, 22f, -4f)
        val ys = floatArrayOf(-17f, -12f, 23f)
        repeat(3) { index ->
            val breath = track((time.value * 2f) % 1f, 0f to 1f, .5f to .92f, 1f to 1f)
            place(xs[index], ys[index], 0f, breath) {
                box(-23.dp.toPx(), -23.dp.toPx(), 46f, 46f, 14f, colors[index])
                // Closed eyes.
                for (eye in intArrayOf(-1, 1)) box((eye * 9f - 5f).dp.toPx(), -2.dp.toPx(), 10f, 3.5f, 2f, Color.White)
            }
        }
        repeat(2) { index ->
            val t = if (moving) (time.value * 3f + index * .5f) % 1f else .15f + index * .75f
            val alpha = if (moving) track(t, 0f to 0f, .3f to 1f, 1f to 0f) else 1f
            val grow = .7f + .6f * t
            place(44f + 20f * t, -10f - 30f * t, 0f, grow) {
                val s = 5.dp.toPx()
                z.rewind()
                z.moveTo(-s, -s)
                z.lineTo(s, -s)
                z.lineTo(-s, s)
                z.lineTo(s, s)
                drawPath(z, Accent, alpha = alpha, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** WhatsApp: two media cards slide past one after the other. */
@Composable
internal fun MediaScene(modifier: Modifier = Modifier) {
    val moving = motionOn()
    val time = loop(5_000, still = 0f)
    val play = remember { Path() }
    Scene(modifier) {
        repeat(2) { index ->
            val t = (time.value + index * .5f) % 1f
            val x = if (moving) track(t, 0f to 70f, .08f to 70f, .16f to 0f, .44f to 0f, .54f to -70f, 1f to -70f) else if (index == 0) 14f else -14f
            val y = if (moving) 0f else if (index == 0) 10f else -10f
            val alpha = if (moving) track(t, 0f to 0f, .08f to 0f, .16f to 1f, .44f to 1f, .54f to 0f, 1f to 0f) else 1f
            val grow = if (moving) track(t, 0f to .8f, .08f to .8f, .16f to 1f, .44f to 1f, .54f to .8f, 1f to .8f) else 1f
            // The still picture draws the back card first.
            val video = if (moving) index == 1 else index == 0
            place(x, y, 0f, grow) {
                photo(104f, 66f, if (video) CardLine else CardChip, alpha)
                if (video) {
                    drawCircle(Color.White, 14.dp.toPx(), Offset.Zero, alpha = alpha)
                    val s = 6.dp.toPx()
                    play.rewind()
                    play.moveTo(-s * .7f, -s)
                    play.lineTo(s, 0f)
                    play.lineTo(-s * .7f, s)
                    play.close()
                    drawPath(play, Accent, alpha = alpha)
                }
            }
        }
    }
}

/** 0 to 1 again and again; [still] when animations are off. */
@Composable
private fun loop(millis: Int, still: Float): State<Float> = if (motionOn()) {
    rememberInfiniteTransition(label = "tile").animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "tile")
} else {
    remember { mutableFloatStateOf(still) }
}

/** The 96 dp stage of a tile; narrow tiles shrink the whole scene. */
@Composable
private fun Scene(modifier: Modifier, draw: DrawScope.() -> Unit) {
    Canvas(modifier.fillMaxWidth().height(96.dp)) {
        scale((size.width / 144.dp.toPx()).coerceAtMost(1f)) { draw() }
    }
}

/** Value at [t] on a line through [points] (time to value), eased between them. */
private fun track(t: Float, vararg points: Pair<Float, Float>): Float {
    for (i in 1 until points.size) {
        val (end, to) = points[i]
        if (t > end) continue
        val (start, from) = points[i - 1]
        val part = if (end > start) ((t - start) / (end - start)).coerceIn(0f, 1f) else 1f
        return from + (to - from) * part * part * (3f - 2f * part)
    }
    return points.last().second
}

/** Draws around a point [x], [y] dp away from the middle. */
private fun DrawScope.place(x: Float, y: Float, turn: Float, grow: Float = 1f, draw: DrawScope.() -> Unit) {
    translate(center.x + x.dp.toPx(), center.y + y.dp.toPx()) {
        rotate(turn, Offset.Zero) { scale(grow, grow, Offset.Zero) { draw() } }
    }
}

private fun DrawScope.box(left: Float, top: Float, w: Float, h: Float, round: Float, color: Color, alpha: Float = 1f) {
    drawRoundRect(color, Offset(left, top), Size(w.dp.toPx(), h.dp.toPx()), CornerRadius(round.dp.toPx()), alpha = alpha)
}

/** A painted landscape in a white frame, centred on the origin. */
private fun DrawScope.photo(w: Float, h: Float, sky: Color, alpha: Float) {
    val wide = w.dp.toPx()
    val tall = h.dp.toPx()
    val edge = 3.dp.toPx()
    val left = -wide / 2f
    val top = -tall / 2f
    // A soft shadow, then the frame.
    box(left, top + 2.dp.toPx(), w, h, 11f, Ink, alpha * .18f)
    box(left, top, w, h, 10f, Color.White, alpha)
    val inside = Rect(left + edge, top + edge, -left - edge, -top - edge)
    clipPath(Path().apply { addRoundRect(RoundRect(inside, CornerRadius(7.dp.toPx()))) }) {
        drawRect(sky, inside.topLeft, inside.size, alpha = alpha)
        drawCircle(Mint, tall * .11f, Offset(inside.left + inside.width * .72f, inside.top + inside.height * .24f), alpha = alpha)
        val base = inside.bottom
        drawPath(hill(inside.left - inside.width * .3f, inside.left + inside.width * .75f, base, inside.height * .55f), Turquoise, alpha = alpha)
        drawPath(hill(inside.left + inside.width * .3f, inside.right + inside.width * .25f, base, inside.height * .4f), Accent, alpha = alpha)
    }
}

private fun hill(from: Float, to: Float, base: Float, height: Float) = Path().apply {
    moveTo(from, base)
    lineTo((from + to) / 2f, base - height)
    lineTo(to, base)
    close()
}

/** The turquoise round tick, centred on the origin. */
private fun DrawScope.check() {
    drawCircle(Turquoise, 15.dp.toPx(), Offset.Zero)
    val tick = Path().apply {
        moveTo(-7.dp.toPx(), 0f)
        lineTo(-2.dp.toPx(), 5.dp.toPx())
        lineTo(7.dp.toPx(), -5.dp.toPx())
    }
    drawPath(tick, Ink, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}
