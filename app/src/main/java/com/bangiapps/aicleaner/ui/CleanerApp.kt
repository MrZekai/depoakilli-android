package com.bangiapps.aicleaner.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwipeLeft
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.ads.LocalAdsVisible
import com.bangiapps.aicleaner.data.CleaningThresholds
import com.bangiapps.aicleaner.model.ScanFocus
import com.bangiapps.aicleaner.model.SuggestionTool
import com.bangiapps.aicleaner.model.ToolSuggestion
import com.bangiapps.aicleaner.model.ageDays
import com.bangiapps.aicleaner.model.rowGroup
import com.bangiapps.aicleaner.rewards.RewardGate
import com.bangiapps.aicleaner.rewards.RewardStore
import com.bangiapps.aicleaner.ui.common.HubTabs
import com.bangiapps.aicleaner.ui.common.SystemBarIcons
import com.bangiapps.aicleaner.ui.motion.enter
import com.bangiapps.aicleaner.ui.rewards.RewardHost
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.PageBg
import com.bangiapps.aicleaner.ui.whatsapp.WhatsAppCleanerDetailScreen

/** Three tabs (T1.10): Clean (the plan), Tools and Trash. Settings live behind the gear icon. */
internal enum class AppTab(@StringRes val titleRes: Int, val icon: ImageVector) {
    HOME(R.string.tab_clean, Icons.Outlined.CleaningServices),
    TOOLS(R.string.tab_tools, Icons.Outlined.Handyman),
    TRASH(R.string.tab_trash, Icons.Outlined.Delete),
}

internal enum class DetailScreen(@StringRes val titleRes: Int) {
    CLEAN_RESULTS(R.string.clean_results_title),
    WHATSAPP(R.string.whatsapp_cleaner_title),
    APP_CACHE(R.string.cache_manager_title),
    APP_MANAGER(R.string.app_manager_title),
    STORAGE_CHANGE(R.string.storage_change_title),
    SETTINGS(R.string.settings_title),
    ACCESS(R.string.security_center_title),
    PRIVACY(R.string.privacy_policy),
    TERMS(R.string.terms_of_service),
    ABOUT(R.string.about_app),
    LICENSES(R.string.open_source_licenses),
    WATCH(R.string.watch_screen_title),

    /** Faz 3A-2 Z5–Z8: shrinking big videos without deleting. */
    VIDEOS(R.string.video_title),
    SIMILAR(R.string.similar_title),
    PLAN(R.string.plan_title),
    FILTERS(R.string.filters_tools),
    LEARNED(R.string.learned_link),
    PROTECTED(R.string.shield_title),
}

internal enum class AccessDisclosure {
    ALL_FILES,
    USAGE_ACCESS,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanerApp(
    viewModel: CleanerViewModel,
    rewards: RewardHost,
    onRequestAllFilesAccess: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onClearAllAppCaches: () -> Unit,
    onOpenAppDetails: (String) -> Unit,
    onPrepareCleanup: (Set<String>?) -> Unit,
    onPrepareStorageCleanup: () -> Unit,
    onPrepareWhatsAppCleanup: ((Boolean) -> Unit) -> Unit,
    onCleanupResultDismissed: () -> Unit,
    onReviewMoment: (com.bangiapps.aicleaner.rewards.ReviewRules.Moment) -> Unit,
    onDeepDuplicateCheck: () -> Unit = {},
    onUninstallApp: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onOpenLanguageSettings: () -> Unit,
    onRateApp: () -> Unit,
    onSendFeedback: () -> Unit,
    onShareApp: () -> Unit,
    /** Faz 3A-1 Storage Watch. */
    watch: com.bangiapps.aicleaner.ui.watch.WatchHost = com.bangiapps.aicleaner.ui.watch.WatchHost(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var detailScreen by rememberSaveable { mutableStateOf<DetailScreen?>(null) }
    var legalReturnScreen by rememberSaveable { mutableStateOf<DetailScreen?>(null) }
    var accessDisclosure by rememberSaveable { mutableStateOf<AccessDisclosure?>(null) }
    // After the user returned from the system screen without granting access,
    // the Clean tab shows one sentence and "Open settings" (T2.1).
    var allFilesAskedOnce by rememberSaveable { mutableStateOf(false) }
    // C2: the result screen's "My pick" line opens the findings list with its confirmation.
    var openSuggestionRequested by rememberSaveable { mutableStateOf(false) }
    /** A review opened by a step or the map on Home: Back goes straight to Home. */
    var openedFromGuide by rememberSaveable { mutableStateOf(false) }
    /** Questions put off on Home, for this scan only: a new scan asks again. */
    var skippedSteps by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var skippedForScan by rememberSaveable { androidx.compose.runtime.mutableLongStateOf(0L) }
    LaunchedEffect(state.planScannedAtElapsed) {
        if (state.planScannedAtElapsed != skippedForScan) {
            skippedForScan = state.planScannedAtElapsed
            skippedSteps = emptyList()
        }
    }
    /** The Apps page opened by the robot's question shows only what it asked about. */
    var appsUnusedOnly by rememberSaveable { mutableStateOf(false) }
    var scrollToAppsRequested by rememberSaveable { mutableStateOf(false) }
    // Faz 3A-2: video candidates (headers only, cached) are looked for after each scan.
    val shrinkApp = androidx.compose.ui.platform.LocalContext.current.applicationContext as? com.bangiapps.aicleaner.CleanerApplication
    val videoFinder = shrinkApp?.videoShrink?.state?.collectAsStateWithLifecycle()?.value
    val videoResult = (videoFinder as? com.bangiapps.aicleaner.video.VideoFinderState.Ready)?.result
    // Once per scan and once per cleanup; every change of the list used to start them again.
    LaunchedEffect(state.planScannedAtElapsed, state.cleanupResult == null, state.hasAllFilesAccess) {
        if (state.hasAllFilesAccess && com.bangiapps.aicleaner.rewards.FeatureSwitches.VIDEO_COMPRESSION_AVAILABLE) shrinkApp?.videoShrink?.refresh()
    }
    // Progress of the quiet work is read only where it is shown; reading it here redrew the whole app with every file.
    val noShield = remember { mutableStateOf(com.bangiapps.aicleaner.shield.ShieldState()) }
    val shieldState = shrinkApp?.shield?.state?.collectAsStateWithLifecycle() ?: noShield
    // Faz 3B-1: similar photos, looked at only while the app is in front (no service).
    val similarState = shrinkApp?.similarPhotos?.state?.collectAsStateWithLifecycle()
    val similarResult by remember(similarState) { derivedStateOf { (similarState?.value as? com.bangiapps.aicleaner.photo.SimilarState.Ready)?.result } }
    LaunchedEffect(state.planScannedAtElapsed, state.summary.scannedFileCount > 0, state.hasAllFilesAccess) {
        if (state.hasAllFilesAccess && com.bangiapps.aicleaner.rewards.FeatureSwitches.SIMILAR_PHOTOS_AVAILABLE &&
            shrinkApp?.similarPhotos?.state?.value is com.bangiapps.aicleaner.photo.SimilarState.Idle && state.summary.scannedFileCount > 0
        ) {
            shrinkApp.similarPhotos.start()
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, shrinkApp) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    shrinkApp?.similarPhotos?.pause()
                    shrinkApp?.shield?.pause()
                }
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    shrinkApp?.similarPhotos?.resume()
                    viewModel.resumeShield()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val now = System.currentTimeMillis()
    val today = RewardStore.today()
    val moreDecisions = { rewards.request(RewardGate.DECISIONS) {} }
    // Faz 3A-1: Z2 before the watch is on; the hibernation note once after it.
    var watchIntroOpen by rememberSaveable { mutableStateOf(false) }
    var hibernationSheet by rememberSaveable { mutableStateOf(false) }
    val watchContext = androidx.compose.ui.platform.LocalContext.current
    fun afterWatchOn() {
        if (watch.hibernationRestricted && !watch.snapshot.hibernationExplained) {
            watch.markHibernationExplained()
            hibernationSheet = true
        }
    }
    val notificationLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { _ -> afterWatchOn() }
    fun turnWatchOn() {
        watch.enable()
        watchIntroOpen = false
        detailScreen = DetailScreen.WATCH
        // Android 13+: asked once, only now; after a "no" it is never asked again.
        val needsAsk = android.os.Build.VERSION.SDK_INT >= 33 &&
            !watch.snapshot.notificationAsked &&
            !com.bangiapps.aicleaner.watch.WatchNotifier.canPost(watchContext)
        if (needsAsk) {
            watch.markNotificationAsked()
            notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            afterWatchOn()
        }
    }
    fun openWatch() {
        if (watch.snapshot.settings.enabled) detailScreen = DetailScreen.WATCH else watchIntroOpen = true
    }
    // Scan data lives in the ViewModel, not saved navigation state. After a
    // process restart the saved results route must not reopen without its data.
    LaunchedEffect(Unit) {
        if (detailScreen == DetailScreen.CLEAN_RESULTS && !state.lastScanCompleted && !state.scanning) {
            detailScreen = null
            openedFromGuide = false
        }
    }
    // Test builds note which page is open and how long the work takes (empty in Play builds).
    val labPage = listOfNotNull(
        detailScreen?.name ?: AppTab.entries[selectedTabIndex].name,
        state.storageReview.type?.name?.takeIf { detailScreen == DetailScreen.CLEAN_RESULTS },
        state.swipeReviewGroup?.name?.takeIf { detailScreen == DetailScreen.CLEAN_RESULTS },
        state.smartCategoryReview?.name?.takeIf { detailScreen == DetailScreen.CLEAN_RESULTS },
        "tarama".takeIf { state.scanning },
        "sonuc".takeIf { state.cleanupResult != null },
    ).joinToString("/")
    LaunchedEffect(labPage) { com.bangiapps.aicleaner.lab.TestLab.screen(labPage) }
    LaunchedEffect(state.scanning) {
        com.bangiapps.aicleaner.lab.TestLab.event(if (state.scanning) "tarama basladi: ${state.scanFocus}" else "tarama yok, bakilan dosya ${state.scanProgressFiles}")
    }
    LaunchedEffect(state.cleanupInProgress) { if (state.cleanupInProgress) com.bangiapps.aicleaner.lab.TestLab.event("temizlik basladi") }
    LaunchedEffect(state.cleanupResult) {
        state.cleanupResult?.let { com.bangiapps.aicleaner.lab.TestLab.event("temizlik bitti: cope ${it.trashedBytes} bayt, silinen ${it.deletedBytes} bayt, basarisiz ${it.failedCount}") }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }
    // One file deleted from its own page: no result page, one line with the way back.
    val oneInTrash = stringResource(R.string.similar_trash_note)
    val oneGone = stringResource(R.string.one_gone)
    val oneChanged = stringResource(R.string.photo_changed_rescan)
    val oneFailed = stringResource(R.string.message_cleanup_failed)
    val oneUndo = stringResource(R.string.result_undo)
    LaunchedEffect(state.trashedOne) {
        val one = state.trashedOne ?: return@LaunchedEffect
        com.bangiapps.aicleaner.lab.TestLab.event("tek dosya: cope ${one.trashedBytes} bayt, silinen ${one.deletedBytes} bayt, basarisiz ${one.failedCount}")
        val undo = one.trashEntryIds.isNotEmpty()
        val answer = snackbarHostState.showSnackbar(
            message = when {
                undo -> oneInTrash
                one.deletedCount > 0 -> oneGone
                one.changedCount > 0 -> oneChanged
                else -> oneFailed
            },
            actionLabel = oneUndo.takeIf { undo },
            duration = androidx.compose.material3.SnackbarDuration.Long,
        )
        if (answer == androidx.compose.material3.SnackbarResult.ActionPerformed) viewModel.undoOne(one)
        viewModel.trashedOneShown()
    }

    fun requestAllFilesWithDisclosure() {
        accessDisclosure = AccessDisclosure.ALL_FILES
    }

    fun requestUsageWithDisclosure() {
        accessDisclosure = AccessDisclosure.USAGE_ACCESS
    }

    fun launchScan(focus: ScanFocus) {
        legalReturnScreen = null
        detailScreen = DetailScreen.CLEAN_RESULTS
        if (!state.hasAllFilesAccess) {
            viewModel.queueScanAfterPermission(focus)
            requestAllFilesWithDisclosure()
        } else {
            viewModel.scan(focus)
        }
    }

    /** Findings list (T5.4). */
    fun openFindings() {
        legalReturnScreen = null
        openedFromGuide = false
        viewModel.showPlan()
        detailScreen = DetailScreen.CLEAN_RESULTS
    }

    /** One kind of files, one by one or as a grid. */
    fun openReview(group: com.bangiapps.aicleaner.model.CleanupGroup, items: List<com.bangiapps.aicleaner.model.CleanableItem>) {
        if (group in com.bangiapps.aicleaner.ui.review.SwipeReviewState.SWIPE_GROUPS) {
            viewModel.openSwipeReview(group)
        } else {
            viewModel.openPlanGroupGrid(group, items)
        }
        detailScreen = DetailScreen.CLEAN_RESULTS
    }

    /** The page behind a step of the robot's order; Back returns to Home, not to the full list. */
    fun openGuideStep(step: com.bangiapps.aicleaner.guide.GuideStep) {
        legalReturnScreen = null
        when (step.kind) {
            com.bangiapps.aicleaner.guide.GuideStep.Kind.SAFE -> Unit
            com.bangiapps.aicleaner.guide.GuideStep.Kind.PICKS -> {
                detailScreen = null
                selectedTabIndex = AppTab.HOME.ordinal
                openSuggestionRequested = true
            }
            com.bangiapps.aicleaner.guide.GuideStep.Kind.SIMILAR -> detailScreen = DetailScreen.SIMILAR
            com.bangiapps.aicleaner.guide.GuideStep.Kind.SHRINK -> detailScreen = DetailScreen.VIDEOS
            com.bangiapps.aicleaner.guide.GuideStep.Kind.APPS -> {
                appsUnusedOnly = true
                detailScreen = DetailScreen.APP_MANAGER
                viewModel.refreshInstalledApps()
            }
            com.bangiapps.aicleaner.guide.GuideStep.Kind.TRASH -> selectedTabIndex = AppTab.TRASH.ordinal
            com.bangiapps.aicleaner.guide.GuideStep.Kind.REVIEW -> {
                val row = state.summary.plan.askRows.firstOrNull { it.group == step.group }
                if (row?.group != null) {
                    viewModel.showPlan()
                    openReview(row.group, row.items)
                    openedFromGuide = true
                }
            }
        }
    }

    /** A block of Home's map opens what it stands for. */
    fun openMapPart(part: MapPart.Key) {
        legalReturnScreen = null
        when (part) {
            MapPart.Key.PHOTOS -> com.bangiapps.aicleaner.model.StorageFileType.IMAGES
            MapPart.Key.VIDEOS -> com.bangiapps.aicleaner.model.StorageFileType.VIDEOS
            MapPart.Key.FILES -> {
                launchScan(ScanFocus.ANALYZE)
                null
            }
            MapPart.Key.APPS -> {
                detailScreen = DetailScreen.APP_MANAGER
                viewModel.refreshInstalledApps()
                null
            }
            MapPart.Key.USED, MapPart.Key.FREE -> null
        }?.let { type ->
            viewModel.openStorageReview(type)
            detailScreen = DetailScreen.CLEAN_RESULTS
            openedFromGuide = true
        }
    }

    /** C4: switches between the two tabs of the Apps or Storage tool. */
    fun openHubTab(hub: HubSpec, index: Int) {
        when (hub.kind) {
            HubKind.APPS -> if (index == 0) {
                detailScreen = DetailScreen.APP_MANAGER
                viewModel.refreshInstalledApps()
            } else {
                detailScreen = DetailScreen.APP_CACHE
                viewModel.refreshAppCaches()
            }
            HubKind.STORAGE -> if (index == 0) {
                if (state.scanFocus == ScanFocus.ANALYZE && (state.lastScanCompleted || state.scanning)) {
                    detailScreen = DetailScreen.CLEAN_RESULTS
                } else {
                    launchScan(ScanFocus.ANALYZE)
                }
            } else {
                detailScreen = DetailScreen.STORAGE_CHANGE
            }
        }
    }

    fun openLegalPage(page: LegalPage) {
        legalReturnScreen = detailScreen
        detailScreen = when (page) {
            LegalPage.PRIVACY -> DetailScreen.PRIVACY
            LegalPage.TERMS -> DetailScreen.TERMS
            LegalPage.ABOUT -> DetailScreen.ABOUT
            LegalPage.LICENSES -> DetailScreen.LICENSES
        }
    }

    fun navigateBackInApp() {
        appsUnusedOnly = false
        val backToHome = openedFromGuide && detailScreen == DetailScreen.CLEAN_RESULTS
        openedFromGuide = false
        if (backToHome) {
            viewModel.closeSwipeReview()
            viewModel.closeSmartCategoryReview()
            viewModel.closeStorageReview()
            detailScreen = null
            return
        }
        when {
            detailScreen == DetailScreen.CLEAN_RESULTS && state.storageReview.type != null -> {
                // Folders and groups open from the findings list (T5.4); going
                // back returns there.
                viewModel.closeStorageReview()
            }
            detailScreen == DetailScreen.CLEAN_RESULTS && state.swipeReviewGroup != null -> {
                viewModel.closeSwipeReview()
            }
            detailScreen == DetailScreen.CLEAN_RESULTS && state.smartCategoryReview != null -> {
                viewModel.closeSmartCategoryReview()
            }
            detailScreen in setOf(DetailScreen.PRIVACY, DetailScreen.TERMS, DetailScreen.ABOUT, DetailScreen.LICENSES) &&
                legalReturnScreen != null -> {
                detailScreen = legalReturnScreen
                legalReturnScreen = null
            }
            detailScreen != null -> {
                detailScreen = null
                legalReturnScreen = null
            }
            selectedTabIndex != AppTab.HOME.ordinal ->
                selectedTabIndex = AppTab.HOME.ordinal
        }
    }

    // Faz 3A-1: a tapped notice opens its screen; anything else starts from there by the user.
    LaunchedEffect(watch.target) {
        when (watch.target) {
            com.bangiapps.aicleaner.watch.WatchNotifier.TARGET_WHATSAPP -> {
                selectedTabIndex = AppTab.HOME.ordinal
                detailScreen = DetailScreen.WHATSAPP
            }
            com.bangiapps.aicleaner.watch.WatchNotifier.TARGET_WATCH -> {
                selectedTabIndex = AppTab.HOME.ordinal
                detailScreen = DetailScreen.WATCH
            }
            // Faz 3A-2: the new-videos notice and the shrinking notification open the video screens.
            com.bangiapps.aicleaner.watch.WatchNotifier.TARGET_SIMILAR -> {
                if (com.bangiapps.aicleaner.rewards.FeatureSwitches.SIMILAR_PHOTOS_AVAILABLE) detailScreen = DetailScreen.SIMILAR
            }
            com.bangiapps.aicleaner.watch.WatchNotifier.TARGET_VIDEOS,
            com.bangiapps.aicleaner.video.VideoCompressionService.TARGET_SHRINK -> {
                selectedTabIndex = AppTab.HOME.ordinal
                detailScreen = DetailScreen.VIDEOS
            }
            // Debug builds only: open a screen directly for store screenshots.
            "debug_plan" -> if (com.bangiapps.aicleaner.BuildConfig.DEBUG) detailScreen = DetailScreen.PLAN
            "debug_filters" -> if (com.bangiapps.aicleaner.BuildConfig.DEBUG) detailScreen = DetailScreen.FILTERS
            "debug_learned" -> if (com.bangiapps.aicleaner.BuildConfig.DEBUG) detailScreen = DetailScreen.LEARNED
            else -> return@LaunchedEffect
        }
        watch.consumeTarget()
    }
    val watchUi = com.bangiapps.aicleaner.ui.watch.WatchUi(
        snapshot = watch.snapshot,
        extrasOpen = rewards.state.watchOpen(now),
        extrasUntilMillis = rewards.state.watchUntil,
        notificationsOn = watch.notificationsOn,
        hibernationRestricted = watch.hibernationRestricted,
        nowMillis = System.currentTimeMillis(),
    )
    val watchActions = com.bangiapps.aicleaner.ui.watch.WatchActions(
        turnOn = { watchIntroOpen = true },
        turnOff = watch.disable,
        setThreshold = { on -> watch.updateSettings { it.copy(thresholdAlerts = on) } },
        setWeekly = { on -> watch.updateSettings { it.copy(weeklySummary = on) } },
        setWhatsApp = { on -> watch.updateSettings { it.copy(whatsAppAlerts = on) } },
        setNewVideos = { on -> watch.updateSettings { it.copy(newVideoAlerts = on) } },
        setNewSimilar = { on -> watch.updateSettings { it.copy(newSimilarAlerts = on) } },
        openExtras = { rewards.request(RewardGate.WATCH) {} },
        openNotificationSettings = { watch.openSystem(com.bangiapps.aicleaner.watch.WatchNotifier.notificationSettingsIntent(watchContext)) },
        openHibernationSettings = { watch.openSystem(com.bangiapps.aicleaner.watch.WatchHibernation.settingsIntent(watchContext)) },
        openAppInfo = { watch.openSystem(com.bangiapps.aicleaner.watch.WatchNotifier.appInfoIntent(watchContext)) },
        lookAtNew = {
            detailScreen = null
            selectedTabIndex = AppTab.HOME.ordinal
            if (!state.hasAllFilesAccess) requestAllFilesWithDisclosure() else viewModel.scan(ScanFocus.SMART)
        },
        openDetails = { detailScreen = DetailScreen.WATCH },
    )

    val hasInAppBackTarget =
        detailScreen != null ||
            state.storageReview.type != null ||
            state.smartCategoryReview != null ||
            selectedTabIndex != AppTab.HOME.ordinal

    BackHandler(enabled = hasInAppBackTarget && !rewards.fullScreenAdActive) {
        navigateBackInApp()
    }

    // Ice pages and white surfaces everywhere: dark system icons.
    SystemBarIcons(
        darkStatusIcons = true,
        darkNavigationIcons = true,
    )

    // Faz 3A-2 Y7: the plan offers shrinking only while there are candidates and the switch is on.
    val videoEntry = videoResult
        ?.takeIf { com.bangiapps.aicleaner.rewards.FeatureSwitches.VIDEO_COMPRESSION_AVAILABLE && it.candidates.isNotEmpty() }
        ?.let { result ->
            com.bangiapps.aicleaner.ui.smart.VideoShrinkEntry(result.totalSavingBytes, result.candidates.size) {
                detailScreen = DetailScreen.VIDEOS
            }
        }
    val similarEntry = similarResult
        ?.takeIf { com.bangiapps.aicleaner.rewards.FeatureSwitches.SIMILAR_PHOTOS_AVAILABLE && it.groups.isNotEmpty() }
        ?.let { result ->
            com.bangiapps.aicleaner.ui.smart.SimilarEntry(result.trashBytes, result.trashCount, result.groups.size) {
                detailScreen = DetailScreen.SIMILAR
            }
        }
    androidx.compose.runtime.CompositionLocalProvider(
        com.bangiapps.aicleaner.ui.smart.LocalVideoShrinkEntry provides videoEntry,
        com.bangiapps.aicleaner.ui.smart.LocalSimilarEntry provides similarEntry,
        com.bangiapps.aicleaner.ui.shield.LocalShieldEntry provides remember(shieldState, state.summary.protectedItems) {
            com.bangiapps.aicleaner.ui.shield.ShieldEntry(shieldState, state.summary.protectedItems) { detailScreen = DetailScreen.PROTECTED }
        },
        com.bangiapps.aicleaner.ui.smart.LocalTrashOne provides remember(viewModel) {
            com.bangiapps.aicleaner.ui.smart.TrashOne(viewModel::trashOne, viewModel::trashOne, viewModel::trashOne)
        },
        LocalAdsVisible provides rewards.adsVisible,
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            val swipeOpen = detailScreen == DetailScreen.CLEAN_RESULTS && state.swipeReviewGroup != null &&
                state.swipeReviewGroup?.let(state.swipeStates::get) != null
            if (detailScreen != DetailScreen.WHATSAPP && !swipeOpen) {
                TopAppBar(
                    title = {
                        val storageReviewTitle = state.storageReview.type?.titleRes
                        val categoryReviewTitle = state.smartCategoryReview?.titleRes
                        val titleRes = when {
                            detailScreen == DetailScreen.CLEAN_RESULTS && storageReviewTitle != null ->
                                storageReviewTitle
                            detailScreen == DetailScreen.CLEAN_RESULTS && categoryReviewTitle != null ->
                                categoryReviewTitle
                            detailScreen == DetailScreen.CLEAN_RESULTS && state.scanFocus == ScanFocus.SMART ->
                                R.string.smart_clean_results_title
                            detailScreen == DetailScreen.CLEAN_RESULTS ->
                                scanFocusTitleRes(state.scanFocus)
                            else -> detailScreen?.titleRes ?: AppTab.entries[selectedTabIndex].titleRes
                        }
                        val folderTitle = state.storageReview.folder?.name
                            ?.takeIf { detailScreen == DetailScreen.CLEAN_RESULTS }
                        // The findings list has only the back arrow (C5): its giant figure is the title.
                        val findingsList = detailScreen == DetailScreen.CLEAN_RESULTS &&
                            state.scanFocus == ScanFocus.SMART &&
                            storageReviewTitle == null &&
                            categoryReviewTitle == null &&
                            folderTitle == null
                        // The tabs use the bar for their own name, so no empty strip stands above them.
                        if (!findingsList) {
                            Text(
                                folderTitle ?: stringResource(if (detailScreen == null && selectedTabIndex == AppTab.HOME.ordinal) R.string.app_name else titleRes),
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        if (detailScreen != null) {
                            IconButton(onClick = ::navigateBackInApp) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = stringResource(R.string.back),
                                )
                            }
                        }
                    },
                    actions = {
                        // C6: a tool's "Refresh" sits at the right of the top bar.
                        if (
                            detailScreen == DetailScreen.CLEAN_RESULTS &&
                            state.scanFocus != ScanFocus.SMART &&
                            state.scanFocus != ScanFocus.DEEP &&
                            state.lastScanCompleted &&
                            !state.scanning &&
                            state.storageReview.type == null &&
                            state.smartCategoryReview == null
                        ) {
                            IconButton(onClick = { viewModel.refreshToolScan() }) {
                                Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.cache_refresh))
                            }
                        }
                        val gridGroup = state.smartCategoryReviewGroup
                        if (
                            detailScreen == DetailScreen.CLEAN_RESULTS &&
                            state.smartCategoryReview != null &&
                            gridGroup != null &&
                            gridGroup in com.bangiapps.aicleaner.ui.review.SwipeReviewState.SWIPE_GROUPS
                        ) {
                            IconButton(onClick = { viewModel.openSwipeReview(gridGroup) }) {
                                Icon(
                                    Icons.Outlined.SwipeLeft,
                                    contentDescription = stringResource(R.string.swipe_review_view),
                                )
                            }
                        }
                        if (detailScreen == null) {
                            IconButton(onClick = { detailScreen = DetailScreen.SETTINGS }) {
                                Icon(
                                    Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.settings_title),
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = PageBg,
                        scrolledContainerColor = PageBg,
                        titleContentColor = Ink,
                        navigationIconContentColor = Ink,
                        actionIconContentColor = Ink,
                    ),
                )
            }
        },
        bottomBar = {
            // Banner on the tabs, the findings list, the analyzer and storage change.
            // App lists carry a list ad instead; settings, legal pages, photo and
            // video work and the one-by-one review carry none.
            val findingsOpen = state.scanFocus == ScanFocus.SMART &&
                state.smartCategoryReview == null &&
                state.storageReview.type == null &&
                state.swipeReviewGroup == null
            val screenAllowsBanner = when (detailScreen) {
                null, DetailScreen.STORAGE_CHANGE -> true
                DetailScreen.CLEAN_RESULTS -> state.hasAllFilesAccess && (findingsOpen || state.scanFocus == ScanFocus.ANALYZE)
                else -> false
            }
            val busy = state.scanning || state.dashboardRefreshing || state.whatsAppScanning || state.cleanupInProgress
            val bannerAllowed = rewards.adsVisible && screenAllowsBanner && !busy && state.hasAllFilesAccess &&
                accessDisclosure == null && !watchIntroOpen && state.cleanupResult == null
            AppBottomBar(
                detailScreenOpen = detailScreen != null,
                bannerAllowed = bannerAllowed,
                // C6: the navigation area continues the card the swipe review stands on.
                cardNavigationArea = detailScreen == DetailScreen.CLEAN_RESULTS &&
                    state.swipeReviewGroup?.let(state.swipeStates::get) != null,
                selectedTabIndex = selectedTabIndex,
                onSelectTab = { selectedTabIndex = it },
            )
        },
    ) { padding ->
        // C4: Apps (apps + app cache) and Storage (analyzer + storage change)
        // are one tool each, with two tabs on top.
        val hub = hubOf(detailScreen, state)
        Column(Modifier.padding(padding)) {
            if (hub != null) {
                HubTabs(
                    titles = hub.titleRes.map { stringResource(it) },
                    selected = hub.selected,
                    onSelect = { index -> openHubTab(hub, index) },
                )
            }
            // Pages where the robot stands bring their parts in one by one; the others slide in whole.
            val plainPage = detailScreen != null && detailScreen !in ROBOT_PAGES
            Box(Modifier.weight(1f).then(if (plainPage) Modifier.enter(0, detailScreen) else Modifier)) {
                when (detailScreen) {
                    DetailScreen.CLEAN_RESULTS -> CleanScreen(
                        state = state,
                        onRequestAllFilesAccess = ::requestAllFilesWithDisclosure,
                        onScan = { viewModel.scan(state.scanFocus) },
                        onToggleItem = viewModel::toggleItem,
                        onToggleCategory = viewModel::toggleCategory,
                        onSetItemsSelected = viewModel::setItemsSelected,
                        onOpenCategoryReview = viewModel::openSmartCategoryReview,
                        onOpenStorageReview = viewModel::openStorageReview,
                        onRequestUsageAccess = ::requestUsageWithDisclosure,
                        onRefreshInstalledApps = viewModel::refreshInstalledApps,
                        onUninstallApp = onUninstallApp,
                        onToggleStorageReviewItem = viewModel::toggleStorageReviewItem,
                        onToggleAllStorageReviewItems = viewModel::toggleAllStorageReviewItems,
                        onClean = onPrepareCleanup,
                        onCleanStorage = onPrepareStorageCleanup,
                        modifier = Modifier,
                        onToggleGroup = viewModel::toggleGroup,
                        onClearAppCaches = onClearAllAppCaches,
                        viewModel = viewModel,
                        onDeepCheck = onDeepDuplicateCheck,
                        onOpenAppInfo = onOpenAppInfo,
                        onCloseSwipe = ::navigateBackInApp,
                        scrollToApps = scrollToAppsRequested,
                        onScrolledToApps = { scrollToAppsRequested = false },
                        onMoreDecisions = moreDecisions,
                    )

                    DetailScreen.WHATSAPP -> WhatsAppCleanerDetailScreen(
                        state = state,
                        onBack = ::navigateBackInApp,
                        onRequestAccess = ::requestAllFilesWithDisclosure,
                        onScan = viewModel::scanWhatsAppLibrary,
                        onToggleItem = viewModel::toggleWhatsAppItem,
                        onToggleCategory = viewModel::toggleWhatsAppCategory,
                        onDeleteSelected = {
                            onPrepareWhatsAppCleanup { _ ->
                                // Keep the WhatsApp tool as the return surface.
                                // The measured result dialog owns the navigation break.
                            }
                        },
                        modifier = Modifier,
                        // C1/C3: the same ToolSuggestion call as the Tools tile.
                        suggested = state.smartSummary()?.plan
                            ?.let { ToolSuggestion.suggestedFor(SuggestionTool.WHATSAPP, it) }
                            .orEmpty(),
                    )

                    DetailScreen.APP_CACHE -> AppCacheManagerScreen(
                        state = state,
                        onRequestUsageAccess = ::requestUsageWithDisclosure,
                        onRefresh = { viewModel.refreshAppCaches(force = true) },
                        onClearAllAppCaches = onClearAllAppCaches,
                        onClearOwnCache = viewModel::clearOwnAppCache,
                        onOpenAppDetails = onOpenAppDetails,
                        modifier = Modifier,
                    )

                    DetailScreen.APP_MANAGER -> AppManagerScreen(
                        state = state,
                        onRequestUsageAccess = ::requestUsageWithDisclosure,
                        onRefresh = viewModel::refreshInstalledApps,
                        onUninstallApp = onUninstallApp,
                        onOpenAppInfo = onOpenAppInfo,
                        unusedOnly = appsUnusedOnly,
                        modifier = Modifier,
                    )

                    DetailScreen.STORAGE_CHANGE -> StorageChangeScreen(
                        report = state.storageChange,
                        refreshing = state.scanning && state.scanFocus == ScanFocus.ANALYZE,
                        progressFiles = state.scanProgressFiles,
                        progressDirectories = state.scanProgressDirectories,
                        onAnalyze = {
                            if (!state.hasAllFilesAccess) {
                                viewModel.queueScanAfterPermission(ScanFocus.ANALYZE)
                                requestAllFilesWithDisclosure()
                            } else {
                                viewModel.scan(ScanFocus.ANALYZE)
                            }
                        },
                        modifier = Modifier,
                    )

                    DetailScreen.SETTINGS -> SettingsDetailScreen(
                        adFreeMinutes = ((rewards.adFreeRemainingMillis + 59_999L) / 60_000L).toInt(),
                        onAdFree = { rewards.request(RewardGate.AD_FREE) {} },
                        adsRemoved = rewards.adsRemoved,
                        onRemoveAds = rewards.openAdFree,
                        onAdPrivacy = rewards.showPrivacyOptions.takeIf { rewards.privacyOptionsRequired },
                        onOpenLanguageSettings = onOpenLanguageSettings,
                        onRateApp = onRateApp,
                        onSendFeedback = onSendFeedback,
                        onShareApp = onShareApp,
                        onOpenPrivacyAccess = { detailScreen = DetailScreen.ACCESS },
                        onOpenLegalPage = ::openLegalPage,
                        modifier = Modifier,
                        keptItemCount = state.keptItemCount,
                        onClearKeptItems = viewModel::clearKeptItems,
                        excludedFolders = state.excludedFolders,
                        onIncludeFolder = viewModel::includeFolder,
                        hasAllFilesAccess = state.hasAllFilesAccess,
                        hasUsageAccess = state.hasUsageAccess,
                        watchOn = watch.snapshot.settings.enabled,
                        onOpenWatch = ::openWatch,
                        onOpenLearned = { detailScreen = DetailScreen.LEARNED },
                    )

                    DetailScreen.ACCESS -> SecurityCenterScreen(
                        state = state,
                        onManageAllFilesAccess = {
                            if (state.hasAllFilesAccess) {
                                onRequestAllFilesAccess()
                            } else {
                                requestAllFilesWithDisclosure()
                            }
                        },
                        onManageUsageAccess = {
                            if (state.hasUsageAccess) {
                                onRequestUsageAccess()
                            } else {
                                requestUsageWithDisclosure()
                            }
                        },
                        onOpenPrivacy = {
                            legalReturnScreen = DetailScreen.ACCESS
                            detailScreen = DetailScreen.PRIVACY
                        },
                        modifier = Modifier,
                    )

                    DetailScreen.WATCH -> com.bangiapps.aicleaner.ui.watch.WatchScreen(
                        ui = watchUi,
                        actions = watchActions,
                        modifier = Modifier,
                    )

                    DetailScreen.VIDEOS -> if (shrinkApp != null) {
                        com.bangiapps.aicleaner.ui.video.VideoShrinkFlow(
                            repo = shrinkApp.videoShrink,
                            actions = com.bangiapps.aicleaner.ui.video.VideoShrinkActions(
                                videoTrialUsed = rewards.state.videoTrialUsed,
                                roundsLeft = rewards.state.videoRounds,
                                freeBytes = { state.storage.availableBytes },
                                onEarnRound = { then -> rewards.request(RewardGate.VIDEO, then) },
                                onRoundUsed = { viewModel.useVideoRound() },
                                onDeleteOriginalsNow = { ids -> viewModel.emptyTrash(ids) },
                                onDone = { navigateBackInApp() },
                                onVideosApproved = {
                                    onReviewMoment(com.bangiapps.aicleaner.rewards.ReviewRules.Moment.VIDEO_APPROVED)
                                },
                            ),
                            modifier = Modifier,
                        )
                    }

                    DetailScreen.SIMILAR -> if (shrinkApp != null) {
                        com.bangiapps.aicleaner.ui.photo.SimilarPhotosFlow(
                            repo = shrinkApp.similarPhotos,
                            actions = com.bangiapps.aicleaner.ui.photo.SimilarActions(
                                allOpen = rewards.state.similarOpen(now),
                                groupsLeft = rewards.state.similarGroupsLeft(now, today),
                                onOpenAll = { then -> rewards.request(RewardGate.SIMILAR, then) },
                                onGroupCleaned = { viewModel.countSimilarGroup() },
                                decisionsLeft = rewards.state.decisionsLeft(today),
                                onMoreDecisions = moreDecisions,
                                onDecision = { kind, delete -> viewModel.countPhotoDecision(kind, delete) },
                                screenshots = state.summary.items
                                    .filter { it.assessment.group == com.bangiapps.aicleaner.model.CleanupGroup.SCREENSHOT }
                                    .takeIf { it.isNotEmpty() }
                                    ?.let { list -> list.size to list.sumOf { it.sizeBytes } },
                                onOpenScreenshots = {
                                    viewModel.openSwipeReview(com.bangiapps.aicleaner.model.CleanupGroup.SCREENSHOT)
                                    detailScreen = DetailScreen.CLEAN_RESULTS
                                },
                            ),
                            modifier = Modifier,
                        )
                    }

                    DetailScreen.PLAN -> if (shrinkApp != null) {
                        val learner by shrinkApp.preferences.state.collectAsStateWithLifecycle()
                        val saved by shrinkApp.personalPlan.state.collectAsStateWithLifecycle()
                        com.bangiapps.aicleaner.ui.plan.PersonalPlanFlow(
                            inputs = com.bangiapps.aicleaner.ui.plan.PlanInputs(
                                candidates = planCandidates(state, videoResult, similarResult),
                                totalBytes = state.storage.totalBytes,
                                availableBytes = state.storage.availableBytes,
                                learner = learner,
                                saved = saved,
                                titleOf = { c -> planStepTitle(c.key) },
                            ),
                            actions = com.bangiapps.aicleaner.ui.plan.PlanActions(
                                onStart = { shrinkApp.personalPlan.save(it) },
                                onClear = { shrinkApp.personalPlan.clear() },
                                onOpenStep = { c ->
                                    when (c.key) {
                                        com.bangiapps.aicleaner.ui.plan.NO_LOSS_KEY -> {
                                            openSuggestionRequested = false
                                            openFindings()
                                        }
                                        com.bangiapps.aicleaner.ui.plan.SHRINK_KEY -> detailScreen = DetailScreen.VIDEOS
                                        com.bangiapps.aicleaner.ui.plan.SIMILAR_KEY -> detailScreen = DetailScreen.SIMILAR
                                        else -> com.bangiapps.aicleaner.model.CleanupGroup.entries.firstOrNull { it.name == c.key }?.let { group ->
                                            val items = state.summary.plan.askRows.firstOrNull { it.group == group }?.items
                                                ?: state.summary.items.filter { it.assessment.group.rowGroup == group }
                                            if (group in com.bangiapps.aicleaner.ui.review.SwipeReviewState.SWIPE_GROUPS) {
                                                viewModel.openSwipeReview(group)
                                            } else {
                                                viewModel.openPlanGroupGrid(group, items)
                                            }
                                            detailScreen = DetailScreen.CLEAN_RESULTS
                                        }
                                    }
                                },
                                onOpenFilters = { detailScreen = DetailScreen.FILTERS },
                                onOpenLearned = { detailScreen = DetailScreen.LEARNED },
                            ),
                            modifier = Modifier,
                        )
                    }

                    DetailScreen.FILTERS -> com.bangiapps.aicleaner.ui.plan.FiltersScreen(
                        count = { filter ->
                            val files = viewModel.filterFiles(filter)
                            com.bangiapps.aicleaner.ui.plan.FilterResult(files.size, files.sumOf { it.sizeBytes })
                        },
                        onShow = { filter, label ->
                            viewModel.openFilterReview(filter, label)
                            detailScreen = DetailScreen.CLEAN_RESULTS
                        },
                        modifier = Modifier,
                    )

                    DetailScreen.LEARNED -> if (shrinkApp != null) {
                        val learner by shrinkApp.preferences.state.collectAsStateWithLifecycle()
                        com.bangiapps.aicleaner.ui.plan.LearnedScreen(
                            learner = learner,
                            titleOf = { key -> planStepTitle(key) },
                            onReset = { shrinkApp.preferences.reset() },
                            modifier = Modifier,
                        )
                    }

                    DetailScreen.PROTECTED -> com.bangiapps.aicleaner.ui.shield.ProtectedScreen(
                        items = state.summary.protectedItems,
                        state = shieldState.value,
                        latinOnlyPhone = shrinkApp?.shield?.nothingFoundCounts() ?: true,
                        onRelease = viewModel::releaseDocument,
                    )

                    DetailScreen.PRIVACY,
                    DetailScreen.TERMS,
                    DetailScreen.LICENSES,
                    DetailScreen.ABOUT -> LegalDetailScreen(
                        page = when (detailScreen) {
                            DetailScreen.PRIVACY -> LegalPage.PRIVACY
                            DetailScreen.TERMS -> LegalPage.TERMS
                            DetailScreen.LICENSES -> LegalPage.LICENSES
                            else -> LegalPage.ABOUT
                        },
                        info = state.deviceInfo,
                        modifier = Modifier,
                    )

                    null -> when (AppTab.entries[selectedTabIndex]) {
                        AppTab.HOME -> {
                            LaunchedEffect(Unit) {
                                viewModel.showPlan()
                                viewModel.onAppOpened()
                            }
                            CleanTab(
                                state = state,
                                onAllowAccess = ::requestAllFilesWithDisclosure,
                                onCancelScan = viewModel::cancelScan,
                                onStartScan = {
                                    if (!state.hasAllFilesAccess) {
                                        requestAllFilesWithDisclosure()
                                    } else {
                                        viewModel.scan(ScanFocus.SMART)
                                    }
                                },
                                onClean = { ids -> onPrepareCleanup(ids) },
                                onToggleItem = viewModel::toggleItem,
                                onOpenFindings = ::openFindings,
                                similar = remember(similarResult) {
                                    similarResult?.takeIf { com.bangiapps.aicleaner.rewards.FeatureSwitches.SIMILAR_PHOTOS_AVAILABLE }
                                        ?.let { com.bangiapps.aicleaner.guide.GuideExtra(it.trashBytes, it.trashCount) }
                                },
                                shrink = remember(videoResult) {
                                    videoResult?.takeIf { com.bangiapps.aicleaner.rewards.FeatureSwitches.VIDEO_COMPRESSION_AVAILABLE }
                                        ?.let { com.bangiapps.aicleaner.guide.GuideExtra(it.totalSavingBytes, it.candidates.size) }
                                },
                                onGuide = ::openGuideStep,
                                skipped = skippedSteps,
                                onSkipped = { skippedSteps = it },
                                onMapPart = ::openMapPart,
                                onCleanPicks = { ids ->
                                    // The app's own pick: bulk = true keeps camera files and look-alikes out (D1).
                                    viewModel.setItemsSelected(ids, true, true)
                                    onPrepareCleanup(ids)
                                },
                                askPicks = openSuggestionRequested,
                                onPicksAsked = { openSuggestionRequested = false },
                                onOpenTrash = { selectedTabIndex = AppTab.TRASH.ordinal },
                                hardActions = HomeHardActions(
                                    onOpenMedia = { launchScan(ScanFocus.MEDIA) },
                                    onOpenApps = {
                                        detailScreen = DetailScreen.APP_MANAGER
                                        viewModel.refreshInstalledApps()
                                    },
                                    onOpenFolder = { folder ->
                                        if (folder != null) {
                                            viewModel.openFolderReview(folder)
                                            detailScreen = DetailScreen.CLEAN_RESULTS
                                        } else {
                                            openFindings()
                                        }
                                    },
                                    onOpenDuplicates = { launchScan(ScanFocus.DUPLICATES) },
                                ),
                                accessDeniedOnce = allFilesAskedOnce,
                                onOpenSettings = onRequestAllFilesAccess,
                                modifier = Modifier,
                                // Faz 3A-1 Z1: the watch line, its week card or the one-time offer.
                                watchLine = if (watch.snapshot.settings.enabled) {
                                    { com.bangiapps.aicleaner.ui.watch.WatchHomeLine(watchUi, onOpen = ::openWatch) }
                                } else {
                                    null
                                },
                                watchCard = when {
                                    watch.snapshot.settings.enabled && watch.snapshot.growth != null -> {
                                        { com.bangiapps.aicleaner.ui.watch.WatchHomeCard(watchUi, watchActions, Modifier.padding(top = 14.dp)) }
                                    }
                                    !watch.snapshot.settings.enabled && !watch.snapshot.promoDone &&
                                        (state.rewards.cleanedOnce || state.trashEntries.isNotEmpty()) -> {
                                        {
                                            com.bangiapps.aicleaner.ui.watch.WatchPromoCard(
                                                onOpen = {
                                                    watch.markPromoDone()
                                                    watchIntroOpen = true
                                                },
                                                onNotNow = watch.markPromoDone,
                                                modifier = Modifier.padding(top = 14.dp),
                                            )
                                        }
                                    }
                                    else -> null
                                },
                            )
                        }

                        AppTab.TOOLS -> DeviceCenterScreen(
                            state = state,
                            onScan = ::launchScan,
                            onRequestAllFilesAccess = ::requestAllFilesWithDisclosure,
                            onOpenWhatsApp = {
                                detailScreen = DetailScreen.WHATSAPP
                                if (state.hasWhatsAppAccess) viewModel.scanWhatsAppLibrary()
                            },
                            onOpenAppManager = {
                                appsUnusedOnly = false
                                detailScreen = DetailScreen.APP_MANAGER
                                viewModel.refreshInstalledApps()
                            },
                            videoSavingBytes = videoResult?.totalSavingBytes,
                            onOpenVideos = { detailScreen = DetailScreen.VIDEOS },
                            onOpenPlan = { detailScreen = DetailScreen.PLAN },
                            onMapPart = ::openMapPart,
                            onOpenFilters = { detailScreen = DetailScreen.FILTERS },
                            similarBytes = similarResult?.trashBytes,
                            onOpenSimilar = {
                                detailScreen = DetailScreen.SIMILAR
                                if (shrinkApp?.similarPhotos?.state?.value is com.bangiapps.aicleaner.photo.SimilarState.Idle) shrinkApp.similarPhotos.start()
                            },
                            modifier = Modifier,
                        )

                        AppTab.TRASH -> TrashScreen(
                            entries = state.trashEntries,
                            onRefresh = viewModel::refreshTrash,
                            onRestore = { ids -> viewModel.restoreTrash(ids) },
                            onDeleteForever = { ids -> viewModel.emptyTrash(ids) },
                            modifier = Modifier,
                        )
                    }
                }
            }
        }
    }

    // Faz 3A-1 Z2: over everything; "Not now" and Back close it.
    if (watchIntroOpen) {
        com.bangiapps.aicleaner.ui.watch.WatchIntroOverlay(
            onTurnOn = ::turnWatchOn,
            onNotNow = { watchIntroOpen = false },
        )
    }
    if (hibernationSheet) {
        com.bangiapps.aicleaner.ui.watch.WatchHibernationSheet(
            onOpenSetting = {
                hibernationSheet = false
                watch.openSystem(com.bangiapps.aicleaner.watch.WatchHibernation.settingsIntent(watchContext))
            },
            onDismiss = { hibernationSheet = false },
        )
    }

    val trashFallback = state.trashFallback
    if (trashFallback != null && state.cleanupResult == null && !state.cleanupInProgress) {
        TrashFallbackDialog(
            fallback = trashFallback,
            bytes = trashFallbackBytes(state, trashFallback),
            onDeletePermanently = viewModel::deleteTrashFallbackPermanently,
            onDismiss = viewModel::dismissTrashFallback,
        )
    }

    accessDisclosure?.let { disclosure ->
        AccessDisclosureDialog(
            disclosure = disclosure,
            onContinue = {
                accessDisclosure = null
                if (disclosure == AccessDisclosure.ALL_FILES) {
                    allFilesAskedOnce = true
                    onRequestAllFilesAccess()
                } else {
                    onRequestUsageAccess()
                }
            },
            onDismiss = { accessDisclosure = null },
        )
    }

    if (!rewards.fullScreenAdActive) {
        state.cleanupResult?.let { result ->
            val dismissResultAndReturn: () -> Unit = {
                openedFromGuide = false
                val returnScreen = detailScreen
                val returnTabIndex = selectedTabIndex

                viewModel.dismissCleanupResult()
                legalReturnScreen = null
                // Done returns to the tool's main screen with refreshed
                // totals, not to the sub-list the cleanup was started from,
                // and never leaves a stale sub-list behind (QA v43 #06).
                viewModel.closeSmartCategoryReview()
                viewModel.closeStorageReview()

                when {
                    result.kind != CleanupResultKind.FILES -> {
                        detailScreen = DetailScreen.APP_CACHE
                    }
                    returnScreen == DetailScreen.WHATSAPP -> {
                        detailScreen = DetailScreen.WHATSAPP
                    }
                    returnScreen == DetailScreen.CLEAN_RESULTS &&
                        returnTabIndex == AppTab.TOOLS.ordinal -> {
                        detailScreen = DetailScreen.CLEAN_RESULTS
                        selectedTabIndex = AppTab.TOOLS.ordinal
                    }
                    else -> {
                        detailScreen = null
                        selectedTabIndex = AppTab.HOME.ordinal
                    }
                }
            }

            CleanupResultDialog(
                result = result,
                onSystemDismiss = {
                    dismissResultAndReturn()
                },
                onUndo = viewModel::undoCleanup,
                onEmptyTrash = { viewModel.emptyTrash(result.trashEntryIds) },
                nextReview = if (result.kind == CleanupResultKind.FILES && state.scanFocus == ScanFocus.SMART) {
                    state.summary.plan.askRows.firstOrNull { it.bytes >= CleaningThresholds.GROUP_MIN_BYTES }
                } else {
                    null
                },
                // C2: once tier 1 is done, "next" is the "My pick" card.
                nextSuggestedBytes = state.planFigures()
                    ?.takeIf {
                        result.kind == CleanupResultKind.FILES &&
                            state.scanFocus == ScanFocus.SMART &&
                            it.showsSuggestion &&
                            it.safeBytes < CleaningThresholds.PLAN_MIN_BYTES
                    }
                    ?.suggestedBytes ?: 0L,
                onAdFree = if (rewards.adsVisible) rewards.openAdFree else null,
                onOpenSuggested = {
                    dismissResultAndReturn()
                    legalReturnScreen = null
                    detailScreen = null
                    selectedTabIndex = AppTab.HOME.ordinal
                    openSuggestionRequested = true
                },
                onReviewNext = {
                    val next = state.summary.plan.askRows.firstOrNull()
                    dismissResultAndReturn()
                    val group = next?.group
                    if (next != null && group != null) {
                        openReview(group, next.items)
                        openedFromGuide = true
                    }
                },
                onDone = {
                    val succeeded =
                        result.operationSucceeded &&
                            (
                                result.deletedCount > 0 ||
                                    result.deletedBytes > 0L ||
                                    result.kind == CleanupResultKind.SYSTEM_CACHE
                                )

                    dismissResultAndReturn()

                    // A review request first; with one on its way no ad follows.
                    onReviewMoment(
                        if (succeeded && result.failedCount == 0) {
                            com.bangiapps.aicleaner.rewards.ReviewRules.Moment.CLEANUP_SUCCEEDED
                        } else {
                            com.bangiapps.aicleaner.rewards.ReviewRules.Moment.ERROR
                        },
                    )
                    if (succeeded) onCleanupResultDismissed()
                },
            )
        }
    }

    }
    }
}

/** Pages that open with the robot. */
private val ROBOT_PAGES = setOf(DetailScreen.CLEAN_RESULTS, DetailScreen.SIMILAR, DetailScreen.VIDEOS)

/** Size of the files that could not go to Trash, for the permanent-delete title. */
private fun trashFallbackBytes(state: CleanerUiState, fallback: TrashFallback): Long {
    val ids = fallback.ids
    return when (fallback.source) {
        TrashFallback.Source.PLAN -> state.summary.items.filter { it.id in ids }.sumOf { it.sizeBytes }
        TrashFallback.Source.WHATSAPP -> state.whatsAppSummary.items.filter { it.id in ids }.sumOf { it.sizeBytes }
        TrashFallback.Source.STORAGE_REVIEW -> state.storageReview.items.filter { it.id in ids }.sumOf { it.file.sizeBytes }
    }
}

/** Tool scans (everything but the Smart and Deep scans) end in a tool result list (B7). */
/** The two-tab tools of C4. */
internal enum class HubKind { APPS, STORAGE }

internal data class HubSpec(val kind: HubKind, val titleRes: List<Int>, val selected: Int)

/** Which two-tab tool (if any) the open detail screen belongs to. */
internal fun hubOf(detailScreen: DetailScreen?, state: CleanerUiState): HubSpec? = when {
    detailScreen == DetailScreen.APP_MANAGER ->
        HubSpec(HubKind.APPS, listOf(R.string.home_hard_apps, R.string.tool_app_cache), 0)
    detailScreen == DetailScreen.APP_CACHE ->
        HubSpec(HubKind.APPS, listOf(R.string.home_hard_apps, R.string.tool_app_cache), 1)
    detailScreen == DetailScreen.CLEAN_RESULTS &&
        state.scanFocus == ScanFocus.ANALYZE &&
        state.storageReview.type == null ->
        HubSpec(HubKind.STORAGE, listOf(R.string.storage_analyzer_title, R.string.storage_change_title), 0)
    detailScreen == DetailScreen.STORAGE_CHANGE ->
        HubSpec(HubKind.STORAGE, listOf(R.string.storage_analyzer_title, R.string.storage_change_title), 1)
    else -> null
}

/**
 * Faz 3C: the measured sources of space for the Personal Plan. Bytes come
 * from the current scans only; nothing here is a guess.
 */
private fun planCandidates(
    state: CleanerUiState,
    videos: com.bangiapps.aicleaner.video.VideoCandidateFinder.Result?,
    similar: com.bangiapps.aicleaner.photo.SimilarFinder.Result?,
): List<com.bangiapps.aicleaner.plan.PlanCandidate> {
    val now = System.currentTimeMillis()
    val plan = state.summary.plan
    val out = mutableListOf<com.bangiapps.aicleaner.plan.PlanCandidate>()
    val auto = plan.autoItems
    if (auto.isNotEmpty()) {
        out += com.bangiapps.aicleaner.plan.PlanCandidate(
            com.bangiapps.aicleaner.ui.plan.NO_LOSS_KEY,
            com.bangiapps.aicleaner.plan.StepKind.NO_LOSS,
            auto.sumOf { it.sizeBytes },
            auto.size,
        )
    }
    if (com.bangiapps.aicleaner.rewards.FeatureSwitches.VIDEO_COMPRESSION_AVAILABLE && videos != null && videos.candidates.isNotEmpty()) {
        out += com.bangiapps.aicleaner.plan.PlanCandidate(
            com.bangiapps.aicleaner.ui.plan.SHRINK_KEY,
            com.bangiapps.aicleaner.plan.StepKind.SHRINK,
            videos.totalSavingBytes,
            videos.candidates.size,
            estimate = true,
        )
    }
    if (com.bangiapps.aicleaner.rewards.FeatureSwitches.SIMILAR_PHOTOS_AVAILABLE && similar != null && similar.groups.isNotEmpty()) {
        out += com.bangiapps.aicleaner.plan.PlanCandidate(
            com.bangiapps.aicleaner.ui.plan.SIMILAR_KEY,
            com.bangiapps.aicleaner.plan.StepKind.SIMILAR,
            similar.trashBytes,
            similar.trashCount,
        )
    }
    // "My pick" and "I'll ask you" rows, one step per kind (each opens its own review).
    plan.review.flatMap { it.items }.groupBy { it.assessment.group.rowGroup }.forEach { (group, items) ->
        out += com.bangiapps.aicleaner.plan.PlanCandidate(
            group.name,
            com.bangiapps.aicleaner.plan.StepKind.ASK,
            items.sumOf { it.sizeBytes },
            items.size,
            ageDays = items.map { it.ageDays(now) }.average().toLong(),
        )
    }
    return out
}

@androidx.compose.runtime.Composable
private fun planStepTitle(key: String): String = when (key) {
    com.bangiapps.aicleaner.ui.plan.NO_LOSS_KEY -> androidx.compose.ui.res.stringResource(R.string.plan_step_no_loss)
    com.bangiapps.aicleaner.ui.plan.SHRINK_KEY -> androidx.compose.ui.res.stringResource(R.string.video_title)
    com.bangiapps.aicleaner.ui.plan.SIMILAR_KEY -> androidx.compose.ui.res.stringResource(R.string.similar_title)
    else -> com.bangiapps.aicleaner.model.CleanupGroup.entries.firstOrNull { it.name == key }
        ?.let { androidx.compose.ui.res.stringResource(it.titleRes) } ?: key
}
