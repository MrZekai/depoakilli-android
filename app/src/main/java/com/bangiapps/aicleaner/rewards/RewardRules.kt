package com.bangiapps.aicleaner.rewards

/**
 * What one rewarded video opens. Cleaning itself is never behind a video: the
 * safe clean, "My pick" and picking files by hand stay open to everyone.
 */
enum class RewardGate {
    /** 20 more one-by-one decisions today. */
    DECISIONS,

    /** One shrinking round with every chosen video. */
    VIDEO,

    /** Every similar-photo group for 24 hours. */
    SIMILAR,

    /** The extra Storage Watch notices for 7 days. */
    WATCH,

    /** 60 minutes without banners, list ads and full-screen ads. */
    AD_FREE,
}

/** A count that belongs to one local calendar day. */
data class DayCounter(val day: Long = Long.MIN_VALUE, val count: Int = 0) {
    /** A new day starts at zero; a clock set back keeps the count, so it gives nothing extra. */
    fun on(today: Long): DayCounter = if (today > day) DayCounter(today, 0) else this

    fun used(today: Long): Int = on(today).count

    fun plus(today: Long, amount: Int = 1): DayCounter =
        on(today).let { it.copy(count = (it.count + amount).coerceAtLeast(0)) }
}

/** Limits and rewards. Pure; unit-tested. */
object RewardRules {
    const val DAILY_DECISIONS = 20
    const val EXTRA_DECISIONS = 20
    const val FREE_GROUPS_PER_DAY = 3
    const val SIMILAR_MILLIS = 24L * 60L * 60L * 1000L
    const val WATCH_DAYS = 7
    const val WATCH_MILLIS = WATCH_DAYS * 24L * 60L * 60L * 1000L
    const val AD_FREE_MINUTES = 60

    /** More than this in a day is no longer a favour to the user. Debug builds allow more, so tests can open every gate. */
    val VIDEOS_PER_DAY = if (com.bangiapps.aicleaner.BuildConfig.DEBUG) 20 else 3

    /**
     * When no video can be shown (no connection, nothing to serve), the reward
     * is given anyway this many times a day, so nobody is stuck behind an ad
     * that does not exist.
     */
    const val GRACE_PER_DAY = 2

    /** How long the sheet waits for a video before it offers the reward without one. */
    const val VIDEO_WAIT_MILLIS = 8_000L

    /**
     * A stored end time counts for at most its own length. A small correction
     * of the clock changes nothing; a clock set back by more than a day ends it.
     */
    fun remaining(untilMillis: Long, nowMillis: Long, lengthMillis: Long): Long =
        (untilMillis - nowMillis).let { if (it > lengthMillis + CLOCK_SLACK_MILLIS) 0L else it.coerceIn(0L, lengthMillis) }

    private const val CLOCK_SLACK_MILLIS = 24L * 60L * 60L * 1000L
}

/** Everything the rewards remember on this phone. */
data class RewardState(
    val decisions: DayCounter = DayCounter(),
    val extraDecisions: DayCounter = DayCounter(),
    /** The first shrunk video needs no ad. */
    val videoTrialUsed: Boolean = false,
    /** Shrinking rounds earned and not used yet. */
    val videoRounds: Int = 0,
    val similarGroups: DayCounter = DayCounter(),
    val similarUntil: Long = 0L,
    val watchUntil: Long = 0L,
    val grace: DayCounter = DayCounter(),
    val videos: DayCounter = DayCounter(),
    /** The ad removal is owned; set by the activity, never stored here. */
    val unlocked: Boolean = false,
    /** A cleanup has succeeded on this phone (opens the one-time Storage Watch card). */
    val cleanedOnce: Boolean = false,
) {
    fun decisionsToday(today: Long): Int = decisions.used(today)

    fun decisionLimit(today: Long): Int = RewardRules.DAILY_DECISIONS + extraDecisions.used(today)

    fun decisionsLeft(today: Long): Int = (decisionLimit(today) - decisionsToday(today)).coerceAtLeast(0)

    fun videosLeft(today: Long): Boolean = videos.used(today) < RewardRules.VIDEOS_PER_DAY

    fun similarOpen(nowMillis: Long): Boolean =
        unlocked || RewardRules.remaining(similarUntil, nowMillis, RewardRules.SIMILAR_MILLIS) > 0L

    fun similarGroupsLeft(nowMillis: Long, today: Long): Int =
        if (similarOpen(nowMillis)) Int.MAX_VALUE else (RewardRules.FREE_GROUPS_PER_DAY - similarGroups.used(today)).coerceAtLeast(0)

    fun watchOpen(nowMillis: Long): Boolean =
        unlocked || RewardRules.remaining(watchUntil, nowMillis, RewardRules.WATCH_MILLIS) > 0L

    fun graceLeft(today: Long): Boolean = grace.used(today) < RewardRules.GRACE_PER_DAY

    /** The reward of one finished video. [RewardGate.AD_FREE] lives in AdFreeWindowStore. */
    fun granted(gate: RewardGate, nowMillis: Long, today: Long): RewardState = when (gate) {
        RewardGate.DECISIONS -> copy(extraDecisions = extraDecisions.plus(today, RewardRules.EXTRA_DECISIONS))
        RewardGate.VIDEO -> copy(videoRounds = videoRounds + 1)
        RewardGate.SIMILAR -> copy(similarUntil = nowMillis + RewardRules.SIMILAR_MILLIS)
        RewardGate.WATCH -> copy(watchUntil = nowMillis + RewardRules.WATCH_MILLIS)
        RewardGate.AD_FREE -> this
    }
}
