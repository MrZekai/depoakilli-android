package com.mrzekai.depoakilli.billing

import com.android.billingclient.api.BillingClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Audit 2.0 items 2, 3, 5 and 7. */
class BillingAuditTest {
    private val day = 24L * 60 * 60 * 1000
    private val checked = 1_000 * day

    // ---- item 3: offline Pro ---------------------------------------------

    @Test
    fun `a subscription keeps Pro for 7 days without Play, then pauses`() {
        assertTrue(OfflineProRules.grants(true, lifetime = false, checked, checked + 7 * day))
        assertFalse(OfflineProRules.paused(true, lifetime = false, checked, checked + 7 * day))
        assertFalse(OfflineProRules.grants(true, lifetime = false, checked, checked + 7 * day + 1))
        assertTrue(OfflineProRules.paused(true, lifetime = false, checked, checked + 7 * day + 1))
    }

    @Test
    fun `lifetime Pro has no offline limit`() {
        assertTrue(OfflineProRules.grants(true, lifetime = true, checked, checked + 400 * day))
        assertFalse(OfflineProRules.paused(true, lifetime = true, checked, checked + 400 * day))
    }

    @Test
    fun `without Pro nothing is granted or paused`() {
        assertFalse(OfflineProRules.grants(false, lifetime = false, checked, checked))
        assertFalse(OfflineProRules.paused(false, lifetime = false, checked, checked + 30 * day))
    }

    @Test
    fun `a fresh answer from Play opens Pro again`() {
        // Paused on day 8; Play answers on day 9 and the check time moves.
        assertTrue(OfflineProRules.paused(true, false, checked, checked + 8 * day))
        assertTrue(OfflineProRules.grants(true, false, checked + 9 * day, checked + 9 * day))
    }

    @Test
    fun `only a bought pro_lifetime counts as lifetime`() {
        val lifetime = OwnedPurchase(listOf(BillingProducts.LIFETIME), OwnedPurchase.State.PURCHASED, true, "a")
        val pendingLifetime = lifetime.copy(state = OwnedPurchase.State.PENDING)
        val yearly = OwnedPurchase(listOf(BillingProducts.SUBSCRIPTION), OwnedPurchase.State.PURCHASED, true, "b")
        assertTrue(OfflineProRules.isLifetime(listOf(yearly, lifetime)))
        assertFalse(OfflineProRules.isLifetime(listOf(yearly, pendingLifetime)))
    }

    // ---- item 2: acknowledgement result ----------------------------------

    @Test
    fun `a failed or unanswered acknowledgement is kept for a retry`() {
        assertEquals(AcknowledgeRules.Outcome.DONE, AcknowledgeRules.outcome(BillingClient.BillingResponseCode.OK))
        assertEquals(AcknowledgeRules.Outcome.DONE, AcknowledgeRules.outcome(BillingClient.BillingResponseCode.ITEM_NOT_OWNED))
        assertEquals(AcknowledgeRules.Outcome.RETRY_LATER, AcknowledgeRules.outcome(null))
        assertEquals(AcknowledgeRules.Outcome.RETRY_LATER, AcknowledgeRules.outcome(BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE))
        assertEquals(AcknowledgeRules.Outcome.RETRY_LATER, AcknowledgeRules.outcome(BillingClient.BillingResponseCode.ERROR))
    }

    // ---- item 5: trial reminder ------------------------------------------

    @Test
    fun `the reminder decides only on a fresh answer and tries at most 3 times`() {
        assertEquals(TrialReminderRules.Step.DECIDE, TrialReminderRules.afterRefresh(true, 0))
        assertEquals(TrialReminderRules.Step.DECIDE, TrialReminderRules.afterRefresh(true, 2))
        assertEquals(TrialReminderRules.Step.RETRY, TrialReminderRules.afterRefresh(false, 0))
        assertEquals(TrialReminderRules.Step.RETRY, TrialReminderRules.afterRefresh(false, 1))
        assertEquals(TrialReminderRules.Step.GIVE_UP, TrialReminderRules.afterRefresh(false, 2))
    }

    // ---- item 7: trial offer phases --------------------------------------

    private fun phase(micros: Long, period: String) = PricingPhaseInfo(micros, if (micros == 0L) "Free" else "$24.99", period)

    private val base = SubscriptionOfferInfo(BillingProducts.PLAN_YEARLY, null, "base", listOf(phase(24_990_000L, "P1Y")))

    private fun trial(vararg phases: PricingPhaseInfo) =
        SubscriptionOfferInfo(BillingProducts.PLAN_YEARLY, BillingProducts.OFFER_TRIAL, "trial", phases.toList())

    @Test
    fun `a normal trial gives its token and its days together`() {
        val yearly = ProOffers.build(listOf(base, trial(phase(0L, "P3D"), phase(24_990_000L, "P1Y"))), null).single()
        assertEquals("trial", yearly.offerToken)
        assertEquals(3, yearly.trialDays)
    }

    @Test
    fun `an unexpected trial shape shows no trial badge and buys the base plan`() {
        val odd = listOf(
            trial(phase(0L, "P1M"), phase(24_990_000L, "P1Y")),
            trial(phase(0L, "P3D"), phase(9_990_000L, "P1Y"), phase(24_990_000L, "P1Y")),
            trial(phase(0L, "P3D"), phase(0L, "P3D"), phase(24_990_000L, "P1Y")),
            trial(phase(0L, "P3D")),
            trial(phase(0L, "P3D"), phase(4_990_000L, "P1M")),
        )
        odd.forEach { offer ->
            val yearly = ProOffers.build(listOf(base, offer), null).single()
            assertNull("trial days for ${offer.phases}", yearly.trialDays)
            assertEquals("base", yearly.offerToken)
            assertEquals("$24.99", yearly.formattedPrice)
        }
    }
}
