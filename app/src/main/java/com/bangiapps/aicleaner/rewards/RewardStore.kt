package com.bangiapps.aicleaner.rewards

import android.content.Context
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** [RewardState] on this phone only; there is no server. */
class RewardStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<RewardState> = _state.asStateFlow()

    fun grant(gate: RewardGate) = write { it.granted(gate, System.currentTimeMillis(), today()) }

    fun countVideo() = write { it.copy(videos = it.videos.plus(today())) }

    fun countGrace() = write { it.copy(grace = it.grace.plus(today())) }

    fun countDecision() = write { it.copy(decisions = it.decisions.plus(today())) }

    fun undoDecision() = write { it.copy(decisions = it.decisions.plus(today(), -1)) }

    fun countSimilarGroup() = write { it.copy(similarGroups = it.similarGroups.plus(today())) }

    /** A round that shrank at least one video uses up the first free one or an earned one. */
    fun useVideoRound() = write {
        if (it.videoRounds > 0) it.copy(videoRounds = it.videoRounds - 1, videoTrialUsed = true) else it.copy(videoTrialUsed = true)
    }

    fun markCleaned() {
        if (!_state.value.cleanedOnce) write { it.copy(cleanedOnce = true) }
    }

    @Synchronized
    private fun write(change: (RewardState) -> RewardState) {
        val next = change(_state.value)
        _state.value = next
        prefs.edit()
            .putCounter("decisions", next.decisions)
            .putCounter("extra_decisions", next.extraDecisions)
            .putBoolean("video_trial_used", next.videoTrialUsed)
            .putInt("video_rounds", next.videoRounds)
            .putCounter("similar_groups", next.similarGroups)
            .putLong("similar_until", next.similarUntil)
            .putLong("watch_until", next.watchUntil)
            .putCounter("grace", next.grace)
            .putCounter("videos", next.videos)
            .putBoolean("cleaned_once", next.cleanedOnce)
            .apply()
    }

    private fun read() = RewardState(
        decisions = counter("decisions"),
        extraDecisions = counter("extra_decisions"),
        videoTrialUsed = prefs.getBoolean("video_trial_used", false),
        videoRounds = prefs.getInt("video_rounds", 0),
        similarGroups = counter("similar_groups"),
        similarUntil = prefs.getLong("similar_until", 0L),
        watchUntil = prefs.getLong("watch_until", 0L),
        grace = counter("grace"),
        videos = counter("videos"),
        cleanedOnce = prefs.getBoolean("cleaned_once", false),
    )

    private fun counter(name: String) =
        DayCounter(prefs.getLong("${name}_day", Long.MIN_VALUE), prefs.getInt("${name}_count", 0))

    private fun android.content.SharedPreferences.Editor.putCounter(name: String, value: DayCounter) =
        putLong("${name}_day", value.day).putInt("${name}_count", value.count)

    companion object {
        private const val PREFS = "rewards"

        /** Local calendar day of the phone's clock. */
        fun today(): Long = LocalDate.now().toEpochDay()
    }
}
