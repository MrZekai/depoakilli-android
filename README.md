# Phone Cleaner AI Robot: Phone Cleaner

Android 11+ phone cleaner with on-device AI photo review. Current version: **1.0.0**. Supported by ads (AdMob); nothing is sold.

## Product scope

- Smart Scan and Deep Clean across accessible shared storage
- conservative junk review with explicit reasons
- exact duplicate discovery using sampled and full streaming SHA-256
- large-file, Downloads/APK, Media, and Screenshot review
- WhatsApp and WhatsApp Business shared-media management inside the app
- Storage Analyzer by file type
- Android-reported app-cache measurement with optional Usage Access
- Android's official device-cache cleanup action
- App Manager with Android-confirmed uninstall

User-created files remain review-first. Phone Cleaner AI Robot does not claim silent private-cache deletion, protected third-party app termination, device-wide RAM boosting, CPU cooling, or fabricated performance gains.

## Ads, privacy and diagnostics

- five rewarded videos the user asks for, plus a few limited other ads: `docs/AD_PLACEMENTS.md`
- only the ad and consent SDKs use the network; files, photos, names and scan results stay on the phone
- video shrinking, similar and blurry photos, photo types and the personal plan run on the device
- no analytics, no crash reporting; local-only Android logging

## Build environment

**The build JDK is Java 17.** `gradle/gradle-daemon-jvm.properties` pins the
Gradle daemon to a Java 17 toolchain, so the JVM that happens to launch
`./gradlew` no longer decides the outcome. Gradle 8.13 embeds Kotlin 2.0.21,
which cannot parse Java 25+ and fails while compiling `settings.gradle.kts`
(`IllegalArgumentException: 25.0.4`).

In a fresh clone, run the bootstrap once before the first Gradle command:

```bash
bash scripts/bootstrap-local-env.sh
```

It reports the JDK situation and writes the git-ignored `local.properties` from
`ANDROID_HOME` / `ANDROID_SDK_ROOT`; no personal path is ever committed. Full
root-cause analysis: `docs/BUILD_ENVIRONMENT_JDK17.md`.

## Build identities

| Variant | Package | Ads | Signing | Purpose |
|---|---|---|---|---|
| `debug` | `com.bangiapps.aicleaner.debug` | Google's samples | Stable repository QA key | Local development only |
| `qa` | `com.bangiapps.aicleaner.qa` | Google's samples | Stable repository QA key | Installable smoke-test APK |
| `closedTest` | `com.bangiapps.aicleaner` | Google's samples | Play upload key | Google Play closed testing |
| `release` | `com.bangiapps.aicleaner` | `app/admob.properties` | Play upload key | Production rollout |

All release-like variants are non-debuggable and use R8 plus resource shrinking.

## Closed-test build

The manual `Play Closed Test AAB + APK` workflow requires:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`
- `SUPPORT_EMAIL`

It runs project validation, dependency metadata checks, unit tests, `lintClosedTest`, `bundleClosedTest`, `assembleClosedTest`, signature comparison, package/version inspection, merged-manifest checks, and sample-ad verification.

The APK is for direct device checks; mapping and audit files are diagnostics.

See `docs/DEVICE_QA_CHECKLIST.md`, `docs/PERMISSIONS.md`, `docs/CLEANER_ENGINE.md` and `PLAY_RELEASE_CHECKLIST.md`.
