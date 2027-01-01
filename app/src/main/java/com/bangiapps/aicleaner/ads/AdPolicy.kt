package com.bangiapps.aicleaner.ads

import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Counters behind every full-screen ad decision. Pure data. */
data class AdFrequencyState(
    val day: Long = 0L,
    val interstitialsToday: Int = 0,
    val appOpensToday: Int = 0,
    val lastInterstitialAt: Long = 0L,
    val lastAppOpenAt: Long = 0L,
    val lastFullScreenAt: Long = 0L,
    val launchCount: Int = 0,
    val cleanupsCompleted: Int = 0,
    /** The day a rewarded video was last watched to its end. */
    val rewardedDay: Long = Long.MIN_VALUE,
)

/**
 * Every ad limit lives here. Rewarded videos carry the income, so the ads the
 * user does not ask for stay rare. Consent and the ad-free window are checked
 * by the callers. The one break an interstitial may follow is "Done" on a
 * finished cleanup's result.
 */
object AdPolicy {
    /** Off in the first version: nothing may stand between opening the app and its work. */
    const val APP_OPEN_ENABLED = false
    const val APP_OPEN_MIN_LAUNCH = 1
    const val APP_OPEN_MIN_INTERVAL_HOURS = 2L
    const val APP_OPEN_MAX_PER_DAY = 4
    const val APP_OPEN_MAX_WAIT_MS = 3000L
    const val INTERSTITIAL_MIN_INTERVAL_SEC = 600L
    const val INTERSTITIAL_MAX_PER_DAY = 2
    const val FULLSCREEN_GAP_SEC = 60L
    const val NATIVE_LIST_MIN_ROWS = 6
    /** List ads are the small, row-sized card; the large one stays on the result screen. */
    const val NATIVE_LIST_AFTER_ROW = 3


    /** Findings list: after the 3rd row when there are at least 4 rows. */
    const val NATIVE_FINDINGS_AFTER_ROW = NATIVE_LIST_AFTER_ROW
    const val NATIVE_FINDINGS_MIN_ROWS = 4

    fun dayOf(nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): Long =
        TimeUnit.MILLISECONDS.toDays(nowMillis + zone.getOffset(nowMillis))

    /** Resets the daily counters when the local day changes. */
    fun normalized(state: AdFrequencyState, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): AdFrequencyState {
        val today = dayOf(nowMillis, zone)
        return if (state.day == today) state else state.copy(day = today, interstitialsToday = 0, appOpensToday = 0)
    }

    fun canShowInterstitial(
        state: AdFrequencyState,
        nowMillis: Long,
        zone: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        val s = normalized(state, nowMillis, zone)
        // First session: never before the first cleanup.
        if (s.cleanupsCompleted == 0 && s.launchCount <= 1) return false
        // Who chose to watch a video today gets no ad they did not ask for.
        if (s.rewardedDay == s.day) return false
        if (s.interstitialsToday >= INTERSTITIAL_MAX_PER_DAY) return false
        if (s.lastInterstitialAt > 0L &&
            nowMillis - s.lastInterstitialAt < TimeUnit.SECONDS.toMillis(INTERSTITIAL_MIN_INTERVAL_SEC)
        ) return false
        return fullScreenGapOk(s, nowMillis)
    }

    fun canShowAppOpen(
        state: AdFrequencyState,
        nowMillis: Long,
        zone: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        val s = normalized(state, nowMillis, zone)
        if (s.launchCount < APP_OPEN_MIN_LAUNCH) return false
        if (s.appOpensToday >= APP_OPEN_MAX_PER_DAY) return false
        if (s.lastAppOpenAt > 0L &&
            nowMillis - s.lastAppOpenAt < TimeUnit.HOURS.toMillis(APP_OPEN_MIN_INTERVAL_HOURS)
        ) return false
        return fullScreenGapOk(s, nowMillis)
    }

    fun recordInterstitial(state: AdFrequencyState, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): AdFrequencyState {
        val s = normalized(state, nowMillis, zone)
        return s.copy(interstitialsToday = s.interstitialsToday + 1, lastInterstitialAt = nowMillis, lastFullScreenAt = nowMillis)
    }

    fun recordAppOpen(state: AdFrequencyState, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): AdFrequencyState {
        val s = normalized(state, nowMillis, zone)
        return s.copy(appOpensToday = s.appOpensToday + 1, lastAppOpenAt = nowMillis, lastFullScreenAt = nowMillis)
    }

    fun recordRewarded(state: AdFrequencyState, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): AdFrequencyState =
        state.copy(rewardedDay = dayOf(nowMillis, zone), lastFullScreenAt = nowMillis)

    /** Any full-screen ad (including the rewarded video) counts for the 60 s gap. */
    fun recordFullScreen(state: AdFrequencyState, nowMillis: Long): AdFrequencyState =
        state.copy(lastFullScreenAt = nowMillis)

    private fun fullScreenGapOk(s: AdFrequencyState, nowMillis: Long): Boolean =
        s.lastFullScreenAt <= 0L || nowMillis - s.lastFullScreenAt >= TimeUnit.SECONDS.toMillis(FULLSCREEN_GAP_SEC)
}
