package com.bangiapps.aicleaner.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.OnCard
import kotlinx.coroutines.launch

/**
 * A card that is answered by throwing it: left (true) is "delete", right
 * (false) is "keep". [leaving] is the same answer given with a button: the
 * card flies off first, then [onAnswer] hears it. Put it inside `key(item)`.
 * When an answer did not count (nothing was moved), change [returned] and the
 * card comes back. The content gets how far the card is out, -1 to 1.
 */
@Composable
fun SwipeAway(
    leaving: Boolean?,
    onAnswer: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    returned: Int = 0,
    content: @Composable ColumnScope.(amount: () -> Float) -> Unit,
) {
    val moving = motionOn()
    val x = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var width by remember { mutableFloatStateOf(1f) }
    var gone by remember { mutableStateOf(false) }
    val decide = rememberUpdatedState(onAnswer)
    suspend fun leave(delete: Boolean) {
        if (gone) return
        gone = true
        if (moving) x.animateTo(if (delete) -width * 1.25f else width * 1.25f, tween(LEAVE_MILLIS))
        decide.value(delete)
    }
    LaunchedEffect(leaving) { leaving?.let { leave(it) } }
    LaunchedEffect(returned) {
        if (returned > 0) {
            gone = false
            x.animateTo(0f, spring(dampingRatio = .7f))
        }
    }
    Column(
        modifier = modifier
            .enter(0)
            .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
            .graphicsLayer {
                translationX = x.value
                rotationZ = x.value / width * 14f
                // Deleted cards also sink and shrink, on their way to the bin.
                val down = (-x.value / width - .3f).coerceAtLeast(0f)
                translationY = down * size.height * .35f
                scaleX = 1f - down * .35f
                scaleY = scaleX
            }
            .pointerInput(Unit) {
                val threshold = size.width * 0.28f
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            when {
                                x.value <= -threshold -> leave(true)
                                x.value >= threshold -> leave(false)
                                else -> x.animateTo(0f, spring(dampingRatio = .6f))
                            }
                        }
                    },
                    onDragCancel = { scope.launch { x.animateTo(0f) } },
                ) { change, amount ->
                    change.consume()
                    if (!gone) scope.launch { x.snapTo(x.value + amount) }
                }
            },
    ) {
        content { x.value / width }
    }
}

/** What letting go would do, written on the card while it is dragged. */
@Composable
fun BoxScope.SwipeStamp(text: String, place: Alignment, ground: Color, amount: () -> Float) {
    Text(
        text,
        color = OnCard,
        fontSize = 19.sp,
        fontWeight = AppWeights.Giant,
        modifier = Modifier
            .align(place)
            .padding(16.dp)
            .graphicsLayer { alpha = (amount() * 4f).coerceIn(0f, 1f) }
            .clearAndSetSemantics {}
            .background(ground, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

private const val LEAVE_MILLIS = 280
