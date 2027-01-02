package com.bangiapps.aicleaner.guide

import com.bangiapps.aicleaner.data.StoragePathRules
import com.bangiapps.aicleaner.model.CleanableItem
import com.bangiapps.aicleaner.shield.ShieldMark

/**
 * What the robot says about one file in a one-by-one review. Only from facts
 * the app has (the user's own habit, the folder, the last change); when they do
 * not point anywhere it says so instead of guessing.
 */
enum class FileAdvice {
    /** Files of this kind were kept almost every time. */
    KEEP_HABIT,

    /** Shot with this phone's camera: may be a memory. */
    YOUR_SHOT,

    /** Not changed for over a year. */
    DELETE_OLD,
    UNSURE,
    ;

    companion object {
        const val OLD_DAYS = 365

        fun of(item: CleanableItem, nowMillis: Long): FileAdvice = when {
            item.usuallyKept -> KEEP_HABIT
            StoragePathRules.isCameraPath(item.relativePath) -> YOUR_SHOT
            // A file whose text was not read could be a document: no "delete" from the robot.
            item.shield != ShieldMark.NOT_NEEDED && item.shield != ShieldMark.CLEAR -> UNSURE
            item.modifiedAtMillis > 0L && nowMillis - item.modifiedAtMillis >= OLD_DAYS * 86_400_000L -> DELETE_OLD
            else -> UNSURE
        }

        /** A file the scan said nothing about: only where it lies is known. */
        fun ofPath(relativePath: String): FileAdvice = if (StoragePathRules.isCameraPath(relativePath)) YOUR_SHOT else UNSURE
    }
}
