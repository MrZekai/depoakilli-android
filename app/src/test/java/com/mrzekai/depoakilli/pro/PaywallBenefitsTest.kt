package com.mrzekai.depoakilli.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class PaywallBenefitsTest {
    @Test
    fun `paywall benefits list only switched-on features, one-tap only without its measured row`() {
        val none = ProGainEstimator.Estimate(emptyList())
        assertEquals(
            listOf(
                ProGainEstimator.Benefit.ONE_TAP_PICK,
                ProGainEstimator.Benefit.UNLIMITED_DECISIONS,
                ProGainEstimator.Benefit.WATCH_ALERTS,
                ProGainEstimator.Benefit.FULL_PLAN,
            ),
            ProGainEstimator.benefits(none),
        )
        val withPick = ProGainEstimator.Estimate(listOf(ProGainEstimator.Row(ProGainEstimator.Kind.ONE_TAP_PICK, 5L, 1, true)))
        assertEquals(
            listOf(ProGainEstimator.Benefit.WATCH_ALERTS),
            ProGainEstimator.benefits(withPick, photoDecisionsAvailable = false, planAvailable = false),
        )
    }
}
