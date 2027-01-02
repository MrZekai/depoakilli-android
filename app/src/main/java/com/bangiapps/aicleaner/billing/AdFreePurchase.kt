package com.bangiapps.aicleaner.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** A purchase reduced to what the app needs. */
data class OwnedPurchase(val products: List<String>, val paid: Boolean, val acknowledged: Boolean, val token: String)

/** Pure rules of the one thing the app sells; unit-tested. */
object AdFreeRules {
    /** One-time product in Play Console. */
    const val PRODUCT = "ad_free_forever"

    private fun ours(purchases: List<OwnedPurchase>) = purchases.filter { PRODUCT in it.products }

    /** Only a completed payment counts. */
    fun owned(purchases: List<OwnedPurchase>): Boolean = ours(purchases).any(OwnedPurchase::paid)

    fun pending(purchases: List<OwnedPurchase>): Boolean = !owned(purchases) && ours(purchases).any { !it.paid }

    /** Play refunds a purchase that is not acknowledged within three days. */
    fun toAcknowledge(purchases: List<OwnedPurchase>): List<OwnedPurchase> = ours(purchases).filter { it.paid && !it.acknowledged }
}

enum class PurchaseNote { NONE, UNAVAILABLE, NOTHING_FOUND }

data class AdFreeState(
    val owned: Boolean = false,
    val pending: Boolean = false,
    /** The price as Play writes it for this user; null until Play answered. */
    val price: String? = null,
    val busy: Boolean = false,
    val note: PurchaseNote = PurchaseNote.NONE,
)

/**
 * "Remove ads for good": one one-time Google Play purchase. No account and no
 * server; Play is asked on every start. Without an answer the last one stays,
 * because the purchase never expires. A refund is seen with the next answer.
 */
class AdFreePurchase(context: Context) : PurchasesUpdatedListener {
    private val prefs = context.applicationContext.getSharedPreferences("ad_free_purchase", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val turn = Mutex()
    private var product: ProductDetails? = null

    private val _state = MutableStateFlow(AdFreeState(owned = prefs.getBoolean(KEY_OWNED, false)))
    val state: StateFlow<AdFreeState> = _state.asStateFlow()

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    /** What the user owns, asked again on every return to the app. [asked]: the user tapped "Restore purchase". */
    fun refresh(asked: Boolean = false) {
        scope.launch {
            turn.withLock {
                val purchases = if (connected()) owned() else null
                when {
                    purchases == null -> if (asked) _state.update { it.copy(note = PurchaseNote.UNAVAILABLE) }
                    else -> {
                        take(purchases)
                        if (asked && !AdFreeRules.owned(purchases)) _state.update { it.copy(note = PurchaseNote.NOTHING_FOUND) }
                    }
                }
            }
        }
    }

    /** The price for the purchase sheet. */
    fun loadPrice() {
        _state.update { it.copy(note = PurchaseNote.NONE) }
        if (product != null) return
        scope.launch {
            _state.update { it.copy(busy = true) }
            product = if (connected()) queryProduct() else null
            val price = product?.oneTimePurchaseOfferDetails?.formattedPrice
            _state.update { it.copy(busy = false, price = price, note = if (price == null) PurchaseNote.UNAVAILABLE else PurchaseNote.NONE) }
        }
    }

    /** Opens Google Play's own sheet. */
    fun buy(activity: Activity) {
        val details = product
        if (details == null || !client.isReady) {
            _state.update { it.copy(note = PurchaseNote.UNAVAILABLE) }
            return
        }
        val line = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build()
        val result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(line)).build())
        handle(result.responseCode)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK) {
            val bought = purchases.orEmpty().map(::reduced)
            scope.launch { turn.withLock { if (bought.isNotEmpty()) take(bought) } }
        } else {
            handle(result.responseCode)
        }
    }

    private fun handle(code: Int) {
        when (code) {
            BillingClient.BillingResponseCode.OK, BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refresh(asked = true)
            else -> _state.update { it.copy(note = PurchaseNote.UNAVAILABLE) }
        }
    }

    private suspend fun take(purchases: List<OwnedPurchase>) {
        val owned = AdFreeRules.owned(purchases)
        prefs.edit().putBoolean(KEY_OWNED, owned).apply()
        _state.update { it.copy(owned = owned, pending = AdFreeRules.pending(purchases), note = PurchaseNote.NONE) }
        // A failed acknowledgement comes up again with the next refresh.
        AdFreeRules.toAcknowledge(purchases).forEach { purchase ->
            withTimeoutOrNull(ANSWER_MILLIS) {
                suspendCancellableCoroutine { continuation ->
                    client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.token).build()) {
                        if (continuation.isActive) continuation.resume(Unit)
                    }
                }
            }
        }
    }

    private suspend fun connected(): Boolean {
        if (client.isReady) return true
        return withTimeoutOrNull(ANSWER_MILLIS) {
            suspendCancellableCoroutine { continuation ->
                client.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        if (continuation.isActive) continuation.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
                    }

                    override fun onBillingServiceDisconnected() = Unit
                })
            }
        } ?: false
    }

    /** Null when Play did not give a full answer. */
    private suspend fun owned(): List<OwnedPurchase>? = withTimeoutOrNull(ANSWER_MILLIS) {
        suspendCancellableCoroutine { continuation ->
            val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
            client.queryPurchasesAsync(params) { result, purchases ->
                if (continuation.isActive) {
                    continuation.resume(purchases.map(::reduced).takeIf { result.responseCode == BillingClient.BillingResponseCode.OK })
                }
            }
        }
    }

    private suspend fun queryProduct(): ProductDetails? = withTimeoutOrNull(ANSWER_MILLIS) {
        suspendCancellableCoroutine { continuation ->
            val wanted = QueryProductDetailsParams.Product.newBuilder()
                .setProductId(AdFreeRules.PRODUCT)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
            client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(wanted)).build()) { result, details ->
                if (continuation.isActive) {
                    continuation.resume(
                        details.productDetailsList.firstOrNull().takeIf { result.responseCode == BillingClient.BillingResponseCode.OK },
                    )
                }
            }
        }
    }

    private fun reduced(purchase: Purchase) = OwnedPurchase(
        products = purchase.products,
        paid = purchase.purchaseState == Purchase.PurchaseState.PURCHASED,
        acknowledged = purchase.isAcknowledged,
        token = purchase.purchaseToken,
    )

    private companion object {
        const val KEY_OWNED = "owned"
        const val ANSWER_MILLIS = 10_000L
    }
}
