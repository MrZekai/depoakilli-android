package com.mrzekai.depoakilli.pro

import com.mrzekai.depoakilli.pro.ReviewRules.Moment
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewRulesTest {
    private val day = 24L * 60L * 60L * 1000L

    @Test
    fun `asks after a successful cleanup or an approved video, at most every 90 days`() {
        assertTrue(ReviewRules.mayAsk(Moment.CLEANUP_SUCCEEDED, 100 * day, 0L, paywallOpeningNow = false))
        assertTrue(ReviewRules.mayAsk(Moment.VIDEO_APPROVED, 100 * day, 10 * day, paywallOpeningNow = false))
        assertFalse(ReviewRules.mayAsk(Moment.CLEANUP_SUCCEEDED, 100 * day, 11 * day, paywallOpeningNow = false))
    }

    @Test
    fun `never after a paywall, an error or a cancel`() {
        assertFalse(ReviewRules.mayAsk(Moment.CLEANUP_SUCCEEDED, 100 * day, 0L, paywallOpeningNow = true))
        assertFalse(ReviewRules.mayAsk(Moment.PAYWALL, 100 * day, 0L, paywallOpeningNow = false))
        assertFalse(ReviewRules.mayAsk(Moment.ERROR, 100 * day, 0L, paywallOpeningNow = false))
        assertFalse(ReviewRules.mayAsk(Moment.CANCELLED, 100 * day, 0L, paywallOpeningNow = false))
    }
}
