package com.bangiapps.aicleaner.lab

import android.os.SystemClock
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.Menu
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.Window
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlin.math.abs
import kotlin.math.hypot

/** What lies under the finger. */
internal class Target(val kind: Kind, private val label: String) {
    enum class Kind { BUTTON, OFF, AD, LAB, NOTHING }

    fun describe(): String = when (kind) {
        Kind.BUTTON -> "\"$label\""
        Kind.OFF -> "kapali dugme \"$label\""
        Kind.AD -> "reklam alani"
        Kind.LAB -> "test lab"
        Kind.NOTHING -> if (label.isEmpty()) "bos yer" else "yazi \"$label\""
    }
}

internal const val LAB_TAG = "test-lab-dugmesi"

/** Passes every event on unchanged and notes where the finger went. */
internal class TouchWatch(private val window: Window, private val recorder: Recorder) : Window.Callback by window.callback {
    private val before: Window.Callback = window.callback
    private val slop = ViewConfiguration.get(window.context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L
    private var target: Target? = null

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        runCatching { note(event) }
        return before.dispatchTouchEvent(event)
    }

    private fun note(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                downAt = event.eventTime
                // Looked up now: after the tap the page may be gone.
                target = if (recorder.live.panelOpen) null else targetAt(window.decorView, event.x, event.y)
            }
            MotionEvent.ACTION_UP -> {
                val under = target ?: return
                target = null
                if (under.kind == Target.Kind.LAB) return
                val dx = event.x - downX
                val dy = event.y - downY
                val millis = (event.eventTime - downAt).coerceAtLeast(1L)
                if (hypot(dx, dy) <= slop) {
                    recorder.tapped(Tap(under, event.x.toInt(), event.y.toInt(), event.eventTime * 1_000_000L, recorder.screen, millis >= ViewConfiguration.getLongPressTimeout()))
                } else {
                    val way = if (abs(dx) > abs(dy)) (if (dx > 0) "saga" else "sola") else if (dy > 0) "asagi" else "yukari"
                    recorder.swiped("$way ${hypot(dx, dy).toInt()} px, $millis ms, ustunde ${under.describe()}")
                }
            }
            MotionEvent.ACTION_CANCEL -> target = null
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) recorder.swiped("GERI tusu, ${SystemClock.uptimeMillis() - event.downTime} ms")
        return before.dispatchKeyEvent(event)
    }

    // Java default methods are not passed on by "by".
    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>?, menu: Menu?, deviceId: Int) = before.onProvideKeyboardShortcuts(data, menu, deviceId)
    override fun onPointerCaptureChanged(hasCapture: Boolean) = before.onPointerCaptureChanged(hasCapture)
}

private fun targetAt(root: View, x: Float, y: Float): Target {
    var found: Target? = null
    fun look(view: View) {
        if (found?.kind == Target.Kind.LAB || view.visibility != View.VISIBLE) return
        if (view.tag == LAB_TAG) {
            if (view.covers(x, y)) found = Target(Target.Kind.LAB, "")
            return
        }
        if ("AdView" in view.javaClass.simpleName && view.covers(x, y)) {
            found = Target(Target.Kind.AD, "")
            return
        }
        if (view is RootForTest) composeTarget(view, Offset(x, y))?.let { hit -> if (found == null || hit.kind != Target.Kind.NOTHING) found = hit }
        if (view is ViewGroup) for (index in 0 until view.childCount) look(view.getChildAt(index))
    }
    look(root)
    return found ?: Target(Target.Kind.NOTHING, "")
}

private fun View.covers(x: Float, y: Float): Boolean {
    val at = IntArray(2)
    getLocationInWindow(at)
    // Moved views report their place including the translation.
    return x >= at[0] && x < at[0] + width && y >= at[1] && y < at[1] + height
}

private fun composeTarget(root: RootForTest, at: Offset): Target? {
    val under = root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true).filter { it.boundsInWindow.contains(at) }
    val button = under.filter { SemanticsActions.OnClick in it.config || SemanticsProperties.ToggleableState in it.config }.minByOrNull { it.area }
    if (button != null) return Target(if (SemanticsProperties.Disabled in button.config) Target.Kind.OFF else Target.Kind.BUTTON, button.words())
    return Target(Target.Kind.NOTHING, under.sortedBy { it.area }.firstNotNullOfOrNull { node -> node.words().takeIf(String::isNotEmpty) }.orEmpty())
}

private val SemanticsNode.area: Float get() = boundsInWindow.width * boundsInWindow.height

private fun SemanticsNode.words(): String {
    val text = config.getOrNull(SemanticsProperties.Text)?.joinToString(" | ") { it.text }
        ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
        ?: config.getOrNull(SemanticsProperties.Role)?.toString()
        ?: ""
    return maskFiles(text.replace('\n', ' ')).take(70)
}
