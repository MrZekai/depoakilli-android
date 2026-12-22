package com.bangiapps.aicleaner.rewards

/**
 * When the in-app review sheet may be requested: only after a successful
 * cleanup or an approved video copy, at most once every 90 days, and never
 * after an error. A review moment never shares its place with a full-screen
 * ad. Google Play still decides whether the sheet shows (its own quota).
 */
object ReviewRules {
    const val INTERVAL_MILLIS = 90L * 24L * 60L * 60L * 1000L

    enum class Moment { CLEANUP_SUCCEEDED, VIDEO_APPROVED, ERROR }

    fun mayAsk(moment: Moment, nowMillis: Long, lastAskedMillis: Long): Boolean =
        moment != Moment.ERROR && nowMillis - lastAskedMillis >= INTERVAL_MILLIS
}
