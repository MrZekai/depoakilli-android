package com.bangiapps.aicleaner.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bangiapps.aicleaner.BuildConfig
import com.bangiapps.aicleaner.diagnostics.AppDiagnostics
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The app's one banner. It used to be built anew on every page, and a request
 * right after another often came back empty, so the place stayed white. Now the
 * same view moves along with the user; off the screen it is paused.
 */
class BannerHolder(private val context: Context) {
    private var view: AdView? = null
    private var width = 0
    private val main = Handler(Looper.getMainLooper())
    private var shown = false

    fun view(widthDp: Int, size: AdSize): AdView {
        view?.takeIf { width == widthDp }?.let { return it }
        destroy()
        width = widthDp
        return AdView(context).apply {
            adUnitId = BuildConfig.ADMOB_BANNER_ID
            setAdSize(size)
            adListener = object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w("AdDiag", "BANNER/LOAD_FAIL code=${error.code}")
                    retry()
                }
            }
            loadAd(AdRequest.Builder().build())
            view = this
        }
    }

    /** An empty place asks again after a minute, and only while it is on the screen. */
    private fun retry() {
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ if (shown) view?.loadAd(AdRequest.Builder().build()) else retry() }, RETRY_MILLIS)
    }

    fun onShown() {
        shown = true
        view?.resume()
    }

    fun onHidden() {
        shown = false
        view?.pause()
    }

    fun destroy() {
        main.removeCallbacksAndMessages(null)
        view?.destroy()
        view = null
    }

    private companion object {
        const val RETRY_MILLIS = 60_000L
    }
}

@Composable
fun rememberBannerHolder(): BannerHolder {
    val context = LocalContext.current
    val holder = remember(context) { BannerHolder(context) }
    DisposableEffect(holder) { onDispose { holder.destroy() } }
    return holder
}

@Composable
fun BannerAd(
    holder: BannerHolder,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val widthDp = LocalConfiguration.current.screenWidthDp.coerceAtLeast(320)
    val adSize = remember(context, widthDp) {
        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
    }
    Box(
        modifier = modifier.fillMaxWidth().height(adSize.height.dp),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = {
                // The view may still hang in the place it had on the page before.
                holder.view(widthDp, adSize).also { view -> (view.parent as? ViewGroup)?.removeView(view) }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        DisposableEffect(holder, lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> holder.onShown()
                    Lifecycle.Event.ON_PAUSE -> holder.onHidden()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                holder.onHidden()
            }
        }
    }
}

class InterstitialAdController(
    private val context: Context,
    private val frequency: AdFrequencyStore = AdFrequencyStore(context),
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private var interstitial: InterstitialAd? = null
    private var loading = false
    private var loadedAtElapsed = 0L
    private var lastReleasedAt = 0L
    private var adsAllowed = false
    private var isShowing = false

    private var resumedActivity: Activity? = null
    private var hostResumedAtElapsed = 0L
    private var loadGeneration = 0L

    fun setAdsAllowed(allowed: Boolean) {
        adsAllowed = allowed
        if (allowed) {
            scheduleStableLoad("ads-allowed")
        } else if (!allowed) {
            interstitial = null
            loading = false
            loadedAtElapsed = 0L
            loadGeneration++
        }
    }

    fun onHostResumed(activity: Activity) {
        resumedActivity = activity
        hostResumedAtElapsed = SystemClock.elapsedRealtime()
        scheduleStableLoad("host-resumed")
    }

    fun onHostPaused(activity: Activity) {
        if (resumedActivity === activity) {
            resumedActivity = null
            loadGeneration++
        }
    }

    fun load() {
        scheduleStableLoad("explicit")
    }

    private fun scheduleStableLoad(reason: String) {
        val generation = ++loadGeneration
        mainHandler.postDelayed(
            {
                if (generation != loadGeneration || !adsAllowed || isShowing) return@postDelayed
                val host = resumedActivity
                if (host == null || host.isFinishing || host.isDestroyed) return@postDelayed

                val stableFor = SystemClock.elapsedRealtime() - hostResumedAtElapsed
                if (stableFor < HOST_STABLE_DELAY_MILLIS) {
                    scheduleStableLoad(reason)
                    return@postDelayed
                }
                loadNow(reason)
            },
            HOST_STABLE_DELAY_MILLIS,
        )
    }

    private fun loadNow(reason: String) {
        if (!adsAllowed || loading || isShowing || isFresh()) return
        if (System.currentTimeMillis() - lastReleasedAt < MIN_RELOAD_AFTER_RELEASE_MILLIS) return

        interstitial = null
        loadedAtElapsed = 0L
        loading = true
        Log.i(AD_DIAG_TAG, "INTERSTITIAL/LOAD_REQUEST reason=$reason")

        InterstitialAd.load(
            context,
            BuildConfig.ADMOB_INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    loading = false
                    if (!adsAllowed || resumedActivity == null) {
                        interstitial = null
                        loadedAtElapsed = 0L
                        return
                    }
                    interstitial = ad
                    loadedAtElapsed = SystemClock.elapsedRealtime()
                    logAd("LOAD_OK", ad)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading = false
                    interstitial = null
                    loadedAtElapsed = 0L
                    Log.w(
                        AD_DIAG_TAG,
                        "INTERSTITIAL/LOAD_FAIL code=${error.code}",
                    )
                }
            },
        )
    }

    private fun isFresh(): Boolean =
        interstitial != null &&
            loadedAtElapsed > 0L &&
            SystemClock.elapsedRealtime() - loadedAtElapsed < INTERSTITIAL_TTL_MILLIS

    /** True only when a full-screen ad would really be shown now (policy, host and a fresh ad). */
    fun canShowNow(
        activity: Activity,
    ): Boolean {
        val host = resumedActivity
        return adsAllowed &&
            !isShowing &&
            host != null &&
            host === activity &&
            !host.isFinishing &&
            !host.isDestroyed &&
            isFresh() &&
            AdPolicy.canShowInterstitial(frequency.load(), System.currentTimeMillis())
    }

    fun showAtNaturalBreak(
        activity: Activity,
        onWillShow: () -> Unit = {},
        onFinished: () -> Unit = {},
    ) {
        if (!AdPolicy.canShowInterstitial(frequency.load(), System.currentTimeMillis())) {
            Log.i(AD_DIAG_TAG, "INTERSTITIAL/SHOW_SKIP policy")
            onFinished()
            return
        }

        val host = resumedActivity
        if (
            !adsAllowed ||
            isShowing ||
            host == null ||
            host !== activity ||
            host.isFinishing ||
            host.isDestroyed
        ) {
            Log.i(AD_DIAG_TAG, "INTERSTITIAL/SHOW_SKIP host-not-resumed")
            onFinished()
            scheduleStableLoad("show-skip-host")
            return
        }

        val ad = interstitial
        if (ad == null || !isFresh()) {
            interstitial = null
            loadedAtElapsed = 0L
            Log.i(AD_DIAG_TAG, "INTERSTITIAL/SHOW_SKIP no-fresh-ad")
            onFinished()
            scheduleStableLoad("show-skip-no-ad")
            return
        }
        interstitial = null
        loadedAtElapsed = 0L
        isShowing = true
        loadGeneration++

        val completed = AtomicBoolean(false)
        fun finishFlow(reason: String) {
            if (!completed.compareAndSet(false, true)) return
            isShowing = false
            Log.i(AD_DIAG_TAG, "INTERSTITIAL/FLOW_FINISH via=$reason")
            AppDiagnostics.breadcrumb("interstitial_finish", mapOf("via" to reason))
            onFinished()
            // Preload the next one; AdPolicy decides when it may be shown.
            scheduleStableLoad("after-$reason")
        }

        // Let Google AdActivity own its default system UI/insets.
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                loadGeneration++
                frequency.update { AdPolicy.recordInterstitial(it, System.currentTimeMillis()) }
                logAd("SHOWED", ad)
                AppDiagnostics.breadcrumb("interstitial_show")
            }

            override fun onAdImpression() {
                logAd("IMPRESSION", ad)
            }

            override fun onAdDismissedFullScreenContent() {
                logAd("DISMISSED", ad)
                finishFlow("dismissed")
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(
                    AD_DIAG_TAG,
                    "INTERSTITIAL/FAIL_TO_SHOW code=${adError.code}",
                )
                finishFlow("failed-to-show")
            }
        }

        onWillShow()
        logAd("SHOW_REQUEST", ad)
        runCatching { ad.show(host) }
            .onFailure {
                Log.e(AD_DIAG_TAG, "INTERSTITIAL/SHOW_EXCEPTION code=${it.javaClass.simpleName}")
                AppDiagnostics.captureException(it, "interstitial_show_exception")
                finishFlow("show-exception")
            }
    }

    private fun logAd(stage: String, ad: InterstitialAd) {
        val info = ad.responseInfo
        Log.i(
            AD_DIAG_TAG,
            "INTERSTITIAL/$stage responseId=${info?.responseId} " +
                "mediation=${info?.mediationAdapterClassName} " +
                "host=${resumedActivity?.javaClass?.simpleName}",
        )
    }

    fun releaseCachedAd() {
        interstitial = null
        loading = false
        loadedAtElapsed = 0L
        loadGeneration++
        lastReleasedAt = System.currentTimeMillis()
    }

    companion object {
        private const val AD_DIAG_TAG = "AdDiag"
        private const val MIN_RELOAD_AFTER_RELEASE_MILLIS = 60L * 1000L
        private const val HOST_STABLE_DELAY_MILLIS = 1_200L
        private const val INTERSTITIAL_TTL_MILLIS = 50L * 60L * 1000L

    }
}
