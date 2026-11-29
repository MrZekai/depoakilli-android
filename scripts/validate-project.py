#!/usr/bin/env python3
from __future__ import annotations

import hashlib
import pathlib
import re
import struct
import sys
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[1]
errors: list[str] = []


# T3.4: large UI files were split into packages. A check written against the
# old file reads every file that now holds its code, so no check is lost.
J = "app/src/main/java/com/mrzekai/depoakilli/"
SPLIT_SOURCES = {
    J + "ui/WhatsAppCleanerScreen.kt": [J + "ui/whatsapp/"],
    J + "ui/PremiumCleanerToolScreen.kt": [J + "ui/tools/"],
    J + "ui/AppCacheManagerScreen.kt": [J + "ui/AppCacheComponents.kt"],
    J + "ui/DeviceCenterScreen.kt": [J + "ui/SettingsScreen.kt", J + "ui/AppManagerScreen.kt"],
    J + "ui/CleanerApp.kt": [J + "ui/AppBottomBar.kt", J + "ui/CleanScreenRouter.kt", J + "ui/AppDialogs.kt"],
    J + "ui/SmartCleanResultsScreen.kt": [
        J + "ui/smart/SmartScanStates.kt",
        J + "ui/smart/UnusedAppsSection.kt",
        J + "ui/smart/CategoryDetailPage.kt",
        J + "ui/smart/StorageDetailPage.kt",
        J + "ui/smart/SmartFilePreview.kt",
    ],
    J + "data/DeviceRepository.kt": [
        J + "data/StorageIndexer.kt",
        J + "data/SharedStorageRemover.kt",
        J + "data/ScanFocusRules.kt",
        J + "data/StorageTypeStats.kt",
        J + "data/AppStatsSource.kt",
        J + "data/DeviceInfoSource.kt",
    ],
    J + "ui/CleanerViewModel.kt": [
        J + "ui/CleanerUiState.kt",
        J + "ui/CleanerViewModelCore.kt",
        J + "ui/CleanerTrashLayer.kt",
        J + "ui/CleanerDeviceLayer.kt",
        J + "ui/CleanerAppCacheLayer.kt",
        J + "ui/CleanerScanLayer.kt",
        J + "ui/CleanerWhatsAppLayer.kt",
        J + "ui/CleanerStorageReviewLayer.kt",
        J + "ui/CleanerStateReducers.kt",
    ],
}


def split_files(relative: str) -> list[pathlib.Path]:
    files: list[pathlib.Path] = []
    for part in SPLIT_SOURCES.get(relative, []):
        target = ROOT / part
        files += sorted(target.rglob("*.kt")) if target.is_dir() else [target]
    if (ROOT / relative).is_file():
        files.insert(0, ROOT / relative)
    return files


def require(relative: str) -> pathlib.Path:
    path = ROOT / relative
    if not path.is_file() and not (relative in SPLIT_SOURCES and split_files(relative)):
        errors.append(f"missing required file: {relative}")
    return path


def read(relative: str) -> str:
    if relative in SPLIT_SOURCES:
        files = split_files(relative)
        if not files:
            errors.append(f"missing required file: {relative}")
        return "\n".join(f.read_text(encoding="utf-8") for f in files)
    path = require(relative)
    if not path.is_file():
        return ""
    return path.read_text(encoding="utf-8")


# ------------------------------------------------------------------
# Required project surface for the v41 Play closed-test candidate.
# Deliberately excludes MemoryOptimizationResultDialog.kt.
# ------------------------------------------------------------------
required = [
    "settings.gradle.kts",
    "build.gradle.kts",
    "gradle/libs.versions.toml",
    "gradlew",
    "gradle/wrapper/gradle-wrapper.jar",
    "gradle/wrapper/gradle-wrapper.properties",
    "app/build.gradle.kts",
    "app/src/main/AndroidManifest.xml",
    "app/src/main/java/com/mrzekai/depoakilli/MainActivity.kt",
    "app/src/main/java/com/mrzekai/depoakilli/DepoAkilliApplication.kt",
    "app/src/main/java/com/mrzekai/depoakilli/diagnostics/AppDiagnostics.kt",
    "app/src/main/java/com/mrzekai/depoakilli/billing/BillingRepository.kt",
    "app/src/main/java/com/mrzekai/depoakilli/billing/BillingProducts.kt",
    "app/src/main/java/com/mrzekai/depoakilli/billing/Entitlement.kt",
    "app/src/main/java/com/mrzekai/depoakilli/billing/ProOffers.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/pro/PaywallScreen.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/pro/ProStatusScreens.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/pro/DailyLimitSheet.kt",
    "app/src/main/java/com/mrzekai/depoakilli/pro/ProGainEstimator.kt",
    "app/src/main/java/com/mrzekai/depoakilli/pro/FreeTier.kt",
    "app/src/main/java/com/mrzekai/depoakilli/pro/FreeTierStore.kt",
    "app/src/main/java/com/mrzekai/depoakilli/billing/BillingConnect.kt",
    "app/src/main/java/com/mrzekai/depoakilli/video/VideoRules.kt",
    "app/src/main/java/com/mrzekai/depoakilli/photo/SimilarRules.kt",
    "app/src/main/java/com/mrzekai/depoakilli/photo/SimilarFinder.kt",
    "app/src/main/java/com/mrzekai/depoakilli/photo/PhotoEmbedder.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/photo/SimilarScreens.kt",
    "app/src/test/java/com/mrzekai/depoakilli/photo/SimilarRulesTest.kt",
    "app/src/main/java/com/mrzekai/depoakilli/video/VideoCompressor.kt",
    "app/src/main/java/com/mrzekai/depoakilli/video/VideoCompressionService.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/video/VideoShrinkScreens.kt",
    "app/src/test/java/com/mrzekai/depoakilli/video/VideoRulesTest.kt",
    "app/src/main/java/com/mrzekai/depoakilli/watch/WatchRules.kt",
    "app/src/main/java/com/mrzekai/depoakilli/watch/WatchStore.kt",
    "app/src/main/java/com/mrzekai/depoakilli/watch/WatchMeasurer.kt",
    "app/src/main/java/com/mrzekai/depoakilli/watch/WatchNotifier.kt",
    "app/src/main/java/com/mrzekai/depoakilli/watch/WatchWorker.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/watch/WatchScreens.kt",
    "app/src/test/java/com/mrzekai/depoakilli/watch/WatchRulesTest.kt",
    "app/src/main/java/com/mrzekai/depoakilli/data/AiCleaningEngine.kt",
    "app/src/main/java/com/mrzekai/depoakilli/data/StoragePathRules.kt",
    "app/src/main/java/com/mrzekai/depoakilli/data/DeviceRepository.kt",
    "app/src/main/java/com/mrzekai/depoakilli/model/CleanModels.kt",
    "app/src/main/java/com/mrzekai/depoakilli/data/DuplicatePolicy.kt",
    "app/src/main/java/com/mrzekai/depoakilli/data/WhatsAppMediaClassifier.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/CleanerApp.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/CleanerViewModel.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/CleanupResultDialog.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/DashboardSnapshotStore.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/CleanupHistoryStore.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/StorageChangeStore.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/StorageChangeScreen.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/StorageAnalyzerScreen.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/SecurityCenterScreen.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/HomeVisualTokens.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/DeviceCenterScreen.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/AppCacheManagerScreen.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/PremiumCleanerToolScreen.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/SmartCleanResultsScreen.kt",
    "app/src/main/java/com/mrzekai/depoakilli/ui/WhatsAppCleanerScreen.kt",
    "app/src/main/res/values/strings.xml",
    "app/src/main/res/values-tr/strings.xml",
    "app/src/main/res/xml/locales_config.xml",
    ".github/workflows/android-ci.yml",
    ".github/workflows/closed-test-build.yml",
    ".github/workflows/release-aab.yml",
    "scripts/verify-closed-test-binaries.sh",
    "scripts/verify-release-aab.sh",
    "scripts/verify-qa-apk.sh",
    "scripts/verify-qa-signing.sh",
    "PLAY_RELEASE_CHECKLIST.md",
    "PRIVACY_POLICY_EN.md",
    "PRIVACY_POLICY_TR.md",
    "TERMS_OF_SERVICE_EN.md",
    "TERMS_OF_SERVICE_TR.md",
    "keystore/depoakilli-ci-qa.jks",
]
for relative in required:
    require(relative)

# XML must remain structurally valid across checked-in Android source/resource
# sets. Never parse generated build/intermediate XML: lint/AGP outputs are not
# project source and may use internal encodings/schema content not intended for
# ElementTree validation.
for xml_file in (ROOT / "app/src").rglob("*.xml"):
    try:
        ET.parse(xml_file)
    except ET.ParseError as exc:
        errors.append(f"invalid XML {xml_file.relative_to(ROOT)}: {exc}")

# ------------------------------------------------------------------
# Manifest / Android platform contract.
# ------------------------------------------------------------------
manifest = read("app/src/main/AndroidManifest.xml")
for expected in (
    "android.permission.MANAGE_EXTERNAL_STORAGE",
    "android.permission.PACKAGE_USAGE_STATS",
    'android:localeConfig="@xml/locales_config"',
    "<queries>",
    "android.intent.category.LAUNCHER",
):
    if expected not in manifest:
        errors.append(f"missing manifest invariant: {expected}")
if manifest.count('android:enableOnBackInvokedCallback="true"') != 1:
    errors.append("MainActivity must be the only activity explicitly opting into predictive back")
for forbidden in (
    "QUERY_ALL_PACKAGES",
    "BIND_ACCESSIBILITY_SERVICE",
    "KILL_BACKGROUND_PROCESSES",
    "WRITE_EXTERNAL_STORAGE",
    # 2.0: no ad SDK — no AdMob application id, no advertising id.
    "com.google.android.gms.ads",
    "ADMOB_APP_ID",
    "AD_ID",
    "ACCESS_NETWORK_STATE",
):
    if forbidden in manifest:
        errors.append(f"forbidden manifest capability present: {forbidden}")

# ------------------------------------------------------------------
# Build contract (2.0: Google Play Billing, no ad SDK).
# ------------------------------------------------------------------
build_file = read("app/build.gradle.kts")
# T3.6: version constants come from Gradle, not from this script.
_version_code = re.search(r"versionCode = (\d+)", build_file)
_version_name = re.search(r'versionName = "([^"]+)"', build_file)
if not _version_code or not _version_name:
    errors.append("versionCode/versionName missing in app/build.gradle.kts")
VERSION_CODE = _version_code.group(1) if _version_code else "?"
VERSION_NAME = _version_name.group(1) if _version_name else "?"
for expected in (
    'applicationId = "com.mrzekai.depoakilli"',
    "minSdk = 30",
    "targetSdk = 36",
    "compileSdk = 36",
    f"versionCode = {VERSION_CODE}",
    f'versionName = "{VERSION_NAME}"',
    "validateRelease",
    'tasks.matching { it.name == "preReleaseBuild" }',
    'applicationIdSuffix = ".qa"',
    "implementation(libs.android.billing.ktx)",
    'providers.environmentVariable("SUPPORT_EMAIL")',
    '"SUPPORT_EMAIL"',
    'create("closedTest") {',
    "validateClosedTestConfiguration",
    'tasks.matching { it.name == "preClosedTestBuild" }',
):
    if expected not in build_file:
        errors.append(f"missing build invariant: {expected}")
# 2.0: the ad SDK, consent SDK and every AdMob id are gone from the build.
for forbidden in (
    "ca-app-pub-",
    "ADMOB_",
    "play.services.ads",
    "google.ump",
    "validateReleaseAds",
):
    if forbidden in build_file:
        errors.append(f"ad SDK leftover in app/build.gradle.kts: {forbidden}")
catalog = read("gradle/libs.versions.toml")
for forbidden in ("play-services-ads", "user-messaging-platform"):
    if forbidden in catalog:
        errors.append(f"ad SDK leftover in gradle/libs.versions.toml: {forbidden}")
if 'com.android.billingclient:billing-ktx' not in catalog:
    errors.append("Google Play Billing (billing-ktx) must be in the version catalog")

# ------------------------------------------------------------------
# Core storage-manager engine remains real.
# ------------------------------------------------------------------
repository = read("app/src/main/java/com/mrzekai/depoakilli/data/DeviceRepository.kt")
for expected in (
    "Environment.isExternalStorageManager()",
    "indexSharedStorage",
    "indexWhatsAppFiles",
    "MAX_INDEXED_FILES = 200_000",
    "MAX_WHATSAPP_FILES = 100_000",
    "scanStorageReview",
    "deleteStorageReviewItems",
    "deleteWhatsAppItems",
    "MAX_STORAGE_REVIEW_ITEMS = 50_000",
    "smartMediaTypeStats",
    "isWhatsAppSharedMedia",
):
    if expected not in repository:
        errors.append(f"missing storage engine invariant: {expected}")
duplicate_finder = read("app/src/main/java/com/mrzekai/depoakilli/data/DuplicateFinder.kt")
for expected in ("sampleFingerprint", "fingerprint(file", "ensureActive()"):
    if expected not in duplicate_finder:
        errors.append(f"missing duplicate finder invariant: {expected}")
for forbidden in (
    "MAX_HASH_BYTES",
    "MAX_DUPLICATE_GROUP",
    "MAX_HASH_GROUPS",
    "KEY_WHATSAPP_TREE_URI",
    "DocumentsContract",
    "APP_CACHE_URI",
    "distinctBy(File::absolutePath)",
):
    if forbidden in repository:
        errors.append(f"forbidden/legacy storage implementation remains: {forbidden}")

# ------------------------------------------------------------------
# Result-first cleanup (2.0: no ad follows a cleanup).
# The old interstitial handoff and its ad-gated variants stay forbidden;
# destructive work never waits on anything but its own result.
# ------------------------------------------------------------------
main_activity = read("app/src/main/java/com/mrzekai/depoakilli/MainActivity.kt")
for expected in (
    "ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION",
    "StorageManager.ACTION_CLEAR_APP_CACHE",
    "Settings.ACTION_USAGE_ACCESS_SETTINGS",
    "onCleanupResultDismissed",
    "onCleanupResultDismissed = ::onCleanupResultDismissed",
    "onPrepareCleanup = ::cleanSelected",
    "onPrepareStorageCleanup = ::cleanStorage",
    "onPrepareWhatsAppCleanup = ::cleanWhatsApp",
    "BuildConfig.SUPPORT_EMAIL.trim()",
    'Uri.fromParts("mailto", supportEmail, null)',
):
    if expected not in main_activity:
        errors.append(f"missing v0.5.17 activity flow: {expected}")

for forbidden in (
    "optimizeMemoryThenShowInterstitial",
    "cleanSelectedThenShowInterstitial",
    "cleanStorageThenShowInterstitial",
    "cleanWhatsAppThenShowInterstitial",
    "onOptimizeMemory",
    "cleanerViewModel.optimizeMemory",
):
    if forbidden in main_activity:
        errors.append(f"obsolete RAM/ad-gating flow remains in MainActivity: {forbidden}")

# 2.0: no interstitial or any other ad after a cleanup; closing the result
# only refreshes the measured storage state.
result_handoff = (
    "private fun onCleanupResultDismissed() {",
    "cleanerViewModel.refreshDeviceState(force = true)",
)
if not all(token in main_activity for token in result_handoff):
    errors.append("cleanup-result dismissal must refresh the measured storage state")
for forbidden in (
    "showPostTaskInterstitial",
    "Interstitial",
    "appOpenAds",
    "rewardedAds",
    "ConsentManager",
    "consentManager",
    "AdFree",
):
    if forbidden in main_activity:
        errors.append(f"ad flow leftover in MainActivity: {forbidden}")
# Billing (2.0 Faz 1): purchases are re-read on every resume and Play's own
# subscription page is used for "Manage subscription".
for expected in (
    "billing.refreshPurchases()",
    "billing.refreshPurchases(userRequested = true)",
    "BillingProducts.MANAGE_SUBSCRIPTIONS_URL",
    "billing.launchPurchase(this, plan)",
):
    if expected not in main_activity:
        errors.append(f"missing billing activity flow: {expected}")
if "setContent {" in main_activity and "import androidx.activity.compose.setContent" not in main_activity:
    errors.append("MainActivity uses setContent without the required Compose import")

diagnostics = read("app/src/main/java/com/mrzekai/depoakilli/diagnostics/AppDiagnostics.kt")
for expected in (
    "Local-only diagnostic logging",
    # Audit 2.0 v64 item 7 (was: Log.e(..., throwable)): an error code, no stack trace.
    'val code = "code=" + throwable.javaClass.simpleName',
):
    if expected not in diagnostics:
        errors.append(f"missing local-only diagnostics invariant: {expected}")

# ------------------------------------------------------------------
# 2.0: no ad SDK anywhere in the app (CODEX_TASK_ABONELIK_2.0 Faz 1.1).
# The ads package is deleted and no source imports Google Mobile Ads or UMP.
# ------------------------------------------------------------------
if (ROOT / "app/src/main/java/com/mrzekai/depoakilli/ads").exists():
    errors.append("the ads package must stay deleted (2.0 has no ad SDK)")
for source in (ROOT / "app/src").rglob("*.kt"):
    text = source.read_text(encoding="utf-8")
    for forbidden in (
        "com.google.android.gms.ads",
        "com.google.android.ump",
        "com.mrzekai.depoakilli.ads",
        "canRequestAds",
        "ListNativeAdCard",
        "BannerAd(",
    ):
        if forbidden in text:
            errors.append(f"ad SDK leftover in {source.relative_to(ROOT)}: {forbidden}")

application = read("app/src/main/java/com/mrzekai/depoakilli/DepoAkilliApplication.kt")
for expected in (
    "ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN",
    "BillingRepository(this)",
):
    if expected not in application:
        errors.append(f"missing app lifecycle invariant: {expected}")
for forbidden in ("fullScreenAdSurfaceActive", "beginInterstitialSurface", "adFreeWindow"):
    if forbidden in application:
        errors.append(f"ad lifecycle leftover in Application: {forbidden}")

# Billing core (2.0 Faz 1.2): acknowledge every purchase, never unlock on PENDING,
# keep the last known state for offline starts, prices only from ProductDetails.
billing_repo = read("app/src/main/java/com/mrzekai/depoakilli/billing/BillingRepository.kt")
entitlement_src = read("app/src/main/java/com/mrzekai/depoakilli/billing/Entitlement.kt")
products_src = read("app/src/main/java/com/mrzekai/depoakilli/billing/BillingProducts.kt")
for expected in (
    "enableAutoServiceReconnection()",
    "enablePrepaidPlans()",
    "acknowledgePurchase(",
    "queryPurchasesAsync(",
    "queryProductDetailsAsync(",
    "launchBillingFlow(",
    "BillingClient.ProductType.SUBS",
    "BillingClient.ProductType.INAPP",
    # Audit 2.0 items 2 and 4: timed queries, acknowledgements retried, refreshes in order.
    "withTimeoutOrNull(QUERY_TIMEOUT_MILLIS)",
    "QUERY_TIMEOUT_MILLIS = 10_000L",
    "retryFailedAcknowledgements()",
    "refreshMutex.withLock",
):
    if expected not in billing_repo:
        errors.append(f"missing billing invariant: {expected}")
if "consumeAsync" in billing_repo or "consumePurchase" in billing_repo:
    errors.append("Pro purchases are acknowledged, never consumed")
for expected in (
    "OwnedPurchase.State.PURCHASED &&",
    "last_known_is_pro",
    # Audit 2.0 item 3: an unconfirmed subscription pauses after 7 days; lifetime has no limit.
    "MAX_UNVERIFIED_MILLIS = 7L * 24 * 60 * 60 * 1000",
    "lifetime || nowMillis - lastVerifiedMillis <= MAX_UNVERIFIED_MILLIS",
):
    if expected not in entitlement_src:
        errors.append(f"missing entitlement invariant: {expected}")
for expected in (
    'SUBSCRIPTION = "pro"',
    'PLAN_YEARLY = "yearly"',
    'PLAN_WEEK_PASS = "week-pass"',
    'OFFER_TRIAL = "trial-3d"',
    'OFFER_UPGRADE = "upgrade-yearly"',
    'LIFETIME = "pro_lifetime"',
    "https://play.google.com/store/account/subscriptions?sku=",
):
    if expected not in products_src:
        errors.append(f"missing product id invariant: {expected}")
# Faz 2: every Play connection attempt is time-limited (the lock is always released).
billing_connect = read("app/src/main/java/com/mrzekai/depoakilli/billing/BillingConnect.kt")
for expected in ("withTimeoutOrNull(timeoutMillis)", "ATTEMPT_TIMEOUT_MILLIS = 10_000L"):
    if expected not in billing_connect:
        errors.append(f"missing billing time-limit invariant: {expected}")
if "BillingConnect.connect" not in billing_repo:
    errors.append("BillingRepository must connect through BillingConnect (time-limited)")

# Faz 2 free tier and honest paywall (CODEX_TASK_FAZ2_ABONELIK).
gain_src = read("app/src/main/java/com/mrzekai/depoakilli/pro/ProGainEstimator.kt")
# Faz 3A-2: the compression row is now the sum of the real candidates'
# estimates (no flat ratio); the switch decides whether it exists at all.
for expected in (
    "PRO_MIN_GAIN_BYTES = 2_000_000_000L",
    "VIDEO_COMPRESSION_AVAILABLE = true",
    "videoSavingBytes",
    "if (videoCompressionAvailable && videoSavingBytes > 0L && videoCount > 0)",
):
    if expected not in gain_src:
        errors.append(f"missing Pro gain invariant: {expected}")
if "COMPRESSION_FLOOR_RATIO" in gain_src:
    errors.append("Pro gain: no flat compression ratio; only candidates' estimates count")
free_src = read("app/src/main/java/com/mrzekai/depoakilli/pro/FreeTier.kt")
for expected in ("DAILY_DECISIONS = 20", "if (today > day) DecisionCounter(today, 0) else this"):
    if expected not in free_src:
        errors.append(f"missing free-tier invariant: {expected}")
paywall_src = read("app/src/main/java/com/mrzekai/depoakilli/ui/pro/PaywallScreen.kt")
for expected in ("BackHandler(onBack = onClose)", "Icons.Outlined.Close", "R.string.paywall_legal", "R.string.pro_restore"):
    if expected not in paywall_src:
        errors.append(f"missing paywall invariant: {expected}")
# Fable audit (Faz 2): fill bars only for a Pro-only gain; no cancel line for lifetime.
for expected in ("facts.estimate.showsFillBars", "facts.estimate.proOnlyBytes", "selected?.kind != ProPlanKind.LIFETIME"):
    if expected not in paywall_src:
        errors.append(f"missing paywall honesty invariant: {expected}")
if "estimate.showsFillBars" not in read("app/src/main/java/com/mrzekai/depoakilli/ui/pro/ProComponents.kt"):
    errors.append("Y1 card must show fill bars only for a Pro-only gain")
for forbidden in ("delay(", "countdown", "Countdown", "Coral"):
    if forbidden in paywall_src:
        errors.append(f"paywall must not use {forbidden} (no timers, no fear colours)")
# Faz 3A-1 Storage Watch: measures only, never deletes, never sells.
if "android.permission.POST_NOTIFICATIONS" not in manifest:
    errors.append("the Storage Watch needs POST_NOTIFICATIONS in the manifest")
for watch_file in (ROOT / "app/src/main/java/com/mrzekai/depoakilli/watch").rglob("*.kt"):
    watch_src = watch_file.read_text(encoding="utf-8")
    for forbidden in (".delete(", "delete(", "moveToTrash", "emptyTrash", "deleteRecursively", "StorageIndexer"):
        if forbidden in watch_src:
            errors.append(f"watch/{watch_file.name} must only measure (found {forbidden})")
    if re.search(r"paywall|ProDemo|launchPurchase", watch_src, re.I):
        errors.append(f"watch/{watch_file.name} must not open or sell Pro")
watch_worker = read("app/src/main/java/com/mrzekai/depoakilli/watch/WatchWorker.kt")
for expected in (
    "setRequiresBatteryNotLow(true)",
    "delayToNextDaytime",
    "scheduleMorning",
    "RUN_LIMIT_MILLIS = 30_000L",
    "isAutoRevokeWhitelisted",
):
    if expected not in watch_worker:
        errors.append(f"missing Storage Watch job invariant: {expected}")
for forbidden in ("setRequiresCharging", "setRequiresDeviceIdle", "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "setForeground"):
    if forbidden in watch_worker:
        errors.append(f"Storage Watch job must not use {forbidden}")
watch_rules = read("app/src/main/java/com/mrzekai/depoakilli/watch/WatchRules.kt")
for expected in ("MAX_PER_DAY = 1", "MAX_PER_WEEK = 3", "QUIET_FROM_HOUR = 21", "QUIET_UNTIL_HOUR = 9", "THRESHOLD_REARM = 85", "input.isPro || !it.proOnly"):
    if expected not in watch_rules:
        errors.append(f"missing Storage Watch rule: {expected}")
# Notice texts: no exclamation marks, no fear words, in every language.
for strings_file in sorted((ROOT / "app/src/main/res").glob("values*/strings.xml")):
    for element in ET.parse(strings_file).getroot():
        name = element.get("name", "")
        if not name.startswith("watch_"):
            continue
        texts = [element.text or ""] if element.tag == "string" else [item.text or "" for item in element]
        for text in texts:
            if "!" in text or "¡" in text:
                errors.append(f"{strings_file.parent.name}/{name}: no exclamation marks in watch texts")
            if re.search(r"danger|urgent|slow|tehlike|acil|yavaş|peligro|urgente|perigo|pericolo|gefahr|dringend|опасн|срочн|bahaya|mendesak|خطر|عاجل", text, re.I):
                errors.append(f"{strings_file.parent.name}/{name}: no fear words in watch texts")

# Faz 3A-2 video shrinking: an original is never deleted. In video/ only
# OutputFiles may delete, and only Smart Cleaner's own copies; an approved
# original goes to the Trash (moveShrunkOriginalToTrash -> TrashStore). The
# foreground service starts only from the user's tap, stops on timeout, and the
# texts never promise "no quality loss".
video_dir = ROOT / "app/src/main/java/com/mrzekai/depoakilli/video"
for video_file in video_dir.rglob("*.kt"):
    video_src = video_file.read_text(encoding="utf-8")
    without_output_files = re.sub(r"object OutputFiles \{.*?\n\}\n", "", video_src, flags=re.S)
    for forbidden in (".delete(", "deleteRecursively", "deleteIfExists"):
        if forbidden in without_output_files:
            errors.append(f"video/{video_file.name}: only OutputFiles may delete (never an original): {forbidden}")
    if "startForegroundService" in video_src and video_file.name != "VideoCompressionService.kt":
        errors.append(f"video/{video_file.name}: only VideoCompressionService starts the foreground service")
output_files_src = read("app/src/main/java/com/mrzekai/depoakilli/video/VideoCompressor.kt")
if "if (!isOwnOutput(file)) return false" not in output_files_src:
    errors.append("OutputFiles.deleteOutput must refuse anything but Smart Cleaner's own _sc.mp4 / .sc.tmp copies")
video_repo_src = read("app/src/main/java/com/mrzekai/depoakilli/video/VideoShrinkRepository.kt")
if "moveShrunkOriginalToTrash" not in video_repo_src:
    errors.append("an approved original must go to the Trash (moveShrunkOriginalToTrash)")
service_src = read("app/src/main/java/com/mrzekai/depoakilli/video/VideoCompressionService.kt")
for expected in ("override fun onTimeout(startId: Int, fgsType: Int)", "FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING",
                 "FOREGROUND_SERVICE_TYPE_DATA_SYNC", "fun startFromUserTap(", "ShrinkRound.run("):
    if expected not in service_src:
        errors.append(f"missing video service invariant: {expected}")
if "VideoQueue.block(" not in read("app/src/main/java/com/mrzekai/depoakilli/video/ShrinkRound.kt"):
    errors.append("a shrinking round must stop on low battery or a hot phone (VideoQueue.block)")
# Task 2.4: VIDEO_COMPRESSION_FGS. Off: no service starts (the round runs only
# on the open shrinking screen) and the manifest declares no foreground service.
run_mode_src = read("app/src/main/java/com/mrzekai/depoakilli/video/VideoRunMode.kt")
fgs_match = re.search(r"const val VIDEO_COMPRESSION_FGS = (true|false)", run_mode_src)
if not fgs_match:
    errors.append("VideoRunMode.VIDEO_COMPRESSION_FGS switch is missing")
if "if (!VideoRunMode.VIDEO_COMPRESSION_FGS) {" not in service_src or service_src.index("if (!VideoRunMode.VIDEO_COMPRESSION_FGS) {") > service_src.index("ContextCompat.startForegroundService("):
    errors.append("startFromUserTap must check VIDEO_COMPRESSION_FGS before starting the service")
fgs_on = bool(fgs_match) and fgs_match.group(1) == "true"
if fgs_on and 'android:foregroundServiceType="dataSync|mediaProcessing"' not in manifest:
    errors.append("VIDEO_COMPRESSION_FGS is on: the video service must declare dataSync|mediaProcessing")
if not fgs_on:
    kept = [m for m in re.findall(r'<uses-permission[^>]*android\.permission\.FOREGROUND_SERVICE[^>]*>', manifest) if 'tools:node="remove"' not in m]
    if kept or "VideoCompressionService" in manifest or 'android.permission.FOREGROUND_SERVICE" tools:node="remove"' not in manifest:
        errors.append("VIDEO_COMPRESSION_FGS is off: no video service, and FOREGROUND_SERVICE removed with tools:node=\"remove\" (libraries add it)")
starters = []
for kt in (ROOT / "app/src/main/java").rglob("*.kt"):
    if "startFromUserTap(" in kt.read_text(encoding="utf-8") and kt.name != "VideoCompressionService.kt":
        starters.append(kt.name)
if starters != ["VideoShrinkScreens.kt"]:
    errors.append(f"the video service starts only from the user's tap on the shrink screen, found: {starters}")
video_rules_src = read("app/src/main/java/com/mrzekai/depoakilli/video/VideoRules.kt")
for expected in ("MIN_VIDEO_BYTES = 100_000_000L", "MIN_GAIN_RATIO = 0.40", "MAX_TARGET_TO_SOURCE = 0.60",
                 "TARGET_1080P = 6_000_000L", "TARGET_4K = 18_000_000L", "RESERVE_BYTES = 1_000_000_000L",
                 "MAX_OUTPUT_RATIO = 0.70", "EXPIRE_MILLIS = 7L * 24L * 60L * 60L * 1000L", "fun canApprove(playedSmallCopy: Boolean)"):
    if expected not in video_rules_src:
        errors.append(f"missing video shrinking rule: {expected}")
if fgs_on and "com.mrzekai.depoakilli.video.VideoCompressionService" not in manifest and ".video.VideoCompressionService" not in manifest:
    errors.append("the video shrinking service must be declared")
lossless = re.compile(r"(lossless|kayıpsız|kalite kaybı yok|no quality loss|without quality loss|yapay zek|\bAI\b)", re.IGNORECASE)
for res_dir in (ROOT / "app/src/main/res").glob("values*"):
    strings_file = res_dir / "strings.xml"
    if not strings_file.exists():
        continue
    for match in re.finditer(r'<(?:string|plurals) name="(video_[a-z_0-9]+)"[^>]*>(.*?)</(?:string|plurals)>',
                             strings_file.read_text(encoding="utf-8"), re.S):
        if lossless.search(match.group(2)):
            errors.append(f"{res_dir.name}/{match.group(1)}: shrinking lowers the bitrate; never claim no loss or AI")

# Faz 3B-1 similar photos. A frame only ever goes to the app's Trash (from the
# user's tap); nothing in photo/ deletes a picture. The model is bundled (no
# download), the app makes no network call, and "AI" wording appears only
# where a model really runs (allowed keys below). Every surface is behind
# SIMILAR_PHOTOS_AVAILABLE.
photo_dir = ROOT / "app/src/main/java/com/mrzekai/depoakilli/photo"
for photo_file in photo_dir.rglob("*.kt"):
    photo_src = photo_file.read_text(encoding="utf-8")
    for forbidden in ("deleteRecursively", "contentResolver.delete", "createDeleteRequest", "createTrashRequest", "deleteIfExists"):
        if forbidden in photo_src:
            errors.append(f"photo/{photo_file.name}: photos go only to the app's Trash: {forbidden}")
    if ".delete()" in photo_src and photo_file.name != "PhotoFeatureCache.kt":
        errors.append(f"photo/{photo_file.name}: only the feature cache may delete its own file")
    for forbidden in ("ForegroundService", "startForeground"):
        if forbidden in photo_src:
            errors.append(f"photo/{photo_file.name}: similar photos run only while the app is in front, no service")
similar_repo_src = read("app/src/main/java/com/mrzekai/depoakilli/photo/SimilarRepository.kt")
# Audit 2.0 v64 items 3-4 (was: moveToTrash(chosen.map(PhotoItem::path), ...)): checked move, keeper never moves.
if "moveCheckedToTrash(safe.map(::scanned), CleanupGroup.SIMILAR_PHOTO)" not in similar_repo_src or "chosen.filter { it.id != group.keeper.id }" not in similar_repo_src:
    errors.append("similar frames must go to the app's Trash as SIMILAR_PHOTO")
if "SIMILAR_PHOTO(" not in read("app/src/main/java/com/mrzekai/depoakilli/model/CleanModels.kt"):
    errors.append("CleanupGroup.SIMILAR_PHOTO is required")
pro_gain_src = read("app/src/main/java/com/mrzekai/depoakilli/pro/ProGainEstimator.kt")
if "const val SIMILAR_PHOTOS_AVAILABLE" not in pro_gain_src or "similarAvailable && similarBytes > 0L" not in pro_gain_src:
    errors.append("the similar-photo row must sit behind SIMILAR_PHOTOS_AVAILABLE")
for surface, needle in (
    ("app/src/main/java/com/mrzekai/depoakilli/ui/DeviceCenterScreen.kt", "SIMILAR_PHOTOS_AVAILABLE"),
    ("app/src/main/java/com/mrzekai/depoakilli/watch/WatchRules.kt", "SIMILAR_PHOTOS_AVAILABLE"),
    ("app/src/main/java/com/mrzekai/depoakilli/ui/watch/WatchScreens.kt", "SIMILAR_PHOTOS_AVAILABLE"),
    ("app/src/main/java/com/mrzekai/depoakilli/ui/CleanerApp.kt", "SIMILAR_PHOTOS_AVAILABLE && it.groups.isNotEmpty()"),
):
    if needle not in read(surface):
        errors.append(f"{surface}: similar photos must sit behind the switch ({needle})")
similar_rules_src = read("app/src/main/java/com/mrzekai/depoakilli/photo/SimilarRules.kt")
for expected in ("const val FREE_GROUPS = 3", "const val VIEW_BEFORE_APPROVE_ALL = 3", "const val FIRST_RUN_PHOTOS = 3_000",
                 "const val BURST_WINDOW_MILLIS = 60_000L"):
    if expected not in similar_rules_src:
        errors.append(f"missing similar-photo rule: {expected}")
thresholds_src = read("app/src/main/java/com/mrzekai/depoakilli/data/CleaningThresholds.kt")
for expected in ("const val SIMILAR_COSINE_MIN", "const val DHASH_MAX_DISTANCE", "const val WATCH_NEW_SIMILAR_COUNT = 20"):
    if expected not in thresholds_src:
        errors.append(f"missing similar-photo threshold: {expected}")
# Faz 3B-2: face and label models come with Google Play services (small app);
# a failed model call leaves the photo unmeasured instead of "no face".
if 'android:name="com.google.mlkit.vision.DEPENDENCIES"' not in read("app/src/main/AndroidManifest.xml") or 'android:value="face,ica"' not in read("app/src/main/AndroidManifest.xml"):
    errors.append("ML Kit models must be declared for Play services (com.google.mlkit.vision.DEPENDENCIES = face,ica)")
if "play-services-mlkit-face-detection" not in read("gradle/libs.versions.toml") or "play-services-mlkit-image-labeling" not in read("gradle/libs.versions.toml"):
    errors.append("use the Play services ML Kit models, not the bundled ones (~14 MB larger download)")
if "!eyes.isNaN()" not in read("app/src/main/java/com/mrzekai/depoakilli/photo/SimilarFinder.kt"):
    errors.append("a face model that could not run must not mark a photo as having no face")
model = ROOT / "app/src/main/assets/models/similar_embedder.tflite"
if not model.is_file():
    errors.append("the similar-photo model must be bundled (assets/models/similar_embedder.tflite)")
else:
    import hashlib
    if hashlib.sha256(model.read_bytes()).hexdigest() != "bbbb4c51a55a53905af1daec995ca1aae355046f8839bb8c9f5ce9271394bc40":
        errors.append("assets/models/similar_embedder.tflite is not the measured MediaPipe mobilenet_v3_small embedder")
# Faz 3B-2: closed eyes only inside similar groups (never "delete the
# closed-eye photo" on its own); bad shots and types only one by one, never in
# a bulk approval, never a Pro gain row; each behind its switch.
finder_src = read("app/src/main/java/com/mrzekai/depoakilli/photo/SimilarFinder.kt")
if "for (i in clusters.flatten())" not in finder_src or finder_src.count("models.eyesOpen(") != 1:
    errors.append("the face model runs only on photos inside similar groups")
for expected in ("if (!BAD_SHOTS_ON) emptyList()", "if (!TYPES_ON) emptyList()", "PhotoReviewRules.TYPE_MIN_AGE_MILLIS"):
    if expected not in finder_src:
        errors.append(f"missing photo review invariant: {expected}")
if "BAD_SHOTS_AVAILABLE" not in pro_gain_src or "PHOTO_TYPES_AVAILABLE" not in pro_gain_src:
    errors.append("BAD_SHOTS_AVAILABLE and PHOTO_TYPES_AVAILABLE switches are required")
if "BAD_SHOT" in pro_gain_src.split("enum class Kind")[1].split("}")[0] or "PHOTO_TYPE" in pro_gain_src.split("enum class Kind")[1].split("}")[0]:
    errors.append("bad shots and photo types never add a Pro gain row")
review_src = read("app/src/main/java/com/mrzekai/depoakilli/ui/photo/PhotoReviewScreens.kt")
if "repo.trashReviewed(current)" not in review_src or "forEach" in review_src.split("fun PhotoReviewScreen")[1].split("fun reviewTitle")[0]:
    errors.append("bad shots and typed photos are decided one at a time, never in bulk")

# Faz 3C Personal Plan: open to everyone, rules and statistics only, never
# deletes, never skips an approval, chips instead of free text, no "AI /
# assistant" wording, no internet permission.
plan_src = read("app/src/main/java/com/mrzekai/depoakilli/plan/PersonalPlan.kt")
for expected in ("const val LEARN_MIN_DECISIONS = 20", "val learned: Boolean get() = totalDecisions >= PreferenceRules.LEARN_MIN_DECISIONS"):
    if expected not in plan_src:
        errors.append(f"missing Personal Plan rule: {expected}")
for plan_file in (ROOT / "app/src/main/java/com/mrzekai/depoakilli/plan").rglob("*.kt"):
    plan_file_src = plan_file.read_text(encoding="utf-8")
    for forbidden in ("moveToTrash", "delete(", "emptyTrash", "TensorFlow", "mediapipe", "mlkit"):
        if forbidden in plan_file_src:
            errors.append(f"plan/{plan_file.name}: the plan only orders and explains ({forbidden})")
for ui_file in (ROOT / "app/src/main/java/com/mrzekai/depoakilli/ui/plan").rglob("*.kt"):
    if "TextField" in ui_file.read_text(encoding="utf-8"):
        errors.append(f"ui/plan/{ui_file.name}: ready-made filters use chips, no free-text box")
if "const val PERSONAL_PLAN_AVAILABLE" not in pro_gain_src:
    errors.append("PERSONAL_PLAN_AVAILABLE switch is required")
for surface in ("app/src/main/java/com/mrzekai/depoakilli/ui/DeviceCenterScreen.kt", "app/src/main/java/com/mrzekai/depoakilli/ui/SettingsScreen.kt"):
    if "PERSONAL_PLAN_AVAILABLE" not in read(surface):
        errors.append(f"{surface}: the Personal Plan entry must sit behind its switch")
plan_words = re.compile(r"[Yy]apay zek|\bAI\b|\bIA\b|\bKI\b|\bИИ\b|الذكاء|kecerdasan|[Aa]sistan|[Aa]ssistant|[Aa]sistente|[Aa]ssistente|[Aa]ssistent|[Аа]ссистент|مساعد")
for res_dir in (ROOT / "app/src/main/res").glob("values*"):
    strings_file = res_dir / "strings.xml"
    if not strings_file.exists():
        continue
    for match in re.finditer(r'<(string|plurals) name="((?:plan|filters?|learned)_[a-z_0-9]+)"[^>]*>(.*?)</\1>', strings_file.read_text(encoding="utf-8"), re.S):
        if plan_words.search(match.group(3)):
            errors.append(f"{res_dir.name}/{match.group(2)}: the Personal Plan is rules and statistics, not 'AI' or an assistant")
if 'android.permission.INTERNET" tools:node="remove"' not in manifest:
    errors.append("the app needs no internet: INTERNET must be removed from the merged manifest")

# The app itself makes no network call (Faz 3B/3C).
for kt in (ROOT / "app/src/main/java").rglob("*.kt"):
    kt_src = kt.read_text(encoding="utf-8")
    for forbidden in ("java.net.HttpURLConnection", "import java.net.URL", "okhttp3", "com.google.firebase", "retrofit2", "io.ktor"):
        if forbidden in kt_src:
            errors.append(f"{kt.name}: no network library or call in the app ({forbidden})")
ai_words = re.compile(r"[Yy]apay zek|\bAI\b|\bIA\b|\bKI\b|\bИИ\b|الذكاء الاصطناعي|kecerdasan buatan")
AI_ALLOWED = {"similar_note_ai", "types_note_ai"}
for res_dir in (ROOT / "app/src/main/res").glob("values*"):
    strings_file = res_dir / "strings.xml"
    if not strings_file.exists():
        continue
    for match in re.finditer(r'<(string|plurals) name="([^"]+)"[^>]*>(.*?)</\1>', strings_file.read_text(encoding="utf-8"), re.S):
        if ai_words.search(match.group(3)) and match.group(2) not in AI_ALLOWED:
            errors.append(f"{res_dir.name}/{match.group(2)}: 'AI' only where a model really runs")

# The paywall opens through openPaywall() only: from the user's taps, plus
# exactly one self-opening call (Sales S1) that checks the measured 2 GB gain
# (Estimate.qualifies) and the once-only flag.
cleaner_app_src = read("app/src/main/java/com/mrzekai/depoakilli/ui/CleanerApp.kt")
if cleaner_app_src.count("paywallOpen = true") != 1:
    errors.append("the paywall must open only through openPaywall()")
# Fable review: the datatransport CCT backend (the only network sender of
# Google's usage logs) is unregistered; INTERNET stays removed.
manifest_src_dt = read("app/src/main/AndroidManifest.xml")
if 'android:name="backend:com.google.android.datatransport.cct.CctBackendFactory"\n                tools:node="remove"' not in manifest_src_dt:
    errors.append("unregister the datatransport CCT backend in the manifest (tools:node=remove)")
if "bundled ML Kit" in manifest_src_dt:
    errors.append("the manifest comment still says bundled ML Kit (models come from Play services)")
# Fable review (Storage Watch): a crossed level is saved only after its notice
# went out or was held; small kind rows hidden; a decrease is said in words.
watch_worker_src = read("app/src/main/java/com/mrzekai/depoakilli/watch/WatchWorker.kt")
if "WatchRules.committedThreshold(snapshot.threshold, nextThreshold, crossed, delivered)" not in watch_worker_src or "threshold = nextThreshold" in watch_worker_src:
    errors.append("the watch must save a crossed level only once its notice was sent or deferred")
if "WatchRules.visibleKindRows(growth)" not in read("app/src/main/java/com/mrzekai/depoakilli/ui/watch/WatchScreens.kt") or "R.string.watch_kind_decreased" not in read("app/src/main/java/com/mrzekai/depoakilli/ui/watch/WatchScreens.kt"):
    errors.append("watch kind rows: hide rows under 50 MB and say a decrease in words")
if ".setColor(BRAND_COLOR)" not in read("app/src/main/java/com/mrzekai/depoakilli/watch/WatchNotifier.kt") or "0xFF0B4A25" not in read("app/src/main/java/com/mrzekai/depoakilli/watch/WatchNotifier.kt"):
    errors.append("watch notices use the brand colour #0B4A25")
# Converted (Fable review): the once-only flag is set only when the paywall
# really opens, checked after every successful cleanup, on the Pro-only gain.
if (cleaner_app_src.count("SalesRules.autoPaywall(") != 1
        or "alreadyShown = state.freeTier.autoPaywallShown" not in cleaner_app_src
        or "proEstimate.proOnlyBytes" not in cleaner_app_src
        or cleaner_app_src.count("viewModel.markAutoPaywallShown()") != 1):
    errors.append("only one self-opening paywall (S1): once, after a successful cleanup, with 2 GB+ that only Pro can clear")
sales_src = read("app/src/main/java/com/mrzekai/depoakilli/pro/SalesRules.kt")
for expected in ("!isPro && proOnlyBytes >= ProGainEstimator.PRO_MIN_GAIN_BYTES && !alreadyShown", "!isPro && offerAvailable && trialEligible && !alreadyShown",
                 "const val REMINDER_BEFORE_MILLIS = DAY_MILLIS", "autoRenewing && nowMillis < trialEndMillis"):
    if expected not in sales_src:
        errors.append(f"missing sales rule: {expected}")
for sales_word in ("son şans", "yalnız bugün", "last chance", "only today", "CountDownTimer"):
    if sales_word.lower() in read("app/src/main/java/com/mrzekai/depoakilli/ui/pro/SalesScreens.kt").lower():
        errors.append(f"SalesScreens.kt: no countdown or 'last chance' ({sales_word})")
for res_dir in (ROOT / "app/src/main/res").glob("values*"):
    for match in re.finditer(r'<string name="(offer_[a-z_]+|trial_[a-z_]+)">(.*?)</string>', (res_dir / "strings.xml").read_text(encoding="utf-8")):
        if re.search(r"(?i)son şans|yalnız bugün|last chance|only today|countdown|\d+:\d\d", match.group(2)):
            errors.append(f"{res_dir.name}/{match.group(1)}: no countdown or 'last chance' wording")

for billing_file in (ROOT / "app/src/main/java/com/mrzekai/depoakilli/billing").rglob("*.kt"):
    if re.search(r'"[^"]*(\$|USD|€|₺)\s?\d', billing_file.read_text(encoding="utf-8")):
        errors.append(f"prices must come from ProductDetails, not code: {billing_file.name}")

if "releaseForMemoryOptimization" in application:
    errors.append("obsolete RAM-optimizer-named ad release API remains in Application")

# ------------------------------------------------------------------
# User-facing RAM Optimizer must be gone, while read-only MemorySnapshot
# support may remain for Android/device information.
# ------------------------------------------------------------------
view_model = read("app/src/main/java/com/mrzekai/depoakilli/ui/CleanerViewModel.kt")
cleaner_app = read("app/src/main/java/com/mrzekai/depoakilli/ui/CleanerApp.kt")
device_center = read("app/src/main/java/com/mrzekai/depoakilli/ui/DeviceCenterScreen.kt")
app_cache_ui = read("app/src/main/java/com/mrzekai/depoakilli/ui/AppCacheManagerScreen.kt")
# T3.1: the old dashboard Home is gone; the Clean tab (plan) is Home. The
# remaining Home checks run on the new surface.
for removed_home in ("NeonDashboardScreen.kt", "HomeDashboardComponents.kt"):
    if (ROOT / "app/src/main/java/com/mrzekai/depoakilli/ui" / removed_home).exists():
        errors.append(f"dead dashboard file must stay deleted: {removed_home}")
dashboard = read("app/src/main/java/com/mrzekai/depoakilli/ui/CleanTab.kt") + read(
    "app/src/main/java/com/mrzekai/depoakilli/ui/smart/CleanupPlanScreen.kt"
)
home_components = dashboard
home_tokens = read("app/src/main/java/com/mrzekai/depoakilli/ui/HomeVisualTokens.kt")
cleanup_history_store = read("app/src/main/java/com/mrzekai/depoakilli/ui/CleanupHistoryStore.kt")
storage_change_store = read("app/src/main/java/com/mrzekai/depoakilli/ui/StorageChangeStore.kt")
storage_change_screen = read("app/src/main/java/com/mrzekai/depoakilli/ui/StorageChangeScreen.kt")
storage_analyzer = read("app/src/main/java/com/mrzekai/depoakilli/ui/StorageAnalyzerScreen.kt")
security_center = read("app/src/main/java/com/mrzekai/depoakilli/ui/SecurityCenterScreen.kt")
memory_dialog = ROOT / "app/src/main/java/com/mrzekai/depoakilli/ui/MemoryOptimizationResultDialog.kt"

# ------------------------------------------------------------------
# Alpha7 storage-change differentiation + permissions/privacy.
# ------------------------------------------------------------------
for expected in (
    "StorageChangeReport",
    "storageChangeStore",
    "restoreStorageChange",
    "recordFileSnapshot",
    "captureAppCacheForStorageChange",
    "updateCurrentAppCaches",
):
    if expected not in view_model:
        errors.append(f"missing alpha7 storage-change ViewModel invariant: {expected}")

for expected in (
    "PREVIOUS_PREFIX",
    "CURRENT_PREFIX",
    "StorageFileType.entries",
    "MAX_TRACKED_APP_CACHES = 50",
    "appCacheChanges",
    "storageTypeChanges",
):
    if expected not in storage_change_store:
        errors.append(f"missing alpha7 StorageChangeStore invariant: {expected}")

for expected in (
    "StorageChangeHero",
    "StorageTypeChangeRow",
    "AppCacheChangeRow",
    "storage_change_truth_note",
    "AsyncAppIcon",
):
    if expected not in storage_change_screen:
        errors.append(f"missing alpha7 StorageChangeScreen invariant: {expected}")

for expected in (
    "STORAGE_CHANGE(R.string.storage_change_title)",
    "StorageChangeScreen(",
    # Faz 5C (C4): storage change is the second tab of the Storage tool.
    "detailScreen = DetailScreen.STORAGE_CHANGE",
):
    if expected not in cleaner_app:
        errors.append(f"missing alpha7 storage-change navigation invariant: {expected}")

if "onPrivacyAccess: () -> Unit" in home_components:
    errors.append("Home header privacy action must be removed")

for forbidden in (
    "onClick = if (state.hasAllFilesAccess) null else",
    "onClick = if (state.hasUsageAccess) null else",
):
    if forbidden in security_center:
        errors.append(f"permission card must remain manageable when ready: {forbidden}")

for expected in (
    "onManageAllFilesAccess",
    "onManageUsageAccess",
    "permissions_manage_android",
    "permissions_privacy_policy_title",
):
    if expected not in security_center:
        errors.append(f"missing useful permissions/privacy invariant: {expected}")


# ------------------------------------------------------------------
# Alpha8 Tools audit: distinct tools, truthful copy, read-only analyzer.
# ------------------------------------------------------------------
# Faz 5C (C4): six tiles. APK packages live in Downloads; app cache and
# storage change are the second tabs of Apps and Storage (HubTabs).
for expected in (
    "ScanFocus.DOWNLOADS",
    "ScanFocus.LARGE_FILES",
    "ScanFocus.ANALYZE",
    "onOpenAppManager",
    "onOpenWhatsApp",
    "ToolSuggestion.suggestedBytes",
):
    if expected not in device_center:
        errors.append(f"missing alpha8 Tools invariant: {expected}")
for expected in ("HubKind.APPS", "HubKind.STORAGE", "DetailScreen.APP_CACHE", "DetailScreen.STORAGE_CHANGE"):
    if expected not in cleaner_app:
        errors.append(f"missing Faz 5C tool tab invariant: {expected}")

for forbidden in (
    "R.string.downloads_apk_title",
    "onOpenSettings: () -> Unit",
    "R.string.deep_cache_title",
):
    if forbidden in device_center:
        errors.append(f"obsolete/misleading Tools surface remains: {forbidden}")

for expected in (
    "state.scanFocus == ScanFocus.ANALYZE",
    "StorageAnalyzerScreen(",
):
    if expected not in cleaner_app:
        errors.append(f"missing alpha8 analyzer routing invariant: {expected}")

for expected in (
    "summary.storageTypes",
    "summary.storagePreviews",
    "storage_analyzer_truth_note",
    "AnalyzerTypeCard",
):
    if expected not in storage_analyzer:
        errors.append(f"missing alpha8 read-only analyzer invariant: {expected}")

for forbidden in (
    "onClean:",
    "cleanupInProgress",
):
    if forbidden in storage_analyzer:
        errors.append(f"Storage Analyzer must remain read-only: {forbidden}")

download_block_start = repository.find("val DOWNLOAD_TOOL_GROUPS = setOf(")
if download_block_start < 0:
    errors.append("DOWNLOAD_TOOL_GROUPS missing")
else:
    download_block = repository[download_block_start:repository.find(")", download_block_start)]
    if "CleanupGroup.APK_" in download_block:
        errors.append("Downloads tool must not overlap the dedicated APK tool")

# ------------------------------------------------------------------
# Alpha5 result screen and Android cache result (2.0: no result ad).
# ------------------------------------------------------------------

cleanup_dialog = read(
    "app/src/main/java/com/mrzekai/depoakilli/ui/CleanupResultDialog.kt"
)
for expected in (
    "onSystemDismiss: () -> Unit",
    "onDone: () -> Unit",
    "dismissOnClickOutside = false",
    "Spacer(Modifier.height(24.dp))",
    "CleanupResultKind.SYSTEM_CACHE",
    "verticalScroll(rememberScrollState())",
):
    if expected not in cleanup_dialog:
        errors.append(f"missing alpha5 result-dialog invariant: {expected}")

for forbidden in ("CleanupResultAdSurface", "AdTag", "AdFreeCard", "resultAdPresented", "canRequestAds"):
    if forbidden in cleanup_dialog:
        errors.append(f"result screen must carry no ad: {forbidden}")

for expected in (
    "beginDeepCacheCleanupMeasurement()",
    "kind = CleanupResultKind.SYSTEM_CACHE",
    "measuredCacheReduction",
):
    if expected not in view_model:
        errors.append(f"missing truthful Android-cache result invariant: {expected}")

if "state.cleanupResult == null" not in cleaner_app:
    errors.append("Trash fallback must wait until the cleanup result is closed")

if "if (succeeded) onCleanupResultDismissed()" not in cleaner_app:
    errors.append("result Done of a successful cleanup must refresh the measured storage state")

# ------------------------------------------------------------------
# Alpha6 measurable cache results + readable Home tool cards.
# ------------------------------------------------------------------
for expected in (
    "CleanupResultKind.APP_CACHE",
    "subjectLabel",
    "beginIndividualAppCacheMeasurement",
    "onIndividualAppCacheSettingsReturned",
    "cancelIndividualAppCacheMeasurement",
    "measuredReduction",
):
    if expected not in view_model:
        errors.append(f"missing alpha6 app-cache result invariant: {expected}")

for expected in (
    "beginIndividualAppCacheMeasurement(packageName)",
    "onIndividualAppCacheSettingsReturned()",
    "cancelIndividualAppCacheMeasurement()",
):
    if expected not in main_activity:
        errors.append(f"missing alpha6 individual-cache activity invariant: {expected}")

for expected in (
    "result.deletedBytes > 0L",
    "result.kind != CleanupResultKind.FILES",
):
    if expected not in cleaner_app:
        errors.append(f"missing alpha6 result coverage invariant: {expected}")

for expected in (
    "CleanupResultKind.APP_CACHE",
    "cleanup_result_app_cache_title",
    # Faz 5C (C6): cache results drop the explanatory paragraph; the headline says it.
    "R.string.result_cache_cleared",
):
    if expected not in cleanup_dialog:
        errors.append(f"missing alpha6 app-cache dialog invariant: {expected}")



for forbidden in (
    "MemoryOptimizationResult",
    "memoryOptimizationResult",
    "dismissMemoryOptimizationResult",
    "fun optimizeMemory(",
    "optimizingMemory",
):
    if forbidden in view_model:
        errors.append(f"RAM optimizer logic remains in CleanerViewModel: {forbidden}")
for source_name, source in (
    ("CleanerApp", cleaner_app),
    ("DeviceCenterScreen", device_center),
    ("NeonDashboardScreen", dashboard),
):
    for forbidden in (
        "onOptimizeMemory",
        "RamOptimizerCard",
        "MemoryOptimizationResultDialog",
        "R.string.ram_optimizer",
        "R.string.ram_result",
    ):
        if forbidden in source:
            errors.append(f"user-facing RAM optimizer remains in {source_name}: {forbidden}")
if memory_dialog.exists():
    errors.append("MemoryOptimizationResultDialog.kt must be deleted in v0.5.17")

# Cleanup result remains measured (2.0: the app has no ads at all).
for expected in (
    "data class CleanupResult",
    "cleanupResult",
    "dismissCleanupResult",
    "beforeAvailableBytes",
    "afterAvailableBytes",
    "deleteSelectedStorageReview",
    "deleteSelectedWhatsApp",
):
    if expected not in view_model:
        errors.append(f"missing measured cleanup invariant: {expected}")

for expected in (
    "CleanupResultDialog(",
    "onCleanupResultDismissed()",
    "state.cleanupResult == null",
    "CleanupResultKind.SYSTEM_CACHE",
    "selectedTabIndex = AppTab.HOME.ordinal",
    "BackHandler(enabled = hasInAppBackTarget)",
):
    if expected not in cleaner_app:
        errors.append(f"missing result-first/UI invariant: {expected}")

# 2.0: no surface carries an ad — no banner, native, interstitial or cover.
for forbidden in (
    "eligibleForNaturalBreakAd",
    "resultAdPresented",
    "fullScreenAdActive",
    "FullScreenAdCover",
    "bannerAllowed",
    "BannerAd",
    "onNaturalBreak",
    "InterstitialTrigger",
    "listAd",
    "reviewAd",
):
    if forbidden in cleaner_app:
        errors.append(f"ad surface leftover in the app shell: {forbidden}")
# Smart Cleaner Pro (2.0 Faz 1.3): one Settings row opens the Pro page.
for expected in (
    "PRO(R.string.pro_title)",
    "DetailScreen.PRO -> when {",
    "PaywallScreen(",
    "FreeTierRules.showProCard(",
    "detailScreen = DetailScreen.PRO",
):
    if expected not in cleaner_app:
        errors.append(f"missing Smart Cleaner Pro navigation invariant: {expected}")

for forbidden in (
    "AppTab.SECURITY",
    "AppTab.PROFILE",
    "onOpenProfile =",
    "private fun HomeScreen(",
):
    if forbidden in cleaner_app:
        errors.append(f"obsolete four-tab/dead-home architecture remains: {forbidden}")

for expected in (
    "DetailScreen.SETTINGS -> SettingsDetailScreen(",
    "AppTab.TRASH -> TrashScreen(",
    "Icons.Outlined.Settings",
    "DetailScreen.ACCESS -> SecurityCenterScreen(",
):
    if expected not in cleaner_app and expected not in device_center:
        errors.append(f"missing Phase-2 navigation invariant: {expected}")

# Faz 5: no gradients and no navy pages; Home tokens map to the Lime/black palette.
for expected in ("val Page = Lime", "val Surface = Black"):
    if expected not in home_tokens:
        errors.append(f"missing Home visual token: {expected}")
for kotlin_file in (ROOT / "app/src/main/java").rglob("*.kt"):
    gradient_source = kotlin_file.read_text(encoding="utf-8")
    if re.search(r"Brush\.(linear|vertical|horizontal|radial|sweep)Gradient", gradient_source):
        errors.append(f"gradients are removed in the Faz 5 design: {kotlin_file.relative_to(ROOT)}")

for expected in (
    "data class CleanupHistorySnapshot",
    "totalDeletedBytes",
    "lastDeletedBytes",
    'PREFS_NAME = "cleanup_history_v1"',
):
    if expected not in cleanup_history_store:
        errors.append(f"missing verified cleanup-history invariant: {expected}")

for expected in (
    "cleanupHistoryStore",
    "recordCleanupHistory",
):
    if expected not in view_model:
        errors.append(f"missing cleanup proof-layer ViewModel invariant: {expected}")

if not re.search(
    r"val\s+cleanupHistory\s*:\s*CleanupHistorySnapshot\s*=\s*CleanupHistorySnapshot\(\)",
    view_model,
):
    errors.append(
        "missing typed cleanupHistory: CleanupHistorySnapshot ViewModel state invariant"
    )

for forbidden in (
    "DashboardToolTile(",
    "DeepCleanPromo(",
    "DashboardDeepCleanRow(",
    "onOpenProfile:",
    "onDeepClean:",
    "onJunk:",
    "onMedia:",
):
    if forbidden in dashboard:
        errors.append(f"duplicated/obsolete Home UI remains: {forbidden}")

for forbidden in (
    "R.string.sponsored",
    "premium",
    "Premium",
):
    if forbidden in dashboard or forbidden in home_components:
        errors.append(f"Home must not fake a premium/sponsored product surface: {forbidden}")


# ------------------------------------------------------------------
# Alpha4 cache UX + runtime-speed invariants.
# ------------------------------------------------------------------
for expected in (
    "CacheManagerHero(",
    "CacheSystemActionCard(",
    "CacheAppRow(",
    "AppCacheActionSheet(",
    "AsyncAppIcon(",
    "cache_modern_individual_steps",
):
    if expected not in app_cache_ui:
        errors.append(f"missing alpha4 cache-manager UI invariant: {expected}")

if "internal fun AppCacheManagerScreen(" in device_center:
    errors.append("legacy AppCacheManagerScreen must not remain inside DeviceCenterScreen")

for expected in (
    "onOpenAppDetails: (String) -> Unit",
    "onOpenAppDetails = onOpenAppDetails",
):
    if expected not in cleaner_app:
        errors.append(f"missing per-app cache settings routing: {expected}")

for expected in (
    "Settings.ACTION_APPLICATION_DETAILS_SETTINGS",
    "appDetailsLauncher",
    "onOpenAppDetails = ::openAppCacheSettings",
):
    if expected not in main_activity:
        errors.append(f"missing alpha4 app-details/speed activity invariant: {expected}")

for expected in (
    "DeviceRefreshSnapshot",
    "deviceRefreshJob",
    "lastDeviceRefreshAt",
    "DEVICE_REFRESH_INTERVAL_MILLIS = 1_500L",
    "coroutineScope",
    "async(Dispatchers.Default)",
    "WHATSAPP_COMPLETION_DELAY_MILLIS = 80L",
):
    if expected not in view_model:
        errors.append(f"missing alpha4 ViewModel speed invariant: {expected}")

scan_start = view_model.find("    fun scan(focus: ScanFocus = ScanFocus.SMART) {")
scan_end = view_model.find("    fun scanWhatsAppLibrary() {", scan_start)
if scan_start >= 0 and scan_end > scan_start:
    scan_section = view_model[scan_start:scan_end]
    if "refreshDeviceState()" in scan_section:
        errors.append("scan() must not repeat a device refresh before storage traversal")
    if "refreshInstalledApps()" in scan_section:
        errors.append("Smart Scan must not eagerly load the full App Manager list")
else:
    errors.append("unable to inspect scan() speed invariant section")

if "val usageAccessGranted = hasUsageAccess()" not in repository:
    errors.append("installedAppsSnapshot must cache Usage Access state once per refresh")

# ------------------------------------------------------------------
# Legal/resource truthfulness and translation parity.
# ------------------------------------------------------------------
default_strings_path = ROOT / "app/src/main/res/values/strings.xml"
tr_strings_path = ROOT / "app/src/main/res/values-tr/strings.xml"
default_strings = default_strings_path.read_text(encoding="utf-8")
tr_strings = tr_strings_path.read_text(encoding="utf-8")

for required_name in (
    # Faz 4: in-app legal texts for 2.0 (no ads, no internet, Google Play purchases).
    "privacy_policy_body_v200",
    "terms_of_service_body_v200",
    "about_app_body_v050",


    "cache_modern_total_label",
    "cache_modern_individual_steps",
    "cache_modern_safety_note",
    "cleanup_result_system_cache_title",
    "result_cache_cleared",
    "cleanup_result_system_cache_unmeasured",
    "cleanup_result_app_cache_title",
    "message_individual_cache_no_change",
):
    if f'name="{required_name}"' not in default_strings:
        errors.append(f"missing default legal/ad resource: {required_name}")
    if f'name="{required_name}"' not in tr_strings:
        errors.append(f"missing Turkish legal/ad resource: {required_name}")

obsolete_resource_names = {
    "privacy_policy_body",
    "terms_of_service_body",
    "about_app_body",
    "memory_optimizer",
    "memory_optimizer_subtitle",
    "memory_optimizing",
    "message_memory_optimized",
    "message_memory_optimized_stable",
    "ram_booster_title",
    "ram_booster_subtitle",
    "ram_release_action",
    "ram_optimize_action",
    "ram_optimizer_policy_note",
    "ram_optimizer_subtitle_v050",
    "ram_optimizer_title_v050",
    "honest_memory_note",
    "memory_tools_quick",
    "memory_tools_quick_subtitle",
    "dashboard_ram_optimizer_subtitle",
    "dashboard_ram_available_now",
    "dashboard_ram_optimize_action",
    "dashboard_ram_optimizing",
    "dashboard_ram_optimizer_subtitle_v0515",
    "dashboard_ram_pressure_warning_v0515",
    "ram_result_title",
    "ram_result_app_released",
    "ram_result_available_gain",
    "ram_result_stable",
    "ram_result_available_ram",
    "ram_result_app_memory",
    "ram_result_before",
    "ram_result_after",
    "ram_result_measured_note",
    "ram_result_done",
    "ram_result_rebuildable_released_title_v0515",
    "ram_result_rebuildable_released_v0515",
    "ram_result_measured_note_v0515",
}
for strings_path in (ROOT / "app/src/main/res").glob("values*/strings.xml"):
    body = strings_path.read_text(encoding="utf-8")
    for resource_name in obsolete_resource_names:
        if f'name="{resource_name}"' in body:
            errors.append(
                f"obsolete legal/RAM resource remains in {strings_path.relative_to(ROOT)}: {resource_name}"
            )
    for stale_copy in (
        "before the measured result",
        "ölçülen sonuçtan önce",
        "Android’s system picker",
        "Android’in sistem seçicisi",
    ):
        if stale_copy in body:
            errors.append(
                f"stale/misleading copy remains in {strings_path.relative_to(ROOT)}: {stale_copy}"
            )

# 2.0: no ads, so no ad disclosure, ad-free offer or ad privacy text remains,
# and the in-app privacy/terms texts no longer describe an ad SDK.
for strings_path in (ROOT / "app/src/main/res").glob("values*/strings.xml"):
    body = strings_path.read_text(encoding="utf-8")
    for resource_name in (
        "smart_cleanup_ad_notice",
        "ad_label",
        "ad_privacy_preferences",
        "rewarded_ad_title",
        "rewarded_ad_subtitle",
        "rewarded_ad_earned",
        "rewarded_ad_unavailable",
        "ad_free_card_title",
        "ad_free_card_sub",
        "ad_free_offer_bar",
        "ad_free_offer_watch",
        "ad_free_left",
    ):
        if f'name="{resource_name}"' in body:
            errors.append(f"ad resource remains in {strings_path.relative_to(ROOT)}: {resource_name}")
    if "Google Mobile Ads" in body or "Iklan Seluler Google" in body:
        errors.append(f"in-app legal text still describes the ad SDK: {strings_path.relative_to(ROOT)}")
if "RAM Optimization releases" in default_strings or "RAM Optimizasyonu" in tr_strings:
    errors.append("Terms/resources must not describe the removed RAM Optimizer feature")
for expected in (
    'name="legal_contact"',
    # Converted (Faz 4): the 2.0 privacy text — local history, the 7-day Trash,
    # no internet, purchases through Google Play.
    "Settings and history stay in local app storage",
    "Most cleaned files wait 7 days in the app’s Trash",
    "cannot be restored",
    "has no internet permission",
    "Google Play > Subscriptions",
):
    if expected not in default_strings:
        errors.append(f"missing English privacy/contact invariant: {expected}")
for expected in (
    'name="legal_contact"',
    "Ayarlar ve geçmiş",
    "7 gün uygulamanın Çöp kutusunda bekler",
    "geri alınamaz",
    "internet izni yoktur",
    "Google Play > Abonelikler",
):
    if expected not in tr_strings:
        errors.append(f"missing Turkish privacy/contact invariant: {expected}")
for expected in (
    "BuildConfig.SUPPORT_EMAIL.trim()",
    "R.string.legal_contact",
):
    if expected not in device_center:
        errors.append(f"in-app legal contact is not build-bound: {expected}")

for legal_document in (
    "PRIVACY_POLICY_EN.md",
    "PRIVACY_POLICY_TR.md",
    "TERMS_OF_SERVICE_EN.md",
    "TERMS_OF_SERVICE_TR.md",
):
    legal_body = read(legal_document)
    for expected in ("MrZekai", "{{SUPPORT_EMAIL}}"):
        if expected not in legal_body:
            errors.append(f"{legal_document} is missing publication invariant: {expected}")
# Faz 4.2: 2.0 legal documents — no ad SDK wording; Google Play purchases and cancel path.
for legal_document, cancel_path in (
    ("PRIVACY_POLICY_EN.md", "Google Play > Subscriptions"),
    ("PRIVACY_POLICY_TR.md", "Google Play > Abonelikler"),
    ("TERMS_OF_SERVICE_EN.md", "Google Play > Subscriptions"),
    ("TERMS_OF_SERVICE_TR.md", "Google Play > Abonelikler"),
):
    legal_body = read(legal_document)
    for banned in ("AdMob", "Mobile Ads", "advertising ID", "Advertising ID", "reklam kimliği", "User Messaging Platform"):
        if banned in legal_body:
            errors.append(f"{legal_document} still mentions ads: {banned}")
    if cancel_path not in legal_body:
        errors.append(f"{legal_document} must give the cancel path: {cancel_path}")
for privacy_document in ("PRIVACY_POLICY_EN.md", "PRIVACY_POLICY_TR.md"):
    privacy_body = read(privacy_document)
    if "retention" not in privacy_body.lower() and "saklama" not in privacy_body.lower():
        errors.append(f"{privacy_document} is missing a retention/deletion section")

# English/Turkish key parity and Kotlin compile-resource guard.
default_names = {node.attrib["name"] for node in ET.parse(default_strings_path).getroot().findall("string")}
tr_names = {node.attrib["name"] for node in ET.parse(tr_strings_path).getroot().findall("string")}
if default_names != tr_names:
    if missing := sorted(default_names - tr_names):
        errors.append(f"Turkish translations missing keys: {missing}")
    if extra := sorted(tr_names - default_names):
        errors.append(f"default translations missing keys: {extra}")

kotlin_refs: dict[str, set[str]] = {}
for kotlin_file in (ROOT / "app/src/main/java").rglob("*.kt"):
    source = kotlin_file.read_text(encoding="utf-8")
    for resource_name in re.findall(r"R\.string\.([A-Za-z0-9_]+)", source):
        kotlin_refs.setdefault(resource_name, set()).add(str(kotlin_file.relative_to(ROOT)))
for resource_name in sorted(set(kotlin_refs) - default_names):
    locations = ", ".join(sorted(kotlin_refs[resource_name]))
    errors.append(f"Kotlin references missing default R.string.{resource_name}: {locations}")

# ------------------------------------------------------------------
# Existing key feature UI must remain intact.
# ------------------------------------------------------------------
smart_results = read("app/src/main/java/com/mrzekai/depoakilli/ui/SmartCleanResultsScreen.kt")
cleanup_plan_ui = read("app/src/main/java/com/mrzekai/depoakilli/ui/smart/CleanupPlanScreen.kt")
preview_sheet_ui = read("app/src/main/java/com/mrzekai/depoakilli/ui/smart/SelectedItemsPreviewSheet.kt")
delete_confirm_ui_all = read("app/src/main/java/com/mrzekai/depoakilli/ui/common/DeleteConfirmDialog.kt") + read(
    "app/src/main/java/com/mrzekai/depoakilli/ui/common/GroupedDeleteConfirm.kt"
)
# Faz 5: the plan is split into Home (giant figure, safe clean, "easy part
# done") and the findings list (T5.4: rows, start with the biggest, system
# steps). The same invariants are checked on the new surfaces.
clean_tab_ui = read("app/src/main/java/com/mrzekai/depoakilli/ui/CleanTab.kt")
for expected in ("fun findingsRows(", "plan-ask-card", "plan-system-cache", "plan-kept-note"):
    if expected not in cleanup_plan_ui:
        errors.append(f"missing cleanup plan invariant: {expected}")
for expected in ("state.planFigures()", "HomeLogic.mode(", "DeleteConfirmDialog("):
    if expected not in clean_tab_ui:
        errors.append(f"missing Home plan invariant: {expected}")
for expected in ("ModalBottomSheet", "plan_preview_cloud", "plan_preview_whatsapp", "onRemoveItem"):
    if expected not in preview_sheet_ui:
        errors.append(f"missing single-confirmation preview invariant: {expected}")
# Faz 5D (D2): Home confirms through the grouped confirmation, which hands
# back exactly the ticked ids (groups can be unticked and opened).
if "onConfirm = { ids ->" not in clean_tab_ui or "GroupedDeleteConfirm(" not in delete_confirm_ui_all:
    errors.append("Smart plan must confirm through the grouped confirmation")
for expected in (
    "DeleteConfirmDialog(",
    "StorageDetailPage",
    "FilePreviewDialog",
    "MediaPreviewContent(",
    "LazyVerticalGrid(",
    "smartCategoryReview",
):
    if expected not in smart_results and expected not in view_model:
        errors.append(f"missing Smart Clean/review invariant: {expected}")

# T2.3: one delete confirmation and one media preview/thumbnail path.
delete_confirm_ui = read("app/src/main/java/com/mrzekai/depoakilli/ui/common/DeleteConfirmDialog.kt")
for expected in ("confirm_trash_title", "confirm_see_files", "confirm_yes_clean", "R.string.cancel", "confirm_trash_body", "confirm_split_permanent", "confirm_split_trash", "confirm_permanent_action", "PillStyle.WHITE"):
    if expected not in delete_confirm_ui:
        errors.append(f"missing shared delete confirmation invariant: {expected}")
media_preview_ui = read("app/src/main/java/com/mrzekai/depoakilli/ui/media/FilePreviewDialog.kt")
media_thumbnails = read("app/src/main/java/com/mrzekai/depoakilli/ui/media/MediaThumbnails.kt")
if "ExoPlayer.Builder" not in media_preview_ui or "MediaPlayer" in media_preview_ui:
    errors.append("audio and video previews must share the ExoPlayer path")
if "override fun sizeOf" not in media_thumbnails:
    errors.append("thumbnail cache must be sized in bytes")
for kotlin_file in (ROOT / "app/src/main/java").rglob("*.kt"):
    source = kotlin_file.read_text(encoding="utf-8")
    if kotlin_file.name not in {"MediaThumbnails.kt"} and ("LruCache<" in source or "BitmapFactory.decodeFile" in source):
        errors.append(f"thumbnail decoding/caching must go through MediaThumbnails: {kotlin_file.relative_to(ROOT)}")

whatsapp_ui = read("app/src/main/java/com/mrzekai/depoakilli/ui/WhatsAppCleanerScreen.kt")
for expected in (
    "WhatsAppHeroCard",
    "WhatsAppGroupSection",
    "WhatsAppPreviewDialog",
    "DeleteConfirmDialog(",
    "MediaPreviewContent(",

):
    if expected not in whatsapp_ui:
        errors.append(f"missing WhatsApp review invariant: {expected}")

premium_tools = read("app/src/main/java/com/mrzekai/depoakilli/ui/PremiumCleanerToolScreen.kt")
for expected in (
    "PremiumCleanerToolScreen",
    "DeleteConfirmDialog(",
    "MediaPreviewContent(",
):
    if expected not in premium_tools:
        errors.append(f"missing premium cleaner review invariant: {expected}")


# ------------------------------------------------------------------
# Alpha9 Core UX: return context, truthful ads, targeted tools,
# screenshots, analyzer drill-down, and real ANALYZE snapshots.
# ------------------------------------------------------------------
clean_models_alpha9 = read("app/src/main/java/com/mrzekai/depoakilli/model/CleanModels.kt")

for expected in (
    "SCREENSHOTS,",
    "ScanFocus.SCREENSHOTS",
):
    if expected not in clean_models_alpha9 and expected not in repository:
        errors.append(f"missing alpha9 Screenshots invariant: {expected}")

for expected in (

    "ScanFocus.DUPLICATES",
    "SuggestionTool.DUPLICATES",
):
    if expected not in device_center:
        errors.append(f"missing alpha9 Tools UX invariant: {expected}")

junk_start = repository.find("ScanFocus.JUNK -> {")
junk_end = repository.find("ScanFocus.DUPLICATES", junk_start)
downloads_start = repository.find("ScanFocus.DOWNLOADS -> {")
downloads_end = repository.find("fun ageDays(", downloads_start)
if junk_start < 0 or junk_end <= junk_start or downloads_start < 0 or downloads_end <= downloads_start:
    errors.append("unable to inspect alpha10 Junk/Downloads partition")
else:
    junk_section = repository[junk_start:junk_end]
    downloads_section = repository[downloads_start:downloads_end]
    if "StoragePathRules.isDownloadPath(file.relativePath)" not in junk_section:
        errors.append("Junk must exclude the shared Download-path matcher")
    if "StoragePathRules.isDownloadPath(file.relativePath)" not in downloads_section:
        errors.append("Downloads must include the same shared Download-path matcher")

if "ScanFocus.SCREENSHOTS -> aiEngine.assessFocusedScreenshot(file)" not in repository:
    errors.append("dedicated Screenshots tool must use the conservative focused policy")

for expected in (
    "val recordsStorageChange = comprehensive || focus == ScanFocus.ANALYZE",
    "if (recordsStorageChange)",
    "withContext(Dispatchers.Default) { repository.hasUsageAccess() }",
    "                    recordsStorageChange &&\n",
):
    if expected not in view_model:
        errors.append(f"ANALYZE must create a real Storage Change snapshot: {expected}")

for expected in (
    "onAnalyze: () -> Unit",
    "storage_change_create_baseline",
    "storage_change_analysis_scope",
):
    if expected not in storage_change_screen:
        errors.append(f"missing in-place Storage Change analysis invariant: {expected}")

for expected in (
    "onReviewType: (StorageFileType) -> Unit",
    "storage_analyzer_review_action",
):
    if expected not in storage_analyzer:
        errors.append(f"missing Analyzer drill-down invariant: {expected}")

for forbidden in (
    "onClean:",
    "cleanupInProgress",
):
    if forbidden in storage_analyzer:
        errors.append(f"Analyzer must remain read-only in alpha9: {forbidden}")

for expected in (
    "val returnScreen = detailScreen",
    "val returnTabIndex = selectedTabIndex",
    "returnScreen == DetailScreen.WHATSAPP",
    "returnTabIndex == AppTab.TOOLS.ordinal",
    "detailScreen = DetailScreen.CLEAN_RESULTS",
):
    if expected not in cleaner_app:
        errors.append(f"cleanup result must return to its real source surface: {expected}")

if "onPrepareWhatsAppCleanup { changed ->" in cleaner_app:
    errors.append("WhatsApp cleanup must not navigate Home before the measured result")

for expected in (
    "state.scanFocus == ScanFocus.ANALYZE && state.storageReview.type != null",
    "onReviewType = { type -> onOpenStorageReview(type, false) }",
    # Screenshots and every other tool focus route to the tool screen (T3.1).
    "Every remaining focus is a tool scan",
):
    if expected not in cleaner_app:
        errors.append(f"missing alpha9 CleanerApp routing invariant: {expected}")

for expected in (
    "ScanFocus.SCREENSHOTS -> ToolVisualConfig",
    "R.string.screenshots_tool_subtitle",
):
    if expected not in premium_tools:
        errors.append(f"missing Screenshots premium-tool UX invariant: {expected}")

if "R.string.storage_analyzer_action_hint" in smart_results:
    errors.append("destructive storage review must not use the read-only Analyzer resource prefix")

for required_copy in (
    "Find exact duplicates verified by content; one original is always kept",
    "Measure real Android-reported cache per app and verify the actual reduction after cleanup",
):
    if required_copy not in default_strings:
        errors.append(f"missing alpha9 English product-truth copy: {required_copy}")

for required_copy in (
    "İçeriği doğrulanmış birebir kopyaları bul; her grupta bir orijinal her zaman korunur",
):
    if required_copy not in tr_strings:
        errors.append(f"missing alpha9 Turkish product-truth copy: {required_copy}")


# ------------------------------------------------------------------
# Alpha10 release-safety
# ------------------------------------------------------------------
storage_path_rules = read("app/src/main/java/com/mrzekai/depoakilli/data/StoragePathRules.kt")
ai_engine = read("app/src/main/java/com/mrzekai/depoakilli/data/AiCleaningEngine.kt")
duplicate_policy = read("app/src/main/java/com/mrzekai/depoakilli/data/DuplicatePolicy.kt")
whatsapp_classifier = read("app/src/main/java/com/mrzekai/depoakilli/data/WhatsAppMediaClassifier.kt")

for expected in (
    "Normalizer.Form.NFD",
    "lowercase(Locale.ROOT)",
    "combiningMarks",
    ".replace('ı', 'i')",
    '"/download/"',
    '"/downloads/"',
    '"/indirilen/"',
    '"/indirilenler/"',
    "fun isDownloadPath(path: String)",
):
    if expected not in storage_path_rules:
        errors.append(f"missing alpha10 locale-stable path invariant: {expected}")

for expected in (
    "StoragePathRules.isDownloadPath(file.relativePath)",
    "StoragePathRules.normalizePath(file.relativePath)",
    "StoragePathRules.normalizeText(file.mimeType)",
    "typedFiles.size",
):
    if expected not in repository:
        errors.append(f"missing alpha10 repository path/review invariant: {expected}")

for expected in (
    "StoragePathRules.normalizePath(file.relativePath)",
    "StoragePathRules.normalizeText(file.name)",
    "StoragePathRules.isDownloadPath(file.relativePath)",
    "fun assessFocusedScreenshot(file: IndexedFile)",
    "R.string.reason_screenshot_review",
    'path.contains("/screenshots/")',
    'path.contains("/screenshot/")',
):
    if expected not in ai_engine:
        errors.append(f"missing closed-test AI matching invariant: {expected}")
if "FOCUSED_SCREENSHOT_DAYS" in ai_engine:
    errors.append("Dedicated Screenshots tool must not age-filter accessible screenshots")
if ".lowercase()" in ai_engine:
    errors.append("AiCleaningEngine must not use locale-sensitive lowercase()")

for expected in (
    "StoragePathRules.isWhatsAppPath(relativePath)",
    "storageReviewGeneration",
    "val reviewGeneration = ++storageReviewGeneration",
    "reviewGeneration == storageReviewGeneration",
    "loading = true",
    "scannedFileCount = immediateItems.size",
    "storageReviewJob?.cancel()",
    "summary = if (focus == ScanFocus.ANALYZE)",
):
    if expected not in view_model:
        errors.append(f"missing alpha10 ViewModel safety invariant: {expected}")

if "review.loading && review.items.isEmpty()" not in smart_results:
    errors.append("Storage Review previews must remain visible while background expansion loads")
path_rules = read("app/src/main/java/com/mrzekai/depoakilli/data/StoragePathRules.kt")
whatsapp_path_rule = path_rules.split("fun isWhatsAppPath(path: String)", 1)[-1].split("fun isProtectedUserDataPath", 1)[0]
if ("StoragePathRules.isWhatsAppPath(relativePath)" not in smart_results or
        "fun isWhatsAppPath(path: String)" not in path_rules or
        "val normalized = normalizePath(path)" not in whatsapp_path_rule):
    errors.append("Smart review WhatsApp path matching must be locale-stable")

for expected in (
    "onSystemDismiss: () -> Unit",
    "onDone: () -> Unit",
    "onDismissRequest = onSystemDismiss",
    "dismissOnClickOutside = false",
    "onClick = onDone,",
    "Spacer(Modifier.height(24.dp))",
):
    if expected not in cleanup_dialog:
        errors.append(f"missing alpha10 result-dialog safety invariant: {expected}")

# v41 accidental-click safety (2.0: no result ad; the check stays so no
# load-dependent layout shift can come back).
if "if (resultAdPresented) {" in cleanup_dialog:
    errors.append(
        "result-dialog ad/action separation must not be conditional on the ad "
        "having loaded (accidental-click layout shift)"
    )

system_start = cleaner_app.find("onSystemDismiss = {")
done_start = cleaner_app.find("onDone = {", system_start)
if system_start < 0 or done_start <= system_start:
    errors.append("Cleanup result must expose separate system-dismiss and Done handlers")
else:
    if "onCleanupResultDismissed()" in cleaner_app[system_start:done_start]:
        errors.append("Back/system dismissal must not run the Done flow")
    if "onCleanupResultDismissed()" not in cleaner_app[done_start:done_start + 1300]:
        errors.append("Only explicit Done may run the post-cleanup refresh")

for expected in (
    "StoragePathRules.normalizeText(mimeType)",
    "StoragePathRules.normalizeText(name)",
    "StoragePathRules.normalizePath(relativePath)",
):
    if expected not in whatsapp_classifier:
        errors.append(f"WhatsApp classifier must use stable matching: {expected}")

if "StoragePathRules.normalizePath(file.relativePath)" not in duplicate_policy:
    errors.append("Duplicate original-path policy must use stable path normalization")

if "Tüm erişilebilir ekran görüntülerini" not in tr_strings:
    errors.append("Turkish Screenshots copy must disclose all-accessible review behavior")
if "Review all accessible screenshots" not in default_strings:
    errors.append("English Screenshots copy must disclose all-accessible review behavior")
if "hiçbir öğe otomatik seçilmez" not in tr_strings:
    errors.append("Turkish Screenshots copy must disclose that nothing is preselected")
if "nothing is preselected" not in default_strings:
    errors.append("English Screenshots copy must disclose that nothing is preselected")

# ------------------------------------------------------------------
# Release-readiness / slim-QA contract.
workflow_alpha11 = read(".github/workflows/android-ci.yml")
# ------------------------------------------------------------------
for expected in (
    'create("qa") {',
    'isDebuggable = false',
    'isMinifyEnabled = true',
    'isShrinkResources = true',
    'getDefaultProguardFile("proguard-android-optimize.txt")',
):
    if expected not in build_file:
        errors.append(f"missing alpha11 slim-QA/build invariant: {expected}")
if "implementation(libs.androidx.compose.ui.tooling.preview)" in build_file:
    errors.append("unused Compose tooling-preview dependency must not be packaged")
for expected in (
    "assembleQa",
    "scripts/verify-qa-apk.sh",
    "app/build/outputs/apk/qa/app-qa.apk",
):
    if expected not in workflow_alpha11:
        errors.append(f"missing alpha11 slim-QA CI invariant: {expected}")

# ------------------------------------------------------------------
# Play closed-test build and binary gates.
# ------------------------------------------------------------------
closed_test_workflow = read(".github/workflows/closed-test-build.yml")
for expected in (
    "Play Closed Test AAB + APK",
    "bundleClosedTest",
    "assembleClosedTest",
    "lintClosedTest",
    "scripts/verify-closed-test-binaries.sh",
    "SmartCleaner-PLAY-CLOSED-TEST-AAB-v${{ env.VERSION_CODE }}",
    "SmartCleaner-CLOSED-TEST-APK-v${{ env.VERSION_CODE }}",
    "SmartCleaner-ClosedTest-Diagnostics-v${{ env.VERSION_CODE }}",
    "SmartCleaner-ClosedTest-v${{ env.VERSION_CODE }}.aab",
    "SUPPORT_EMAIL",
):
    if expected not in closed_test_workflow:
        errors.append(f"missing Play closed-test workflow invariant: {expected}")

closed_test_verifier = read("scripts/verify-closed-test-binaries.sh")
for expected in (
    "com.mrzekai.depoakilli",
    "EXPECTED_VERSION_NAME",
    "versionCode='$EXPECTED_VERSION_CODE'",
    # 2.0: the binary gate proves the ad SDK is absent and Billing present.
    "fail \"$label contains an AdMob id\"",
    "com.google.android.gms.permission.AD_ID",
    "Lcom/google/android/gms/ads/",
    "com.android.vending.BILLING",
    "android.permission.FOREGROUND_SERVICE",
    "androidx.work.impl.foreground.SystemForegroundService",
    "androidx.compose.ui.tooling.PreviewActivity",
    "AAB and APK are not signed by the same Play upload certificate",
    "Play upload certificate differs from v45",
    "PLAY_CLOSED_TEST_BINARY_GATE_PASS",
):
    if expected not in closed_test_verifier:
        errors.append(f"missing Play closed-test binary invariant: {expected}")

release_workflow = read(".github/workflows/release-aab.yml")
for expected in (
    "Play Production AAB + APK",
    "SUPPORT_EMAIL",
    "testDebugUnitTest",
    "lintRelease",
    "bundleRelease assembleRelease",
    "scripts/verify-release-aab.sh",
    "SmartCleaner-PLAY-PRODUCTION-AAB-v${{ env.VERSION_CODE }}",
    "SmartCleaner-PRODUCTION-APK-v${{ env.VERSION_CODE }}",
):
    if expected not in release_workflow:
        errors.append(f"missing production workflow invariant: {expected}")
if "ADMOB" in release_workflow:
    errors.append("production workflow must not pass AdMob secrets (2.0 has no ads)")

release_verifier = read("scripts/verify-release-aab.sh")
for expected in (
    "versionCode='$EXPECTED_VERSION_CODE'",
    "e15e1d31ea6dda44c7f8333eabdc9f4a4d0e9d8feeb9f321958b496edf4f4afd",
    "fail \"$label contains an AdMob id\"",
    "com.google.android.gms.permission.AD_ID",
    "Lcom/google/android/gms/ads/",
    "com.android.vending.BILLING",
    "RELEASE_BINARY_GATE_PASS",
):
    if expected not in release_verifier:
        errors.append(f"missing production binary gate: {expected}")

release_environment = read("scripts/validate-release-env.sh")
for expected in ("SUPPORT_EMAIL", "ANDROID_KEYSTORE_BASE64"):
    normalized = "KEYSTORE_BASE64" if expected == "ANDROID_KEYSTORE_BASE64" else expected
    if normalized not in release_environment:
        errors.append(f"release environment validator is missing: {expected}")

# ------------------------------------------------------------------
# QA signing + CI contract.
# ------------------------------------------------------------------
qa_keystore = ROOT / "keystore/depoakilli-ci-qa.jks"
if qa_keystore.is_file():
    digest = hashlib.sha256(qa_keystore.read_bytes()).hexdigest()
    if digest != "d6e453480cd6e99fb7bbfd7192eef1719328979f09d6dba383249dbc46b5eac8":
        errors.append("QA keystore bytes changed; update-signing continuity would break")

workflow = read(".github/workflows/android-ci.yml")
for expected in (
    "actions/checkout@v7",
    "actions/setup-java@v5",
    "gradle/actions/setup-gradle@v6",
    "run: ./gradlew --stacktrace testDebugUnitTest",
    "run: ./gradlew --stacktrace lintDebug",
    "assembleQa",
    "Verify stable test signing certificate",
):
    if expected not in workflow:
        errors.append(f"missing CI invariant: {expected}")

phase_check = workflow.split("  full-checks:", 1)
if len(phase_check) != 2 or not all(
    expected in phase_check[1]
    for expected in ("./gradlew --stacktrace test", "./gradlew --stacktrace lint")
):
    errors.append("full-checks CI must run full test and lint tasks")
if len(phase_check) == 2 and ("ANDROID_KEYSTORE" in phase_check[1] or "head.ref ==" in phase_check[1]):
    errors.append("full-checks CI must run on every PR without the production upload key")

qa_signing_verifier = read("scripts/verify-qa-signing.sh")
for expected in ("apksigner", "apksigner.bat", "apksigner.exe"):
    if expected not in qa_signing_verifier:
        errors.append(f"QA signing verifier is missing cross-platform tool support: {expected}")

# ------------------------------------------------------------------
# v41 build-environment contract.
#
# Root cause of the v41 BUILD FAILED: Gradle 8.13 embeds Kotlin 2.0.21, whose
# bundled IntelliJ JavaVersion parser rejects Java 25+ while compiling
# settings.gradle.kts ("IllegalArgumentException: 25.0.4"). The daemon must run
# on Java 17 regardless of which JVM launched the wrapper.
# ------------------------------------------------------------------
daemon_jvm = read("gradle/gradle-daemon-jvm.properties")
if "toolchainVersion=17" not in daemon_jvm:
    errors.append("Gradle daemon must be pinned to the Java 17 toolchain")

settings_file = read("settings.gradle.kts")
for expected in (
    "JavaVersion.current()",
    "feature in 17..24",
):
    if expected not in settings_file:
        errors.append(f"missing build-JDK guard invariant: {expected}")

bootstrap = read("scripts/bootstrap-local-env.sh")
for expected in ("local.properties", "ANDROID_HOME", "cygpath -m"):
    if expected not in bootstrap:
        errors.append(f"clean-clone bootstrap is missing: {expected}")
if "sdk.dir=C:" in bootstrap or "/Users/" in bootstrap.replace("$HOME/Users", ""):
    errors.append("bootstrap script must not hard-code a personal SDK path")

gradle_properties = read("gradle.properties")
if "org.gradle.java.home" in gradle_properties:
    errors.append("gradle.properties must not pin a machine-specific JDK path")
for expected in (
    "org.gradle.jvmargs=-Xmx2g -Xss768k",
    "org.gradle.parallel=false",
    "org.gradle.workers.max=2",
    "kotlin.daemon.jvmargs=-Xmx768m -Xss768k",
):
    if expected not in gradle_properties:
        errors.append(f"missing memory-safe Gradle invariant: {expected}")

gitignore = read(".gitignore")
if "local.properties" not in gitignore:
    errors.append("local.properties must stay git-ignored")

# ------------------------------------------------------------------
# v41 destructive-path safety.
# ------------------------------------------------------------------
for expected in (
    "visitedDirectoryPaths",
    "visitedFilePaths",
    "canonicalPathOf",
    "canonicalPathWithinRoot",
    "isDeletableSharedStorageFile",
):
    if expected not in repository:
        errors.append(f"missing v41 storage-safety invariant: {expected}")

delete_start = repository.find("    fun removeFile(")
if delete_start < 0:
    errors.append("removeFile is missing")
else:
    delete_section = repository[delete_start:delete_start + 1400]
    if "isDeletableSharedStorageFile(file, roots)" not in delete_section:
        errors.append("direct file deletion must be confined to shared storage roots")

for expected in (
    "ioStorageSnapshot()",
    "ioOwnCacheBytes()",
    "CancellationException",
):
    if expected not in view_model:
        errors.append(f"missing v41 ViewModel main-thread/cancellation invariant: {expected}")

for forbidden in (
    "= repository.storageSnapshot()",
    "repository.ownCacheSize(),",
):
    if forbidden in view_model.replace(
        "withContext(Dispatchers.IO) { repository.storageSnapshot() }", ""
    ).replace("async(Dispatchers.IO) { repository.ownCacheSize() }", ""):
        errors.append(
            f"storage/cache probing must stay off the main dispatcher: {forbidden}"
        )

# Debug and the external-test QA build must not share an applicationId.
if 'applicationIdSuffix = ".debug"' not in build_file:
    errors.append("debug build type must use its own .debug applicationId suffix")
if build_file.count('applicationIdSuffix = ".qa"') != 1:
    errors.append("exactly one build type may claim the .qa applicationId suffix")

# ------------------------------------------------------------------
# v45 QA-report safety contract (QA v43, 27 Sep 2026).
# ------------------------------------------------------------------
if "fun isSystemMarkerFile(name: String)" not in storage_path_rules or 'normalizeText(name.trim()).startsWith(".")' not in storage_path_rules:
    errors.append("hidden dot-files must be recognised by StoragePathRules")
# V4: only Android's trash (.trashed-…) and unfinished writes (.pending-…) are
# exempt; every other dot-file is skipped by both indexers and refused at deletion.
if repository.count("StoragePathRules.isSkippedHiddenFile(") < 2 or repository.count("StoragePathRules.isSystemMarkerFile(") < 1:
    errors.append("marker files must be skipped by both indexers and refused at deletion")
if r'Regex("""^\.trashed-\d+-.+""")' not in storage_path_rules or r'Regex("""^\.pending-\d+-.+""")' not in storage_path_rules:
    errors.append("only the MediaStore .trashed-/.pending- patterns may be exempt from the dot-file rule")
if "recommended = isWhatsAppStatus" in ai_engine or "recommended = autoSelect" in ai_engine:
    errors.append("WhatsApp media and APK installers must never be preselected")
if "isStillImage(" not in ai_engine:
    errors.append("screen recordings must not be classified as screenshots")
if "summary.plan" not in smart_results or "plan.recommendedBytes" not in read("app/src/main/java/com/mrzekai/depoakilli/model/CleanModels.kt"):
    errors.append("Smart Clean headline must lead with the measured plan amount")
if "Modifier.width(92.dp)" in smart_results:
    errors.append("hero stats must use weighted columns (large-font overlap)")
if "premium_duplicates_kept_short" in premium_tools:
    errors.append("duplicate copies must not be labelled as the protected original")
if "BackHandler(enabled = activeDetail != null)" not in premium_tools:
    errors.append("system Back must close an open tool group first")
if "smartCategoryReview = null" not in view_model:
    errors.append("a new scan must close stale sub-lists")
if "app.systemApp" not in device_center or ".filterNot { it.systemApp }" not in smart_results:
    errors.append("system apps must not be offered for uninstall")
if "FLAG_ACTIVITY_NEW_DOCUMENT" not in main_activity or "Intent.createChooser(intent, getString(R.string.send_feedback))" not in main_activity:
    errors.append("rate/feedback external flows must return to the app / offer a chooser")
if "FeedbackDialog(" not in device_center:
    errors.append("feedback must show the support address in-app")

# T2.2 / T2.5: button text contrast and minimum text size are checked in source.
for kotlin_file in (ROOT / "app/src/main/java").rglob("*.kt"):
    source = kotlin_file.read_text(encoding="utf-8")
    relative = kotlin_file.relative_to(ROOT)
    if re.search(r"buttonColors\((?:[^()]|\([^()]*\))*?contentColor\s*=\s*Color\.White", source, re.S):
        errors.append(f"white text on a coloured button fails contrast; use ContrastTokens.OnBrightAction: {relative}")
    for size in re.findall(r"(?<![\w.])(\d+(?:\.\d+)?)\.sp", source):
        if float(size) < 12:
            errors.append(f"text below 12 sp in {relative}: {size}.sp")
            break
if "labelSmall = base.labelSmall.copy(fontSize = 12.sp" not in read("app/src/main/java/com/mrzekai/depoakilli/ui/theme/Theme.kt"):
    errors.append("Material labelSmall (11 sp) must be raised to 12 sp in the theme")

for strings_path in sorted((ROOT / "app/src/main/res").glob("values*/strings.xml")):
    names = [node.attrib.get("name") for node in ET.parse(strings_path).getroot()]
    duplicates = sorted({name for name in names if names.count(name) > 1})
    if duplicates:
        errors.append(f"duplicate resource names in {strings_path.parent.name}: {duplicates}")

# T2.7: sizes follow the phone's language through Formatter, with a root fallback.
byte_formatter_models = read("app/src/main/java/com/mrzekai/depoakilli/model/CleanModels.kt")
if "Formatter.formatShortFileSize" not in byte_formatter_models or "ByteFormatter.install(this)" not in read("app/src/main/java/com/mrzekai/depoakilli/DepoAkilliApplication.kt"):
    errors.append("ByteFormatter must use Formatter.formatShortFileSize with the app context installed at start")

if '"$progress%"' in read("app/src/main/java/com/mrzekai/depoakilli/ui/WhatsAppCleanerScreen.kt"):
    errors.append("WhatsApp progress percent must come from a string resource")
if "unicodeWrap" not in read("app/src/main/java/com/mrzekai/depoakilli/ui/common/BidiText.kt"):
    errors.append("paths and sizes must be bidi-wrapped for right-to-left languages")

# Audit 2.0 item 1 (was T3.6 "exclude device-specific state"): nothing is backed up or transferred.
if 'android:allowBackup="false"' not in read("app/src/main/AndroidManifest.xml"):
    errors.append('AndroidManifest must set android:allowBackup="false" (privacy policy: data stays on this device)')
BACKUP_DOMAINS = ("root", "file", "database", "sharedpref", "external", "device_root", "device_file", "device_database", "device_sharedpref")
for rules_name in ("backup_rules.xml", "data_extraction_rules.xml"):
    rules_root = ET.parse(ROOT / f"app/src/main/res/xml/{rules_name}").getroot()
    sections = [rules_root] if rules_name == "backup_rules.xml" else [rules_root.find("cloud-backup"), rules_root.find("device-transfer")]
    for section in sections:
        if section is None:
            errors.append(f"{rules_name} must have cloud-backup and device-transfer sections")
            continue
        if section.findall("include"):
            errors.append(f"{rules_name} must not include anything in backups")
        excluded = {(node.attrib.get("domain"), node.attrib.get("path")) for node in section.findall("exclude")}
        for domain in BACKUP_DOMAINS:
            if (domain, ".") not in excluded:
                errors.append(f"{rules_name} ({section.tag}) must exclude every domain: {domain}")

plural_sets = {}
for strings_path in sorted((ROOT / "app/src/main/res").glob("values*/strings.xml")):
    root = ET.parse(strings_path).getroot()
    plural_sets[strings_path.parent.name] = {node.attrib["name"] for node in root.findall("plurals")}
    for node in root.findall("plurals"):
        quantities = {item.attrib.get("quantity") for item in node.findall("item")}
        required_quantities = {
            "values-in": {"other"},
            "values-ru": {"one", "few", "many", "other"},
            "values-ar": {"zero", "one", "two", "few", "many", "other"},
        }.get(strings_path.parent.name, {"one", "other"})
        if not required_quantities.issubset(quantities):
            errors.append(f"plural {node.attrib['name']} in {strings_path.parent.name} needs {sorted(required_quantities)}")
default_plurals = plural_sets.get("values", set())
for folder, names in plural_sets.items():
    if names != default_plurals:
        errors.append(f"plural keys differ between values and {folder}: {sorted(names ^ default_plurals)}")
for kotlin_file in (ROOT / "app/src/main/java").rglob("*.kt"):
    source = kotlin_file.read_text(encoding="utf-8")
    for resource_name in re.findall(r"R\.plurals\.([A-Za-z0-9_]+)", source):
        if resource_name not in default_plurals:
            errors.append(f"Kotlin references missing R.plurals.{resource_name}: {kotlin_file.relative_to(ROOT)}")
for kotlin_file in (ROOT / "app/src/main/java").rglob("*.kt"):
    source = kotlin_file.read_text(encoding="utf-8")
    for resource_name in re.findall(r"R\.string\.([A-Za-z0-9_]+)", source):
        if resource_name in default_plurals:
            errors.append(f"{resource_name} is a plural; use pluralStringResource in {kotlin_file.relative_to(ROOT)}")

# T3.6: every workflow names its artifacts from the Gradle version.
for workflow in (".github/workflows/android-ci.yml", ".github/workflows/closed-test-build.yml", ".github/workflows/release-aab.yml"):
    workflow_text = read(workflow)
    if "Read app version from Gradle" not in workflow_text or "-v50" in workflow_text:
        errors.append(f"{workflow} must read the version from app/build.gradle.kts")
if "validate-translations.py" not in read(".github/workflows/android-ci.yml"):
    errors.append("android-ci.yml must run scripts/validate-translations.py")

# Audit 2.0 v64 item 7: logs never carry a file name or path, in any build;
# exceptions are logged as an error code, never their message or stack trace.
LOG_FORBIDDEN = re.compile(r"\b(path|absolutePath|canonicalPath|filePath|fileName|displayName|uri|Uri|message|localizedMessage|stackTrace|stackTraceToString)\b|\b(?:file|item|photo|original|output|temp|target|source|entry)\.name\b|File\(")
def _calls(text, opener):
    for m in re.finditer(opener, text):
        depth, i = 0, m.end() - 1
        while i < len(text):
            if text[i] == "(":
                depth += 1
            elif text[i] == ")":
                depth -= 1
                if depth == 0:
                    break
            i += 1
        yield m.start(), text[m.end():i]
def _top_level_commas(args):
    depth, count, quote = 0, 0, False
    for ch in args:
        if ch == '"':
            quote = not quote
        elif not quote and ch in "([{":
            depth += 1
        elif not quote and ch in ")]}":
            depth -= 1
        elif not quote and ch == "," and depth == 0:
            count += 1
    return count
for source in sorted((ROOT / "app/src").glob("*/java/**/*.kt")):
    if "/test/" in source.as_posix() or "/androidTest/" in source.as_posix():
        continue
    text = source.read_text(encoding="utf-8")
    rel = source.relative_to(ROOT).as_posix()
    for pos, args in _calls(text, r"\b(?:android\.util\.)?Log\.[vdiwe]\("):
        line = text.count("\n", 0, pos) + 1
        if LOG_FORBIDDEN.search(args):
            errors.append(f"{rel}:{line} log must not contain file names, paths or exception messages")
        if _top_level_commas(args.strip().rstrip(",")) >= 2:
            errors.append(f"{rel}:{line} log must not pass a throwable (log an error code instead)")
    for pos, args in _calls(text, r"\bAppDiagnostics\.\w+\("):
        if LOG_FORBIDDEN.search(args):
            errors.append(f"{rel}:{text.count(chr(10), 0, pos) + 1} diagnostics must not contain file names or paths")
    for banned in ("printStackTrace(", "println(", "System.out.", "System.err."):
        if banned in text:
            errors.append(f"{rel} must not print ({banned}); use counts and error codes in Log")

# Audit 2.0 v64 item 8: an explicit permission allowlist (scripts/allowed-permissions.txt),
# checked on the source manifest and, with --merged, on every merged manifest of a build.
def _allowlist():
    allowed, required = {}, set()
    for raw in read("scripts/allowed-permissions.txt").splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        kind, name = line.split()
        allowed[name] = kind
        if kind == "required":
            required.add(name)
    return allowed, required
ALLOWED_PERMISSIONS, REQUIRED_PERMISSIONS = _allowlist()
for must in ("android.permission.WAKE_LOCK", "android.permission.ACCESS_NETWORK_STATE", "android.permission.RECEIVE_BOOT_COMPLETED", "com.android.vending.BILLING"):
    if must not in ALLOWED_PERMISSIONS:
        errors.append(f"allowed-permissions.txt must list {must}")
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
TOOLS_NS = "{http://schemas.android.com/tools}"
def _check_manifest_permissions(label, manifest_path, merged):
    root_el = ET.parse(manifest_path).getroot()
    package = root_el.attrib.get("package", "com.mrzekai.depoakilli")
    allowed = {name.replace("${applicationId}", package) for name in ALLOWED_PERMISSIONS}
    used = set()
    for tag in ("uses-permission", "uses-permission-sdk-23"):
        for node in root_el.findall(tag):
            if node.attrib.get(TOOLS_NS + "node") == "remove":
                continue
            used.add(node.attrib.get(ANDROID_NS + "name", ""))
    for name in sorted(used - allowed):
        errors.append(f"{label} asks for a permission outside the allowlist: {name}")
    if merged:
        for name in sorted(n.replace("${applicationId}", package) for n in REQUIRED_PERMISSIONS):
            if name not in used:
                errors.append(f"{label} is missing the required permission: {name}")
_check_manifest_permissions("source AndroidManifest.xml", ROOT / "app/src/main/AndroidManifest.xml", merged=False)
if "--merged" in sys.argv:
    merged_manifests = sorted(p for p in (ROOT / "app/build/intermediates").glob("merged_manifest*/**/AndroidManifest.xml") if "AndroidTest" not in p.as_posix() and "UnitTest" not in p.as_posix())
    if not merged_manifests:
        errors.append("--merged: no merged manifest under app/build/intermediates (build first)")
    for merged_path in merged_manifests:
        _check_manifest_permissions("merged " + merged_path.relative_to(ROOT).as_posix(), merged_path, merged=True)
        print("checked merged manifest:", merged_path.relative_to(ROOT).as_posix())

if errors:
    print("Project validation failed:", file=sys.stderr)
    for error in errors:
        print(f" - {error}", file=sys.stderr)
    sys.exit(1)

print(f"Smart Cleaner v{VERSION_NAME} ({VERSION_CODE}) production + QA invariants are valid.")
