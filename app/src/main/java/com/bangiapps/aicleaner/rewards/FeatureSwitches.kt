package com.bangiapps.aicleaner.rewards

/**
 * What this build offers. A switch that is off removes the feature from every
 * screen, notice and text.
 */
object FeatureSwitches {
    /** Shrinking big videos on the phone. */
    const val VIDEO_COMPRESSION_AVAILABLE = true

    /** Similar photos (on-device image model). */
    const val SIMILAR_PHOTOS_AVAILABLE = true

    /** Blurry and dark shots, one by one only. */
    const val BAD_SHOTS_AVAILABLE = true

    /** Photo types (documents, memes; on-device image model), one by one only. */
    const val PHOTO_TYPES_AVAILABLE = true

    /** Personal Plan, learning from decisions and ready-made filters: rules on this phone. */
    const val PERSONAL_PLAN_AVAILABLE = true
}
