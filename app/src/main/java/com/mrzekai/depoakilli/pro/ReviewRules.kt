package com.mrzekai.depoakilli.pro

/**
 * Faz 4.1/6: when the in-app review sheet may be requested. Only after a
 * successful cleanup or an approved video copy, at most once every 90 days,
 * and never right after a paywall, an error or a cancel. Play still decides
 * whether the sheet actually shows (its own quota).
 */
object ReviewRules {
    const val INTERVAL_MILLIS = 90L * 24L * 60L * 60L * 1000L

    enum class Moment { CLEANUP_SUCCEEDED, VIDEO_APPROVED, PAYWALL, ERROR, CANCELLED }

    fun mayAsk(moment: Moment, nowMillis: Long, lastAskedMillis: Long, paywallOpeningNow: Boolean): Boolean =
        (moment == Moment.CLEANUP_SUCCEEDED || moment == Moment.VIDEO_APPROVED) &&
            !paywallOpeningNow &&
            nowMillis - lastAskedMillis >= INTERVAL_MILLIS
}
