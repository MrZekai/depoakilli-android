package com.bangiapps.aicleaner

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bangiapps.aicleaner.ads.AdFrequencyStore
import com.bangiapps.aicleaner.ads.AdPolicy
import com.bangiapps.aicleaner.ads.AppOpenAdController
import com.bangiapps.aicleaner.ads.AppOpenCover
import com.bangiapps.aicleaner.ads.ConsentManager
import com.bangiapps.aicleaner.ads.InterstitialAdController
import com.bangiapps.aicleaner.ads.RewardedAdController
import com.bangiapps.aicleaner.data.DeviceRepository
import com.bangiapps.aicleaner.diagnostics.AppDiagnostics
import com.bangiapps.aicleaner.rewards.ReviewRules
import com.bangiapps.aicleaner.rewards.RewardGate
import com.bangiapps.aicleaner.rewards.RewardStore
import com.bangiapps.aicleaner.ui.CleanerApp
import com.bangiapps.aicleaner.ui.CleanerViewModel
import com.bangiapps.aicleaner.ui.rewards.RewardHost
import com.bangiapps.aicleaner.ui.rewards.RewardSheet
import com.bangiapps.aicleaner.ui.theme.CleanerTheme
import com.bangiapps.aicleaner.ui.watch.WatchHost
import com.bangiapps.aicleaner.video.ShrinkJobs
import com.bangiapps.aicleaner.watch.WatchDemo
import com.bangiapps.aicleaner.watch.WatchHibernation
import com.bangiapps.aicleaner.watch.WatchMeasurer
import com.bangiapps.aicleaner.watch.WatchNotifier
import com.bangiapps.aicleaner.watch.WatchRules
import com.bangiapps.aicleaner.watch.WatchScheduler
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val cleanerViewModel: CleanerViewModel by viewModels()
    private val app get() = application as CleanerApplication
    private val consentManager by lazy { ConsentManager(applicationContext) }
    private val adFrequency by lazy { AdFrequencyStore(applicationContext) }
    private val interstitialAds by lazy { InterstitialAdController(applicationContext, adFrequency) }
    private val rewardedAds by lazy { RewardedAdController(applicationContext) }
    private val appOpenAds by lazy { AppOpenAdController(applicationContext, adFrequency) }

    /** The open reward sheet: what the video opens and what runs once it is there. */
    private data class RewardRequest(val gate: RewardGate, val onGranted: () -> Unit)

    private var rewardRequest by mutableStateOf<RewardRequest?>(null)

    /** The Play review sheet is opening or open: no full-screen ad on top of it. */
    private var reviewPromptInFlight = false
    private val watchStore by lazy { (application as CleanerApplication).watch }

    /** Faz 3A-1: Android's answers that change while the app is away (read on every resume). */
    private val watchSystem = kotlinx.coroutines.flow.MutableStateFlow(Pair(true, false))

    /** The screen a watch notice asked for (consumed once). */
    private val watchTarget = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    private var pendingDeepCacheAfterStorageAccess = false

    private val allFilesAccessLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        cleanerViewModel.refreshDeviceState(force = true)
        if (Environment.isExternalStorageManager()) {
            AppDiagnostics.breadcrumb("permission_granted", mapOf("type" to "all_files"))
            cleanerViewModel.showMessage(R.string.message_all_files_granted)
            cleanerViewModel.resumePendingScanAfterPermission()
            if (pendingDeepCacheAfterStorageAccess) {
                pendingDeepCacheAfterStorageAccess = false
                requestDeepCacheCleanup()
            }
        } else {
            pendingDeepCacheAfterStorageAccess = false
        }
    }

    private val usageAccessLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (DeviceRepository(applicationContext).hasUsageAccess()) {
            AppDiagnostics.breadcrumb("permission_granted", mapOf("type" to "usage_access"))
        }
        cleanerViewModel.refreshDeviceState(force = true)
        cleanerViewModel.refreshAppCaches(force = true)
        cleanerViewModel.refreshInstalledApps()
    }

    private val appDetailsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        cleanerViewModel.onIndividualAppCacheSettingsReturned()
    }

    private val deepCacheLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val approved = result.resultCode == Activity.RESULT_OK
        cleanerViewModel.onDeepCacheCleanupResult(approved)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Faz 5: one theme regardless of the device's light/dark setting.
        // Accent screens use dark status-bar icons; the black bottom menu uses
        // light navigation icons. Screens adjust them with SystemBarIcons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        // Phones stay portrait; tablets, foldables and desktop windows are
        // free to rotate and resize (Play large-screen quality guideline).
        if (resources.configuration.smallestScreenWidthDp < 600) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (savedInstanceState == null) adFrequency.recordLaunch()
        consentManager.gatherConsent(this)
        if (savedInstanceState == null) {
            appOpenAds.onColdStart(
                activity = this,
                adsAllowedNow = consentManager.canRequestAds.value && !noAdsNow(),
                otherFullScreenActive = { app.fullScreenAdActive.value },
            )
        }
        watchTarget.value = intent?.getStringExtra(WatchNotifier.EXTRA_TARGET)
        // Debug builds: demo watch history / notices for QA and screenshots (WatchDemo).
        if (BuildConfig.DEBUG) {
            val demoWatch = intent?.getStringExtra("demo_watch")
            if (demoWatch != null) {
                lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) { WatchDemo.apply(applicationContext, demoWatch) }
            }
        }

        setContent {
            val canRequestAds by consentManager.canRequestAds.collectAsStateWithLifecycle()
            val privacyOptionsRequired by consentManager.privacyOptionsRequired.collectAsStateWithLifecycle()
            val adFreeRemaining by app.adFreeWindow.remainingMillis.collectAsStateWithLifecycle()
            val videoReady by rewardedAds.isReady.collectAsStateWithLifecycle()
            val fullScreenAd by app.fullScreenAdActive.collectAsStateWithLifecycle()
            val appOpenCover by appOpenAds.coverVisible.collectAsStateWithLifecycle()
            val rewardState by app.rewards.state.collectAsStateWithLifecycle()
            val purchase by app.adFreePurchase.state.collectAsStateWithLifecycle()
            var purchaseOpen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            val openPurchase = {
                app.adFreePurchase.loadPrice()
                purchaseOpen = true
            }
            val adFree = purchase.owned || adFreeRemaining > 0L
            LaunchedEffect(canRequestAds, adFree) {
                interstitialAds.setAdsAllowed(canRequestAds && !adFree)
                appOpenAds.setAdsAllowed(canRequestAds && !adFree)
                // Videos the user asks for stay available during the ad-free hour.
                rewardedAds.setAdsAllowed(canRequestAds)
            }
            LaunchedEffect(adFree) {
                while (adFree && !purchase.owned) {
                    delay(30_000L)
                    app.adFreeWindow.refresh()
                }
            }
            val watchSnapshot by watchStore.state.collectAsStateWithLifecycle()
            val system by watchSystem.collectAsStateWithLifecycle()
            val target by watchTarget.collectAsStateWithLifecycle()
            CleanerTheme {
                CleanerApp(
                    viewModel = cleanerViewModel,
                    rewards = RewardHost(
                        state = rewardState.copy(unlocked = purchase.owned),
                        adFreeRemainingMillis = adFreeRemaining,
                        adsVisible = canRequestAds && !adFree && !fullScreenAd && !appOpenCover,
                        fullScreenAdActive = fullScreenAd,
                        privacyOptionsRequired = privacyOptionsRequired,
                        request = { gate, onGranted ->
                            if (app.adFreePurchase.state.value.owned) {
                                // Owners get every extra without a video.
                                if (gate != RewardGate.AD_FREE) storeReward(gate)
                                onGranted()
                            } else {
                                rewardRequest = RewardRequest(gate, onGranted)
                            }
                        },
                        adsRemoved = purchase.owned,
                        openAdFree = openPurchase,
                        showPrivacyOptions = { consentManager.showPrivacyOptions(this@MainActivity) },
                    ),
                    onRequestAllFilesAccess = ::requestAllFilesAccess,
                    onRequestUsageAccess = ::requestUsageAccess,
                    onClearAllAppCaches = ::requestDeepCacheCleanup,
                    onOpenAppDetails = ::openAppCacheSettings,
                    onPrepareCleanup = ::cleanSelected,
                    onPrepareStorageCleanup = ::cleanStorage,
                    onPrepareWhatsAppCleanup = ::cleanWhatsApp,
                    onCleanupResultDismissed = ::onCleanupResultDismissed,
                    onReviewMoment = ::onReviewMoment,
                    onDeepDuplicateCheck = cleanerViewModel::runDeepDuplicateCheck,
                    onUninstallApp = ::uninstallApp,
                    onOpenAppInfo = ::openAppInfo,
                    onOpenLanguageSettings = ::openLanguageSettings,
                    onRateApp = ::rateApp,
                    onSendFeedback = ::sendFeedback,
                    onShareApp = ::shareApp,
                    watch = WatchHost(
                        snapshot = watchSnapshot,
                        notificationsOn = system.first,
                        hibernationRestricted = system.second,
                        target = target,
                        enable = ::enableWatch,
                        disable = ::disableWatch,
                        updateSettings = watchStore::setSettings,
                        markNotificationAsked = { watchStore.update { it.copy(notificationAsked = true) } },
                        markHibernationExplained = { watchStore.update { it.copy(hibernationExplained = true) } },
                        markPromoDone = { watchStore.update { it.copy(promoDone = true) } },
                        consumeTarget = { watchTarget.value = null },
                        openSystem = { runCatching { startActivity(it) } },
                    ),
                )
                rewardRequest?.let { request ->
                    if (!fullScreenAd) {
                        RewardSheet(
                            gate = request.gate,
                            videoReady = videoReady,
                            graceLeft = rewardState.graceLeft(RewardStore.today()),
                            videosLeft = rewardState.videosLeft(RewardStore.today()),
                            onRemoveAds = {
                                rewardRequest = null
                                openPurchase()
                            },
                            onWatch = { showRewardedVideo(request) },
                            onWithoutVideo = {
                                app.rewards.countGrace()
                                storeReward(request.gate)
                                continueWith(request)
                            },
                            onDismiss = { rewardRequest = null },
                        )
                    }
                }
                if (purchaseOpen) {
                    com.bangiapps.aicleaner.ui.rewards.AdFreeSheet(
                        state = purchase,
                        onBuy = { app.adFreePurchase.buy(this@MainActivity) },
                        onRestore = { app.adFreePurchase.refresh(asked = true) },
                        onDismiss = { purchaseOpen = false },
                    )
                }
                if (appOpenCover || fullScreenAd) AppOpenCover()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        cleanerViewModel.refreshDeviceState()
        cleanerViewModel.refreshAppCaches()
        // E1: back from Android's uninstall or app settings, the apps section
        // shows fresh sizes and a removed app's row disappears.
        cleanerViewModel.refreshInstalledAppsIfAllowed()
        interstitialAds.onHostResumed(this)
        rewardedAds.onHostResumed(this)
        app.adFreeWindow.refresh()
        app.adFreePurchase.refresh()
        appOpenAds.onReturnedToForeground(
            activity = this,
            otherFullScreenActive = app.fullScreenAdActive.value,
            blocked = reviewPromptInFlight || rewardRequest != null || ShrinkJobs.state.value.running || noAdsNow(),
        )
        refreshWatch()
    }

    override fun onPause() {
        interstitialAds.onHostPaused(this)
        rewardedAds.onHostPaused(this)
        super.onPause()
    }

    // Every screen the app opens itself (system settings, permission pages,
    // cache dialog, uninstall, share, email, Play review, ads) passes through
    // one of these, so coming back from it never shows an app open ad.
    override fun startActivity(intent: Intent, options: Bundle?) {
        appOpenAds.onAppStartingScreen()
        super.startActivity(intent, options)
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        appOpenAds.onAppStartingScreen()
        super.startActivityForResult(intent, requestCode, options)
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun startIntentSenderForResult(
        intent: android.content.IntentSender,
        requestCode: Int,
        fillInIntent: Intent?,
        flagsMask: Int,
        flagsValues: Int,
        extraFlags: Int,
        options: Bundle?,
    ) {
        appOpenAds.onAppStartingScreen()
        super.startIntentSenderForResult(intent, requestCode, fillInIntent, flagsMask, flagsValues, extraFlags, options)
    }

    /** Home or Recents pressed by the user. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        appOpenAds.onUserLeftApp()
    }

    /** The ad-free hour runs or the ad removal is owned. */
    private fun noAdsNow(): Boolean = app.adFreePurchase.state.value.owned || app.adFreeWindow.isActiveNow()

    private fun storeReward(gate: RewardGate) {
        if (gate == RewardGate.AD_FREE) app.adFreeWindow.grant() else app.rewards.grant(gate)
    }

    /** Closes the sheet and runs what waited for the reward. */
    private fun continueWith(request: RewardRequest) {
        rewardRequest = null
        request.onGranted()
    }

    /**
     * Plays the video the user asked for on the reward sheet. The reward is
     * stored the moment Google reports it as earned (so it survives anything
     * that happens to the ad screen) and acted on when the ad closes; closing the ad early gives nothing and leaves the sheet open.
     */
    private fun showRewardedVideo(request: RewardRequest) {
        var earned = false
        rewardedAds.show(
            activity = this,
            onWillShow = {
                adFrequency.update { AdPolicy.recordFullScreen(it, System.currentTimeMillis()) }
                app.fullScreenAdActive.value = true
            },
            onUserEarnedReward = {
                earned = true
                storeReward(request.gate)
                app.rewards.countVideo()
                adFrequency.update { AdPolicy.recordRewarded(it, System.currentTimeMillis()) }
            },
            onFinished = {
                app.fullScreenAdActive.value = false
                // The minute without other full-screen ads starts when the video ends.
                adFrequency.update { AdPolicy.recordFullScreen(it, System.currentTimeMillis()) }
                if (earned) continueWith(request)
            },
            onUnavailable = {},
        )
    }

    /** "Done" on a finished cleanup's result: the app's only break with a full-screen ad the user did not ask for. */
    private fun showResultInterstitial() {
        if (reviewPromptInFlight || rewardRequest != null || noAdsNow() || !interstitialAds.canShowNow(this)) return
        app.fullScreenAdActive.value = true
        // A short settle time keeps the tap on "Done" from landing on the ad.
        lifecycleScope.launch {
            delay(AD_SETTLE_MILLIS)
            interstitialAds.showAtNaturalBreak(activity = this@MainActivity, onFinished = { app.fullScreenAdActive.value = false })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(WatchNotifier.EXTRA_TARGET)?.let { watchTarget.value = it }
    }

    /**
     * Faz 3A-1: on every return, Android's notification and hibernation answers;
     * with the watch on, one sample too (at most hourly) so data builds up even
     * when the daily job does not run. Measuring only.
     */
    private fun refreshWatch() {
        watchSystem.value = WatchNotifier.canPost(this) to WatchHibernation.isRestricted(this)
        val snapshot = watchStore.state.value
        if (!snapshot.settings.enabled) return
        if (System.currentTimeMillis() - snapshot.lastLookMillis < WATCH_SAMPLE_GAP_MILLIS) return
        lifecycleScope.launch {
            val sample = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                WatchMeasurer(applicationContext).measure()
            }
            watchStore.addSample(sample)
        }
    }

    /** The user turned the watch on: measure now, arm the levels already passed, start the daily job. */
    private fun enableWatch() {
        WatchNotifier.ensureChannels(this)
        lifecycleScope.launch {
            val sample = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                WatchMeasurer(applicationContext).measure()
            }
            watchStore.update {
                it.copy(
                    settings = it.settings.copy(enabled = true),
                    samples = WatchRules.add(it.samples, sample),
                    threshold = WatchRules.initialThreshold(sample.usedPercent),
                )
            }
            WatchScheduler.schedule(applicationContext, restart = true)
        }
        watchStore.setSettings { it.copy(enabled = true) }
    }

    private fun disableWatch() {
        watchStore.disable()
        WatchScheduler.cancel(applicationContext)
    }

    private fun cleanSelected(itemIds: Set<String>? = null) {
        cleanerViewModel.prepareCleanup(itemIds = itemIds) { removedAny ->
            if (removedAny) cleanerViewModel.markCleaned()
        }
    }

    private fun cleanStorage() {
        cleanerViewModel.deleteSelectedStorageReview {
            cleanerViewModel.refreshDeviceState(force = true)
        }
    }

    private fun cleanWhatsApp(onFinished: (Boolean) -> Unit) {
        cleanerViewModel.deleteSelectedWhatsApp { changed ->
            cleanerViewModel.refreshDeviceState(force = true)
            onFinished(changed)
        }
    }

    private fun onCleanupResultDismissed() {
        // The destructive operation and measured result are already complete.
        cleanerViewModel.markCleaned()
        showResultInterstitial()
        adFrequency.recordCleanupCompleted()
        cleanerViewModel.refreshDeviceState(force = true)
    }

    /**
     * Google Play in-app review (Faz 4.1/6): only after a successful cleanup or
     * an approved video copy, at most once every 90 days, never after an error or
     * together with a full-screen ad ([ReviewRules]). Play still decides
     * whether the sheet is actually shown (its own quota).
     */
    private fun onReviewMoment(moment: ReviewRules.Moment) {
        val prefs = getSharedPreferences("review_prompt", MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!ReviewRules.mayAsk(moment, now, prefs.getLong("last_asked", 0L)) || app.fullScreenAdActive.value || rewardRequest != null) return
        reviewPromptInFlight = true
        val manager = ReviewManagerFactory.create(this)
        manager.requestReviewFlow().addOnCompleteListener { request ->
            if (request.isSuccessful && !isFinishing && !isDestroyed) {
                prefs.edit().putLong("last_asked", now).apply()
                appOpenAds.onAppStartingScreen()
                manager.launchReviewFlow(this, request.result).addOnCompleteListener { reviewPromptInFlight = false }
            } else {
                reviewPromptInFlight = false
            }
        }
    }

    private fun requestAllFilesAccess() {
        val appIntent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        if (runCatching { allFilesAccessLauncher.launch(appIntent) }.isFailure) {
            runCatching { allFilesAccessLauncher.launch(fallback) }
                .onFailure { cleanerViewModel.showMessage(R.string.message_screen_unavailable) }
        }
    }

    private fun requestUsageAccess() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
        }
        runCatching { usageAccessLauncher.launch(intent) }
            .onFailure {
                runCatching { usageAccessLauncher.launch(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                    .onFailure { cleanerViewModel.showMessage(R.string.message_screen_unavailable) }
            }
    }

    private fun requestDeepCacheCleanup() {
        if (!Environment.isExternalStorageManager()) {
            pendingDeepCacheAfterStorageAccess = true
            cleanerViewModel.showMessage(R.string.message_all_files_required_for_cache)
            requestAllFilesAccess()
            return
        }
        cleanerViewModel.beginDeepCacheCleanupMeasurement()
        runCatching {
            deepCacheLauncher.launch(Intent(StorageManager.ACTION_CLEAR_APP_CACHE))
        }.onFailure {
            cleanerViewModel.onDeepCacheCleanupResult(false)
            cleanerViewModel.showMessage(R.string.message_screen_unavailable)
        }
    }

    private fun openAppCacheSettings(packageName: String) {
        cleanerViewModel.beginIndividualAppCacheMeasurement(packageName)

        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName"),
        )

        runCatching {
            appDetailsLauncher.launch(intent)
        }.onFailure {
            cleanerViewModel.cancelIndividualAppCacheMeasurement()
            cleanerViewModel.showMessage(R.string.message_screen_unavailable)
        }
    }

    private fun uninstallApp(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
        runCatching { startActivity(intent) }
            .onFailure { cleanerViewModel.showMessage(R.string.message_screen_unavailable) }
    }

    private fun openAppInfo(packageName: String) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName"),
        )
        runCatching { startActivity(intent) }
            .onFailure { cleanerViewModel.showMessage(R.string.message_screen_unavailable) }
    }

    private fun openLanguageSettings() {
        val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            Intent(
                Settings.ACTION_APP_LOCALE_SETTINGS,
                Uri.parse("package:$packageName"),
            )
        } else {
            Intent(Settings.ACTION_LOCALE_SETTINGS)
        }
        runCatching { startActivity(intent) }
            .onFailure { cleanerViewModel.showMessage(R.string.message_screen_unavailable) }
    }

    private fun rateApp() {
        // The listing opens as its own document task that is dropped from
        // history when left. Back then closes it and returns here, instead of
        // landing on the Play Store home page (QA v43 #09).
        val storeFlags = Intent.FLAG_ACTIVITY_NO_HISTORY or
            Intent.FLAG_ACTIVITY_NEW_DOCUMENT or
            Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$PLAY_PACKAGE_NAME"),
        ).apply {
            setPackage(PLAY_STORE_PACKAGE)
            addFlags(storeFlags)
        }
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$PLAY_PACKAGE_NAME"),
        ).apply {
            addFlags(storeFlags)
        }
        startFirstAvailable(marketIntent, webIntent)
    }

    private fun sendFeedback() {
        val supportEmail = BuildConfig.SUPPORT_EMAIL.trim()
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = if (supportEmail.isBlank()) {
                Uri.parse("mailto:")
            } else {
                Uri.fromParts("mailto", supportEmail, null)
            }
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.feedback_subject))
            putExtra(
                Intent.EXTRA_TEXT,
                getString(
                    R.string.feedback_template,
                    android.os.Build.MANUFACTURER,
                    android.os.Build.MODEL,
                    android.os.Build.VERSION.RELEASE,
                ),
            )
        }
        // An app chooser instead of the default mail app, which on a phone
        // without a configured account opened straight into account setup
        // (QA v43 #10). The address itself is shown in the feedback dialog.
        startFirstAvailable(Intent.createChooser(intent, getString(R.string.send_feedback)))
    }

    private fun shareApp() {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                getString(
                    R.string.share_app_message,
                    "https://play.google.com/store/apps/details?id=$PLAY_PACKAGE_NAME",
                ),
            )
        }
        runCatching {
            startActivity(Intent.createChooser(shareIntent, getString(R.string.share_app)))
        }.onFailure {
            cleanerViewModel.showMessage(R.string.message_screen_unavailable)
        }
    }

    private fun startFirstAvailable(vararg intents: Intent) {
        for (intent in intents) {
            if (runCatching { startActivity(intent) }.isSuccess) return
        }
        cleanerViewModel.showMessage(R.string.message_screen_unavailable)
    }

    private companion object {
        const val AD_SETTLE_MILLIS = 350L
        const val WATCH_SAMPLE_GAP_MILLIS = 60L * 60L * 1000L
        const val PLAY_PACKAGE_NAME = "com.bangiapps.aicleaner"
        const val PLAY_STORE_PACKAGE = "com.android.vending"
    }
}
