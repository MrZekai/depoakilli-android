package com.bangiapps.aicleaner.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.ui.motion.enter
import com.bangiapps.aicleaner.ui.robot.Robot
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.OnCard

/**
 * The robot and what it has to say. Every page opens with it, so the user
 * always knows what the app suggests doing there. It gestures once when the
 * words change.
 */
@Composable
fun RobotSays(
    text: String,
    pose: RobotPose,
    modifier: Modifier = Modifier,
    title: String? = null,
    robot: Dp = 92.dp,
    /** On a white page the bubble takes the ice tone. */
    bubble: Color = CardBg,
    gesture: Any = (title ?: "") + text,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Robot(pose, width = robot, gesture = gesture)
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp, bottom = 10.dp)
                .enter(1, gesture)
                .drawBehind {
                    // The bubble's tail points at the robot.
                    val edge = if (rtl) size.width else 0f
                    val out = if (rtl) 12.dp.toPx() else -12.dp.toPx()
                    val y = size.height - 30.dp.toPx()
                    drawPath(
                        Path().apply {
                            moveTo(edge, y - 10.dp.toPx())
                            lineTo(edge + out, y + 4.dp.toPx())
                            lineTo(edge, y + 10.dp.toPx())
                            close()
                        },
                        bubble,
                    )
                }
                .background(bubble, RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            if (title != null) {
                Text(title, color = OnCard, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = AppWeights.Giant)
            }
            Text(
                text,
                color = OnCard,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                fontWeight = AppWeights.Strong,
                modifier = if (title != null) Modifier.padding(top = 4.dp) else Modifier,
            )
        }
    }
}
