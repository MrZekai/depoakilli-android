package com.mrzekai.depoakilli.billing

import android.content.Context
import com.android.billingclient.api.BillingClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A purchase as the app needs it; built from Play's Purchase (pure, unit-tested). */
data class OwnedPurchase(
    val products: List<String>,
    val state: State,
    val acknowledged: Boolean,
    val token: String,
    /** Play's isAutoRenewing: true for an active yearly plan, false for a pass or a cancelled plan. */
    val autoRenewing: Boolean = false,
) {
    enum class State { PURCHASED, PENDING, UNSPECIFIED }
}

/** Pure rules behind the Pro entitlement. */
object EntitlementRules {
    /** Pro = an active `pro` subscription or `pro_lifetime`, in the PURCHASED state. PENDING never counts. */
    fun isPro(purchases: List<OwnedPurchase>): Boolean = purchases.any { purchase ->
        purchase.state == OwnedPurchase.State.PURCHASED &&
            purchase.products.any(BillingProducts.PRO_PRODUCTS::contains)
    }

    /** A Pro purchase is still waiting for payment (shown to the user, grants nothing). */
    fun hasPending(purchases: List<OwnedPurchase>): Boolean = purchases.any { purchase ->
        purchase.state == OwnedPurchase.State.PENDING &&
            purchase.products.any(BillingProducts.PRO_PRODUCTS::contains)
    }

    /**
     * What the user owns (Y5). A non-renewing `pro` purchase is a week pass only
     * when this device bought one ([lastBoughtWeekPass]); otherwise it may be a
     * cancelled yearly plan, so it is not named.
     */
    fun ownedPlan(purchases: List<OwnedPurchase>, lastBoughtWeekPass: Boolean): OwnedPlan? {
        val active = purchases.filter { it.state == OwnedPurchase.State.PURCHASED }
        if (active.any { BillingProducts.LIFETIME in it.products }) return OwnedPlan.LIFETIME
        val subscription = active.firstOrNull { BillingProducts.SUBSCRIPTION in it.products } ?: return null
        return when {
            subscription.autoRenewing -> OwnedPlan.YEARLY
            lastBoughtWeekPass -> OwnedPlan.WEEK_PASS
            else -> OwnedPlan.SUBSCRIPTION_NOT_RENEWING
        }
    }

    /** Purchases Play still needs acknowledged (within 3 days, or it refunds them). */
    fun needingAcknowledge(purchases: List<OwnedPurchase>): List<OwnedPurchase> =
        purchases.filter { it.state == OwnedPurchase.State.PURCHASED && !it.acknowledged }
}

/** What to do after Play answers an acknowledgement (audit item 2). Pure; unit-tested. */
object AcknowledgeRules {
    enum class Outcome { DONE, RETRY_LATER }

    /** [responseCode] is null when Play did not answer in time. ITEM_NOT_OWNED: refunded or expired, nothing left to acknowledge. */
    fun outcome(responseCode: Int?): Outcome = when (responseCode) {
        BillingClient.BillingResponseCode.OK,
        BillingClient.BillingResponseCode.ITEM_NOT_OWNED -> Outcome.DONE
        else -> Outcome.RETRY_LATER
    }
}

/**
 * Pro without a fresh answer from Play (audit 2.0, item 3). A subscription or
 * pass keeps working offline for at most [MAX_UNVERIFIED_MILLIS] after Play
 * last confirmed it; then Pro pauses until Play answers again. `pro_lifetime`
 * never expires, so it has no limit. Pure; unit-tested.
 */
object OfflineProRules {
    const val MAX_UNVERIFIED_MILLIS = 7L * 24 * 60 * 60 * 1000

    /** Pro the app grants now. A clock set back (now before the last check) counts as fresh. */
    fun grants(lastKnownPro: Boolean, lifetime: Boolean, lastVerifiedMillis: Long, nowMillis: Long): Boolean =
        lastKnownPro && (lifetime || nowMillis - lastVerifiedMillis <= MAX_UNVERIFIED_MILLIS)

    /** Pro is paused: Play said Pro, but too long ago ("I couldn't verify Pro"). */
    fun paused(lastKnownPro: Boolean, lifetime: Boolean, lastVerifiedMillis: Long, nowMillis: Long): Boolean =
        lastKnownPro && !grants(lastKnownPro, lifetime, lastVerifiedMillis, nowMillis)

    /** The answer is lifetime Pro: a PURCHASED `pro_lifetime`. */
    fun isLifetime(purchases: List<OwnedPurchase>): Boolean = purchases.any {
        it.state == OwnedPurchase.State.PURCHASED && BillingProducts.LIFETIME in it.products
    }
}

/**
 * The Pro entitlement. Play's last answer and its time are kept on the device
 * (excluded from backups) so the app opens correctly offline; without a new
 * answer for 7 days a subscription pauses ([OfflineProRules]). There is no
 * server: ownership is checked on the device only.
 */
class Entitlement(context: Context, private val clock: () -> Long = System::currentTimeMillis) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro.asStateFlow()

    /** Play said Pro, but more than 7 days ago: Pro is paused until Play answers. */
    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()

    init {
        // A value saved before the time was recorded starts its 7 days now.
        if (prefs.contains(KEY_IS_PRO) && !prefs.contains(KEY_VERIFIED_AT)) {
            prefs.edit().putLong(KEY_VERIFIED_AT, clock()).apply()
        }
        recheck()
    }

    /** Applies a complete answer from Play (both product types). */
    fun update(purchases: List<OwnedPurchase>) {
        prefs.edit()
            .putBoolean(KEY_IS_PRO, EntitlementRules.isPro(purchases))
            .putBoolean(KEY_LIFETIME, OfflineProRules.isLifetime(purchases))
            .putLong(KEY_VERIFIED_AT, clock())
            .apply()
        recheck()
    }

    /** Re-applies the 7-day limit (Play could not be asked, or time passed). */
    fun recheck() {
        val known = prefs.getBoolean(KEY_IS_PRO, false)
        val lifetime = prefs.getBoolean(KEY_LIFETIME, false)
        val verifiedAt = prefs.getLong(KEY_VERIFIED_AT, 0L)
        val now = clock()
        _isPro.value = OfflineProRules.grants(known, lifetime, verifiedAt, now)
        _paused.value = OfflineProRules.paused(known, lifetime, verifiedAt, now)
    }

    private companion object {
        const val PREFS = "pro_entitlement"
        const val KEY_IS_PRO = "last_known_is_pro"
        const val KEY_LIFETIME = "last_known_lifetime"
        const val KEY_VERIFIED_AT = "last_verified_at"
    }
}
