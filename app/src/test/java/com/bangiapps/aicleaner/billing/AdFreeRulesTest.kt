package com.bangiapps.aicleaner.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdFreeRulesTest {
    private val paid = OwnedPurchase(listOf(AdFreeRules.PRODUCT), paid = true, acknowledged = false, token = "t")

    @Test
    fun `only a completed payment removes ads`() {
        assertTrue(AdFreeRules.owned(listOf(paid)))
        assertFalse(AdFreeRules.owned(listOf(paid.copy(paid = false))))
        assertTrue(AdFreeRules.pending(listOf(paid.copy(paid = false))))
        assertFalse(AdFreeRules.owned(emptyList()))
        assertFalse(AdFreeRules.owned(listOf(paid.copy(products = listOf("something_else")))))
    }

    @Test
    fun `a paid purchase is acknowledged once, a pending one never`() {
        assertEquals(listOf(paid), AdFreeRules.toAcknowledge(listOf(paid)))
        assertTrue(AdFreeRules.toAcknowledge(listOf(paid.copy(acknowledged = true), paid.copy(paid = false))).isEmpty())
    }
}
