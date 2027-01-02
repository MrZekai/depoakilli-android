package com.bangiapps.aicleaner.ui.robot

import android.content.res.Resources
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.LifecycleStartEffect
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.ui.motion.motionOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What the robot is doing on the page it stands on. Every pose is a short film
 * rendered from our own 3D model (docs/APP_ICON.md) with a still for phones
 * that have animations turned off.
 */
enum class RobotPose(
    @param:RawRes internal val film: Int,
    @param:DrawableRes internal val still: Int,
    /** How often the film plays before the robot goes back to [WAITING]; 0 plays on. */
    internal val rounds: Int = 0,
) {
    /** Hands on the hips: it knows what to do next. */
    WAITING(R.raw.robot_hazir, R.drawable.robot_hazir),

    /** Waves: the start page. */
    HELLO(R.raw.robot_selam, R.drawable.robot_selam, rounds = 2),

    /** Looks around with a magnifier: a scan is running. */
    SEARCHING(R.raw.robot_ara, R.drawable.robot_ara),

    /** Thinks, then holds out a hand: the user decides. */
    ASKING(R.raw.robot_sor, R.drawable.robot_sor),

    /** Keeps files out of every delete list. */
    GUARDING(R.raw.robot_hazir, R.drawable.robot_hazir),

    /** Sweeps with its brush: files are on their way to Trash. */
    SWEEPING(R.raw.robot_supur, R.drawable.robot_supur),

    /** Nods: it understood the answer. */
    NODDING(R.raw.robot_onay, R.drawable.robot_onay, rounds = 1),

    /** Jumps with its arms up: the work is done. */
    DONE(R.raw.robot_sevin, R.drawable.robot_sevin, rounds = 3),
}

/**
 * The app's own robot. Decoration only, so it has no content description; the
 * text beside it says what happens. [width] is the room it takes in the
 * layout; waving arms and the magnifier may reach a little over it.
 *
 * It is one actor for the whole app: when a page closes and the next one shows
 * the robot somewhere else, it flies there from where it stood.
 */
@Composable
fun Robot(
    pose: RobotPose,
    width: Dp,
    modifier: Modifier = Modifier,
    /** The robot bounces once whenever this changes (what it says, for example). */
    gesture: Any? = null,
) {
    val moving = motionOn()
    val film = rememberFilm(pose, moving)
    val still = painterResource(pose.still)
    val bounce = remember { Animatable(0f) }
    val flight = remember { Animatable(1f) }
    var from by remember { mutableStateOf<Rect?>(null) }
    var here by remember { mutableStateOf<Rect?>(null) }

    if (moving) {
        LaunchedEffect(gesture, pose) {
            bounce.snapTo(0f)
            bounce.animateTo(0f, keyframes {
                durationMillis = BOUNCE_MILLIS
                1f at BOUNCE_MILLIS * 35 / 100
                -.55f at BOUNCE_MILLIS * 70 / 100
            })
        }
        LaunchedEffect(from) {
            if (from != null) {
                flight.snapTo(0f)
                flight.animateTo(1f, spring(dampingRatio = .72f, stiffness = Spring.StiffnessMediumLow))
            }
        }
        DisposableEffect(Unit) { onDispose { here?.let { RobotStage.leave(it) } } }
    }

    Canvas(
        modifier
            .size(width = width, height = width * LAYOUT_RATIO)
            .onGloballyPositioned { at ->
                val now = Rect(at.positionInWindow(), at.size.toSize())
                if (here == null && moving) from = RobotStage.takeOver(now)
                here = now
            }
            .graphicsLayer {
                clip = false
                transformOrigin = TransformOrigin(.5f, 1f)
                val start = from
                val end = here
                val left = 1f - flight.value
                if (start != null && end != null && left != 0f && end.width > 0f) {
                    translationX = (start.center.x - end.center.x) * left
                    translationY = (start.bottom - end.bottom) * left
                    val grow = 1f + (start.width / end.width - 1f) * left
                    scaleX = grow
                    scaleY = grow
                }
                scaleX *= 1f + .07f * bounce.value
                scaleY *= 1f - .09f * bounce.value
            },
    ) {
        // A soft shadow on the floor: thin ovals laid over each other.
        for (ring in 1..SHADOW_RINGS) {
            val part = ring.toFloat() / SHADOW_RINGS
            val w = size.width * (.34f + .5f * part)
            val h = size.height * (.035f + .055f * part)
            drawOval(Color(0x0A102345), Offset((size.width - w) / 2f, size.height * .985f - h / 2f), Size(w, h))
        }
        // The film is wider than the robot (arms, magnifier); it stands on the same floor.
        val filmHeight = size.height * FILM_SCALE
        val filmWidth = filmHeight * FILM_RATIO
        translate((size.width - filmWidth) / 2f, size.height - filmHeight) {
            val playing = film.playing
            if (playing == null) {
                with(still) { draw(Size(filmWidth, filmHeight)) }
            } else {
                film.frame
                playing.setBounds(0, 0, filmWidth.toInt(), filmHeight.toInt())
                drawIntoCanvas { playing.draw(it.nativeCanvas) }
            }
        }
    }
}

/** The film on screen and a counter that redraws the robot, and nothing else, for every frame. */
private class Film {
    var playing by mutableStateOf<AnimatedImageDrawable?>(null)
    var frame by mutableIntStateOf(0)
}

@Composable
private fun rememberFilm(pose: RobotPose, moving: Boolean): Film {
    val film = remember { Film() }
    val resources = LocalContext.current.resources
    LaunchedEffect(pose, moving) {
        if (!moving) {
            film.playing?.stop()
            film.playing = null
            return@LaunchedEffect
        }
        // The film before stays on screen until the new one is ready, so there is no gap.
        val next = withContext(Dispatchers.IO) { open(resources, pose.film) } ?: return@LaunchedEffect
        if (pose.rounds > 0) {
            next.repeatCount = pose.rounds - 1
            val waiting = withContext(Dispatchers.IO) { open(resources, RobotPose.WAITING.film) }
            next.registerAnimationCallback(object : Animatable2.AnimationCallback() {
                override fun onAnimationEnd(drawable: Drawable?) {
                    if (film.playing === next && waiting != null) film.play(waiting)
                }
            })
        }
        film.play(next)
    }
    LifecycleStartEffect(Unit) {
        film.playing?.start()
        onStopOrDispose { film.playing?.stop() }
    }
    DisposableEffect(Unit) {
        onDispose {
            film.playing?.callback = null
            film.playing = null
        }
    }
    return film
}

private fun Film.play(next: AnimatedImageDrawable) {
    playing?.let {
        it.callback = null
        it.stop()
    }
    next.callback = object : Drawable.Callback {
        override fun invalidateDrawable(who: Drawable) {
            frame++
        }

        override fun scheduleDrawable(who: Drawable, what: Runnable, at: Long) {
            MAIN.postAtTime(what, at)
        }

        override fun unscheduleDrawable(who: Drawable, what: Runnable) = MAIN.removeCallbacks(what)
    }
    playing = next
    next.start()
}

private fun open(resources: Resources, @RawRes film: Int): AnimatedImageDrawable? =
    runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(resources, film)) as? AnimatedImageDrawable }.getOrNull()

/** Where the robot stood last, for its flight to the next page. Main thread only. */
private object RobotStage {
    private const val FRESH_MILLIS = 450L
    private var last: Rect? = null
    private var leftAt = 0L

    fun leave(rect: Rect) {
        last = rect
        leftAt = SystemClock.uptimeMillis()
    }

    fun takeOver(now: Rect): Rect? {
        val start = last?.takeIf { SystemClock.uptimeMillis() - leftAt < FRESH_MILLIS && it.width > 0f && now.width > 0f }
        last = null
        return start?.takeIf { (it.center - now.center).getDistance() > 4f || kotlin.math.abs(it.width - now.width) > 4f }
    }
}

private val MAIN = Handler(Looper.getMainLooper())
private const val SHADOW_RINGS = 6
private const val BOUNCE_MILLIS = 340
private const val LAYOUT_RATIO = 1.12f
private const val FILM_SCALE = 1.1f

/** Width by height of a film frame, as the packing script (scripts/art) cuts it. */
internal const val FILM_RATIO = 458f / 379f
