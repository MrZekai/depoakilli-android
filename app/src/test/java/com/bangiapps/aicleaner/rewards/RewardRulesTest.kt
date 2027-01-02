package com.bangiapps.aicleaner.rewards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardRulesTest {
    private val now = 1_800_000_000_000L
    private val today = 20_833L
    private val hour = 3_600_000L

    @Test
    fun `twenty decisions a day and twenty more per video`() {
        var s = RewardState()
        assertEquals(20, s.decisionsLeft(today))
        s = s.copy(decisions = DayCounter(today, 20))
        assertEquals(0, s.decisionsLeft(today))
        s = s.granted(RewardGate.DECISIONS, now, today)
        assertEquals(20, s.decisionsLeft(today))
        s = s.granted(RewardGate.DECISIONS, now, today)
        assertEquals(60, s.decisionLimit(today))
    }

    @Test
    fun `extra decisions end with the day`() {
        val s = RewardState(decisions = DayCounter(today, 35)).granted(RewardGate.DECISIONS, now, today)
        assertEquals(5, s.decisionsLeft(today))
        assertEquals(20, s.decisionsLeft(today + 1))
    }

    @Test
    fun `a clock set back to yesterday gives no new decisions`() {
        val s = RewardState(decisions = DayCounter(today, 20))
        assertEquals(0, s.decisionsLeft(today - 1))
    }

    @Test
    fun `undo never goes below zero`() {
        assertEquals(0, DayCounter(today, 0).plus(today, -1).count)
    }

    @Test
    fun `similar groups three a day, all of them for a day after a video`() {
        val s = RewardState(similarGroups = DayCounter(today, 3))
        assertEquals(0, s.similarGroupsLeft(now, today))
        assertEquals(3, s.similarGroupsLeft(now, today + 1))
        val open = s.granted(RewardGate.SIMILAR, now, today)
        assertEquals(Int.MAX_VALUE, open.similarGroupsLeft(now + 23 * hour, today))
        assertFalse(open.similarOpen(now + 24 * hour))
    }

    @Test
    fun `watch notices for seven days`() {
        val s = RewardState().granted(RewardGate.WATCH, now, today)
        assertTrue(s.watchOpen(now))
        assertTrue(s.watchOpen(now + 7 * 24 * hour - 1))
        assertFalse(s.watchOpen(now + 7 * 24 * hour))
        assertFalse(RewardState().watchOpen(now))
    }

    @Test
    fun `a clock set back cannot stretch a reward`() {
        val s = RewardState().granted(RewardGate.WATCH, now, today)
        assertFalse(s.watchOpen(now - 30 * 24 * hour))
    }

    @Test
    fun `each video earns one shrinking round`() {
        assertEquals(2, RewardState().granted(RewardGate.VIDEO, now, today).granted(RewardGate.VIDEO, now, today).videoRounds)
    }

    @Test
    fun `without a video the reward is given twice a day`() {
        var s = RewardState()
        repeat(RewardRules.GRACE_PER_DAY) {
            assertTrue(s.graceLeft(today))
            s = s.copy(grace = s.grace.plus(today))
        }
        assertFalse(s.graceLeft(today))
        assertTrue(s.graceLeft(today + 1))
    }

    @Test
    fun `the review sheet follows success only, every ninety days`() {
        assertTrue(ReviewRules.mayAsk(ReviewRules.Moment.CLEANUP_SUCCEEDED, now, 0L))
        assertTrue(ReviewRules.mayAsk(ReviewRules.Moment.VIDEO_APPROVED, now, now - ReviewRules.INTERVAL_MILLIS))
        assertFalse(ReviewRules.mayAsk(ReviewRules.Moment.CLEANUP_SUCCEEDED, now, now - ReviewRules.INTERVAL_MILLIS + 1))
        assertFalse(ReviewRules.mayAsk(ReviewRules.Moment.ERROR, now, 0L))
    }
}
