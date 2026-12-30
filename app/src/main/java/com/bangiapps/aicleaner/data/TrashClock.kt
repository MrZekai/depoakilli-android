package com.bangiapps.aicleaner.data

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Guards the Trash against a wrong phone clock. The 7 days are counted with the
 * wall clock, so a date that jumps ahead (dead battery, a manual change) would
 * make every trashed file look expired at once. After a jump nothing is removed
 * until a second look at least [CONFIRM_MILLIS] later still agrees; a clock that
 * went back in between cancels the suspicion. The price is that after a long
 * pause (phone off) expired files stay about a day longer.
 */
data class TrashClock(val lastSeen: Long = 0L, val suspectSince: Long = 0L) {
    /** The clock after looking at [now]. */
    fun observe(now: Long): TrashClock = when {
        now < lastSeen -> TrashClock(lastSeen = now)
        // While in doubt, looks a few days apart are normal; a second big jump starts the doubt again.
        suspectSince > 0L -> TrashClock(now, if (now - lastSeen > MAX_DOUBT_GAP_MILLIS) now else suspectSince)
        lastSeen <= 0L || now - lastSeen > MAX_GAP_MILLIS -> TrashClock(lastSeen = now, suspectSince = now)
        else -> copy(lastSeen = now)
    }

    /** Whether expired files may be removed at [now]; ask after [observe]. */
    fun mayPurge(now: Long): Boolean = suspectSince <= 0L || now - suspectSince >= CONFIRM_MILLIS

    companion object {
        val MAX_GAP_MILLIS: Long = TimeUnit.DAYS.toMillis(2)
        val MAX_DOUBT_GAP_MILLIS: Long = TimeUnit.DAYS.toMillis(14)
        val CONFIRM_MILLIS: Long = TimeUnit.DAYS.toMillis(1)

        fun read(file: File): TrashClock = runCatching {
            val (seen, suspect) = file.readText().trim().split(' ').map(String::toLong)
            TrashClock(seen, suspect)
        }.getOrDefault(TrashClock())

        fun write(file: File, clock: TrashClock) {
            runCatching {
                file.parentFile?.mkdirs()
                file.writeText("${clock.lastSeen} ${clock.suspectSince}")
            }
        }
    }
}
