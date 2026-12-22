package com.bangiapps.aicleaner.ads

import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.bangiapps.aicleaner.BuildConfig
import com.bangiapps.aicleaner.R

@Composable
fun CleanupResultAdSurface(modifier: Modifier = Modifier) {
    val canRequestAds = LocalAdsVisible.current
    if (!canRequestAds) return
    val onAdPresented: () -> Unit = {}

    val context = LocalContext.current
    val nativeAdUnitId = BuildConfig.ADMOB_RESULT_NATIVE_ID
    var nativeAd by remember(nativeAdUnitId) { mutableStateOf<NativeAd?>(null) }
    var nativeFailed by remember(nativeAdUnitId) {
        mutableStateOf(nativeAdUnitId.isBlank())
    }

    DisposableEffect(context, canRequestAds, nativeAdUnitId) {
        if (!canRequestAds || nativeAdUnitId.isBlank()) {
            onDispose {
                nativeAd?.destroy()
                nativeAd = null
            }
        } else {
            val loader = AdLoader.Builder(context, nativeAdUnitId)
                .forNativeAd { loaded ->
                    nativeAd?.destroy()
                    nativeAd = loaded
                    nativeFailed = false
                }
                .withAdListener(
                    object : AdListener() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            nativeFailed = true
                        }
                    },
                )
                .build()

            loader.loadAd(AdRequest.Builder().build())

            onDispose {
                nativeAd?.destroy()
                nativeAd = null
            }
        }
    }

    val loadedNative = nativeAd
    // Reserve the complete slot before loading, including larger accessibility text.
    val slotHeight = (330 + 180 * (LocalDensity.current.fontScale - 1).coerceAtLeast(0f)).dp
    Box(
        modifier = modifier.fillMaxWidth().height(slotHeight),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loadedNative != null -> {
                LaunchedEffect(loadedNative) {
                    onAdPresented()
                }
                NativeResultAd(
                    nativeAd = loadedNative,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            nativeFailed -> {
                ResultMrecAd(
                    canRequestAds = canRequestAds,
                    onAdPresented = onAdPresented,
                )
            }
        }
    }
}

@Composable
private fun NativeResultAd(
    nativeAd: NativeAd,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    AndroidView(
        factory = {
            createNativeAdView(context).also { view ->
                bindNativeAd(view, nativeAd)
            }
        },
        update = { view ->
            bindNativeAd(view, nativeAd)
        },
        modifier = modifier,
    )
}

@Composable
private fun ResultMrecAd(
    canRequestAds: Boolean,
    onAdPresented: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var presented by remember { mutableStateOf(false) }

    val adView = remember(context, BuildConfig.ADMOB_RESULT_MREC_ID) {
        AdView(context).apply {
            adUnitId = BuildConfig.ADMOB_RESULT_MREC_ID
            setAdSize(AdSize.MEDIUM_RECTANGLE)
        }
    }

    DisposableEffect(adView, canRequestAds) {
        if (canRequestAds) {
            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    if (!presented) {
                        presented = true
                        onAdPresented()
                    }
                }
            }
            adView.loadAd(AdRequest.Builder().build())
        }

        onDispose {
            adView.destroy()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(250.dp),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { adView },
            modifier = Modifier
                .width(300.dp)
                .height(250.dp),
        )
    }
}

/**
 * [showBadge]: the "Ad" label inside the card. The result screen draws the
 * label above its ad slot (it may hold the MREC fallback), so it passes false.
 */
internal fun createNativeAdView(context: android.content.Context, showBadge: Boolean = true): NativeAdView {
    val nativeAdView = NativeAdView(context)

    val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 12))
        // Faz 5: black card (24 dp corners) like every other card of the app.
        background = GradientDrawable().apply {
            setColor(AndroidColor.rgb(0x07, 0x09, 0x0C))
            cornerRadius = dp(context, 24).toFloat()
            setStroke(dp(context, 1), AndroidColor.rgb(0x1B, 0x20, 0x26))
        }
    }

    val topRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    val adBadge = TextView(context).apply {
        // The visible "Ad" label (AdLabel ground, Ink text).
        text = context.getString(R.string.ad_label)
        textSize = 12f
        setTextColor(AndroidColor.rgb(0x04, 0x21, 0x0F))
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        setPadding(dp(context, 7), dp(context, 3), dp(context, 7), dp(context, 3))
        background = GradientDrawable().apply {
            setColor(AndroidColor.rgb(0xFF, 0xB2, 0x1A))
            cornerRadius = dp(context, 6).toFloat()
        }
    }

    val advertiser = TextView(context).apply {
        textSize = 12f
        setTextColor(AndroidColor.rgb(0x9A, 0xA3, 0xB2))
        maxLines = 1
        setPadding(if (showBadge) dp(context, 8) else 0, 0, 0, 0)
    }

    if (showBadge) topRow.addView(
        adBadge,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ),
    )
    topRow.addView(
        advertiser,
        LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f,
        ),
    )
    container.addView(
        topRow,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ),
    )

    val media = MediaView(context).apply {
        setBackgroundColor(AndroidColor.rgb(0x1F, 0x2A, 0x22))
    }
    container.addView(
        media,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(context, 150),
        ).apply {
            topMargin = dp(context, 8)
        },
    )

    val headline = TextView(context).apply {
        textSize = 16f
        setTextColor(AndroidColor.rgb(0xF7, 0xF9, 0xFF))
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 2
    }
    container.addView(
        headline,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            topMargin = dp(context, 9)
        },
    )

    val body = TextView(context).apply {
        textSize = 12f
        setTextColor(AndroidColor.rgb(0x9A, 0xA3, 0xB2))
        maxLines = 2
    }
    container.addView(
        body,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            topMargin = dp(context, 4)
        },
    )

    val actionRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    val icon = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
    }

    val callToAction = Button(context).apply {
        isAllCaps = false
        textSize = 13f
        minHeight = 0
        minWidth = 0
        setTextColor(AndroidColor.rgb(0x04, 0x21, 0x0F))
        background = GradientDrawable().apply {
            setColor(AndroidColor.rgb(0x2B, 0xE8, 0x78))
            cornerRadius = dp(context, 22).toFloat()
        }
    }

    actionRow.addView(
        icon,
        LinearLayout.LayoutParams(
            dp(context, 36),
            dp(context, 36),
        ),
    )
    actionRow.addView(
        callToAction,
        LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f,
        ).apply {
            marginStart = dp(context, 10)
        },
    )
    container.addView(
        actionRow,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            topMargin = dp(context, 7)
        },
    )

    nativeAdView.addView(
        container,
        FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ),
    )

    nativeAdView.mediaView = media
    nativeAdView.headlineView = headline
    nativeAdView.bodyView = body
    nativeAdView.advertiserView = advertiser
    nativeAdView.iconView = icon
    nativeAdView.callToActionView = callToAction

    return nativeAdView
}

/**
 * Small list native (Faz 5C, C5): one row about as tall as a list card
 * (≈ 96 dp) — icon, "Ad" label and headline, one line of text, and the call
 * to action. No media view; the large native with media stays on the result
 * screen. Same ad unit.
 */
internal fun createSmallNativeAdView(context: android.content.Context): NativeAdView {
    val nativeAdView = NativeAdView(context)
    val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
        background = GradientDrawable().apply {
            setColor(AndroidColor.rgb(0x07, 0x09, 0x0C))
            cornerRadius = dp(context, 24).toFloat()
            setStroke(dp(context, 1), AndroidColor.rgb(0x1B, 0x20, 0x26))
        }
    }
    val icon = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
    row.addView(icon, LinearLayout.LayoutParams(dp(context, 44), dp(context, 44)))

    val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    val titleRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val adBadge = TextView(context).apply {
        text = context.getString(R.string.ad_label)
        textSize = 12f
        setTextColor(AndroidColor.rgb(0x04, 0x21, 0x0F))
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(context, 6), dp(context, 1), dp(context, 6), dp(context, 1))
        background = GradientDrawable().apply {
            setColor(AndroidColor.rgb(0xFF, 0xB2, 0x1A))
            cornerRadius = dp(context, 6).toFloat()
        }
    }
    titleRow.addView(adBadge, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    val headline = TextView(context).apply {
        textSize = 15f
        setTextColor(AndroidColor.rgb(0xF7, 0xF9, 0xFF))
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
        setPadding(dp(context, 8), 0, 0, 0)
    }
    titleRow.addView(headline, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    texts.addView(titleRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    val body = TextView(context).apply {
        textSize = 12f
        setTextColor(AndroidColor.rgb(0x9A, 0xA3, 0xB2))
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
    }
    texts.addView(
        body,
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(context, 3)
        },
    )
    row.addView(
        texts,
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(context, 10)
            marginEnd = dp(context, 8)
        },
    )
    val callToAction = Button(context).apply {
        isAllCaps = false
        textSize = 13f
        minHeight = 0
        minWidth = 0
        maxLines = 1
        setPadding(dp(context, 14), dp(context, 8), dp(context, 14), dp(context, 8))
        setTextColor(AndroidColor.rgb(0x04, 0x21, 0x0F))
        background = GradientDrawable().apply {
            setColor(AndroidColor.rgb(0x2B, 0xE8, 0x78))
            cornerRadius = dp(context, 22).toFloat()
        }
    }
    row.addView(callToAction, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    nativeAdView.addView(
        row,
        FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
    )
    nativeAdView.headlineView = headline
    nativeAdView.bodyView = body
    nativeAdView.iconView = icon
    nativeAdView.callToActionView = callToAction
    return nativeAdView
}

internal fun bindNativeAd(
    view: NativeAdView,
    nativeAd: NativeAd,
) {
    (view.headlineView as? TextView)?.text = nativeAd.headline

    val bodyView = view.bodyView as? TextView
    bodyView?.text = nativeAd.body.orEmpty()
    bodyView?.visibility = if (nativeAd.body.isNullOrBlank()) View.GONE else View.VISIBLE

    val advertiserView = view.advertiserView as? TextView
    advertiserView?.text = nativeAd.advertiser.orEmpty()
    advertiserView?.visibility =
        if (nativeAd.advertiser.isNullOrBlank()) View.INVISIBLE else View.VISIBLE

    val iconView = view.iconView as? ImageView
    val iconDrawable = nativeAd.icon?.drawable
    iconView?.setImageDrawable(iconDrawable)
    iconView?.visibility = if (iconDrawable == null) View.GONE else View.VISIBLE

    val ctaView = view.callToActionView as? Button
    ctaView?.text = nativeAd.callToAction.orEmpty()
    ctaView?.visibility =
        if (nativeAd.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE

    view.mediaView?.mediaContent = nativeAd.mediaContent
    view.setNativeAd(nativeAd)
}

private fun dp(
    context: android.content.Context,
    value: Int,
): Int = (value * context.resources.displayMetrics.density).toInt()
