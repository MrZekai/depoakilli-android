package com.bangiapps.aicleaner.ui.motion

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.Mint
import com.bangiapps.aicleaner.ui.theme.Turquoise
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

/*
 * How things move. Every animation is read while drawing (graphicsLayer or
 * Canvas), so nothing here makes a page compose again, and all of it stands
 * still when the phone's animations are off.
 */

/** False when the user turned animations off in Android's settings, and in previews. */
@Composable
fun motionOn(): Boolean = !LocalInspectionMode.current && remember { ValueAnimator.areAnimatorsEnabled() }

private val Arrive = CubicBezierEasing(.2f, .9f, .3f, 1.1f)
private const val STAGGER_MILLIS = 55L

/** The part of a page slides up into place once; [order] staggers the parts. */
fun Modifier.enter(order: Int = 0, key: Any? = Unit): Modifier = composed {
    if (!motionOn()) return@composed this
    val shown = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        delay(order * STAGGER_MILLIS)
        shown.animateTo(1f, tween(420, easing = Arrive))
    }
    graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        translationY = (1f - shown.value) * 22.dp.toPx()
    }
}

/** Gives a little under the finger. Use the same [source] as the clickable. */
fun Modifier.press(source: MutableInteractionSource): Modifier = composed {
    val down by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) .955f else 1f, spring(dampingRatio = .5f, stiffness = 700f), label = "press")
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** What the robot says, word by word. Screen readers get the whole sentence at once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpokenTitle(
    text: String,
    modifier: Modifier = Modifier,
    sizeSp: Int = 28,
    color: Color = Ink,
    center: Boolean = true,
    /** The sentence is spoken again only when this changes; a new number in it just stands there. */
    id: Any = text,
) {
    val style = LocalTextStyle.current.merge(TextStyle(color = color, fontSize = sizeSp.sp, lineHeight = (sizeSp * 1.17f).sp, fontWeight = AppWeights.Giant))
    val moving = motionOn()
    val clock = remember(id) { Animatable(if (moving) 0f else Float.MAX_VALUE) }
    val words = remember(text) { spokenWords(text) }
    if (moving) {
        LaunchedEffect(id) {
            if (clock.value == Float.MAX_VALUE) return@LaunchedEffect
            val end = WORD_START + words.size * WORD_STEP + WORD_MILLIS
            clock.animateTo(end, tween(end.toInt(), easing = LinearEasing))
            clock.snapTo(Float.MAX_VALUE)
        }
    }
    FlowRow(
        modifier.clearAndSetSemantics {
            this.text = AnnotatedString(text)
            heading()
        },
        horizontalArrangement = Arrangement.spacedBy((sizeSp * .24f).dp, if (center) androidx.compose.ui.Alignment.CenterHorizontally else androidx.compose.ui.Alignment.Start),
    ) {
        words.forEachIndexed { index, word ->
            Text(
                word,
                style = style,
                modifier = Modifier.graphicsLayer {
                    val t = ((clock.value - WORD_START - index * WORD_STEP) / WORD_MILLIS).coerceIn(0f, 1f)
                    val eased = Arrive.transform(t)
                    alpha = t
                    translationY = (1f - eased) * 12.dp.toPx()
                    scaleX = .86f + .14f * eased
                    scaleY = scaleX
                },
            )
        }
    }
}

/** The words in the order they come. A short last word stays with the one before it, never alone on a line. */
internal fun spokenWords(text: String): List<String> {
    val words = text.split(' ').filter { it.isNotEmpty() }
    if (words.size < 3 || words.last().length > SHORT_WORD) return words
    return words.dropLast(2) + (words[words.size - 2] + "\u00A0" + words.last())
}

private const val SHORT_WORD = 5
private const val WORD_START = 140f
private const val WORD_STEP = 42f
private const val WORD_MILLIS = 320f

/** A figure that runs up (or down) to [target]. [start] is where it begins. */
@Composable
fun runningBytes(target: Long, start: Long = 0L, millis: Int = 1_200): State<Long> {
    val moving = motionOn()
    return produceState(if (moving) start else target, target) {
        if (!moving) {
            value = target
            return@produceState
        }
        val run = Animatable(0f)
        val first = value
        val figure = this
        run.animateTo(1f, tween(millis, easing = FastOutSlowInEasing)) { figure.value = first + ((target - first) * run.value).toLong() }
        figure.value = target
    }
}

/**
 * The white disc the robot stands in front of. It beats once when [beat]
 * changes; an endless movement here would redraw the page all day.
 */
@Composable
fun StageDisc(diameter: Dp, modifier: Modifier = Modifier, beat: Any? = Unit) {
    val grown = remember { Animatable(0f) }
    if (motionOn()) {
        LaunchedEffect(beat) {
            grown.animateTo(1f, tween(220))
            grown.animateTo(0f, spring(dampingRatio = .45f, stiffness = 220f))
        }
    }
    Box(
        modifier
            .size(diameter)
            .graphicsLayer {
                scaleX = 1f + .06f * grown.value
                scaleY = scaleX
            }
            .background(Color.White, CircleShape),
    )
}

/** The bin. [open] lifts the lid (0 closed, 1 open); [shake] tips it from side to side while it empties. */
@Composable
fun Bin(size: Dp, open: () -> Float, modifier: Modifier = Modifier, shake: () -> Float = { 0f }, squash: () -> Float = { 0f }) {
    Box(
        modifier.size(size).graphicsLayer {
            transformOrigin = TransformOrigin(.5f, .95f)
            rotationZ = sin(shake() * Math.PI.toFloat() * 6f) * 7f
            scaleX = 1f + .06f * squash()
            scaleY = 1f - .06f * squash()
        },
    ) {
        Image(painterResource(R.drawable.bin_body), contentDescription = null, modifier = Modifier.fillMaxSize())
        Image(
            painterResource(R.drawable.bin_lid),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                transformOrigin = TransformOrigin(.8f, .24f)
                rotationZ = 38f * open()
                translationX = this.size.width * .08f * open()
                translationY = -this.size.height * .14f * open()
            },
        )
    }
}

/** The little 3D files that fly around the robot. */
@Composable
fun filePainters(): List<Painter> = listOf(painterResource(R.drawable.file_page), painterResource(R.drawable.file_photo), painterResource(R.drawable.file_video))

/** How many files fly and what part of the flight one of them takes. */
private const val FLIGHTS = 15
private const val FLIGHT_PART = .3f

/** When file [index] lands, as a part of the whole. */
internal fun landsAt(index: Int): Float = index * (1f - FLIGHT_PART) / (FLIGHTS - 1) + FLIGHT_PART

/**
 * Files fly in an arc from [from] to [to] while [progress] runs from 0 to 1.
 * Both points are in this canvas.
 */
@Composable
fun FlyingFiles(progress: () -> Float, from: DrawScope.() -> Offset, to: DrawScope.() -> Offset, modifier: Modifier = Modifier) {
    val files = filePainters()
    val luck = remember { List(FLIGHTS) { Triple(Random.nextFloat() - .5f, Random.nextFloat() - .5f, Random.nextFloat() - .5f) } }
    Canvas(modifier) {
        val now = progress()
        if (now <= 0f || now >= 1f) return@Canvas
        val start = from()
        val end = to()
        val side = 54.dp.toPx()
        luck.forEachIndexed { index, (a, b, c) ->
            val t = (now - (landsAt(index) - FLIGHT_PART)) / FLIGHT_PART
            if (t <= 0f || t >= 1f) return@forEachIndexed
            val x0 = start.x + a * 110.dp.toPx()
            val y0 = start.y + b * 60.dp.toPx()
            val peak = minOf(y0, end.y) - (80 + 50 * c).dp.toPx()
            val u = 1f - t
            val x = u * u * x0 + 2 * u * t * ((x0 + end.x) / 2f) + t * t * end.x
            val y = u * u * y0 + 2 * u * t * peak + t * t * end.y
            val grow = if (t < .2f) t / .2f else if (t > .75f) 1f - (t - .75f) / .25f * .6f else 1f
            val s = side * grow
            translate(x - s / 2f, y - s / 2f) {
                rotate(a * 260f * t, Offset(s / 2f, s / 2f)) {
                    with(files[index % files.size]) { draw(Size(s, s), alpha = (t / .12f).coerceAtMost(1f)) }
                }
            }
        }
    }
}

private const val CONFETTI_END = .54f

private class Paper(val x: Float, val up: Float, val drift: Float, val spin: Float, val w: Float, val h: Float, val late: Float, val color: Color)

/** One burst of paper in the app's own colours; starts when it enters the page. */
@Composable
fun Confetti(modifier: Modifier = Modifier, key: Any? = Unit) {
    if (!motionOn()) return
    val fall = remember(key) { Animatable(0f) }
    val papers = remember(key) {
        val colors = listOf(Accent, Turquoise, Mint, Ink, Color.White)
        List(48) {
            Paper(Random.nextFloat() - .5f, .3f + Random.nextFloat() * .35f, Random.nextFloat() - .5f, Random.nextFloat() * 900f - 450f, 7f + Random.nextFloat() * 6f, 10f + Random.nextFloat() * 9f, Random.nextFloat() * .12f, colors[it % colors.size])
        }
    }
    LaunchedEffect(key) { fall.animateTo(1f, tween(2_300, easing = LinearEasing)) }
    Canvas(modifier.fillMaxSize()) {
        if (fall.value >= 1f) return@Canvas
        val floor = size.height * .36f
        for (paper in papers) {
            val t = ((fall.value - paper.late) / (1f - paper.late)).coerceIn(0f, 1f)
            if (t == 0f) continue
            val x = size.width * (.5f + paper.x * .16f + paper.drift * 1.3f * t)
            // Thrown up, then it falls out of the page.
            val y = floor - size.height * paper.up * 4f * t * (1f - t * 1.55f) * .8f + size.height * .5f * t * t
            // It fades out above the middle of the page: nothing may cover the ad at the end of it.
            val shown = ((CONFETTI_END - y / size.height) / .12f).coerceIn(0f, 1f)
            if (shown == 0f) continue
            rotate(paper.spin * t, Offset(x, y)) {
                drawRoundRect(paper.color.copy(alpha = shown), Offset(x, y), Size(paper.w.dp.toPx(), paper.h.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
            }
        }
    }
}

/** Files drift past the robot's magnifier while it looks through the phone. */
@Composable
fun PassingFiles(modifier: Modifier = Modifier) {
    if (!motionOn()) return
    val files = filePainters()
    val run by rememberInfiniteTransition(label = "files").animateFloat(0f, 1f, infiniteRepeatable(tween(5_600, easing = LinearEasing)), label = "files")
    Canvas(modifier) {
        val count = 8
        val side = 46.dp.toPx()
        repeat(count) { index ->
            val t = (run + index.toFloat() / count) % 1f
            val x = size.width * (-.1f + 1.2f * t)
            val y = size.height * (.42f + .2f * sin(t * Math.PI.toFloat()))
            val edge = (minOf(t, 1f - t) / .14f).coerceIn(0f, 1f)
            translate(x - side / 2f, y - side / 2f) {
                rotate((t - .5f) * 40f, Offset(side / 2f, side / 2f)) { with(files[index % files.size]) { draw(Size(side, side), alpha = edge) } }
            }
        }
    }
}
