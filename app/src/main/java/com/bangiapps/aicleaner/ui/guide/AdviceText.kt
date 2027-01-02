package com.bangiapps.aicleaner.ui.guide

import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.guide.FileAdvice
import com.bangiapps.aicleaner.ui.robot.RobotPose

/** The robot's words for one file. */
internal val FileAdvice.textRes: Int
    get() = when (this) {
        FileAdvice.KEEP_HABIT -> R.string.advice_keep_habit
        FileAdvice.YOUR_SHOT -> R.string.advice_your_shot
        FileAdvice.DELETE_OLD -> R.string.advice_old
        FileAdvice.UNSURE -> R.string.advice_unsure
    }

/** "Keep" is then the strong button. */
internal val FileAdvice.wouldKeep: Boolean get() = this == FileAdvice.KEEP_HABIT || this == FileAdvice.YOUR_SHOT

internal fun FileAdvice.pose(answered: Boolean): RobotPose = when {
    answered -> RobotPose.NODDING
    this == FileAdvice.DELETE_OLD -> RobotPose.WAITING
    else -> RobotPose.ASKING
}
