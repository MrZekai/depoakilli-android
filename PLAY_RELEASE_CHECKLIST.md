# Smart Cleaner 2.0 — Play Release Checklist

Smart Cleaner 2.0 shows no ads, has no internet permission and sells Pro through Google Play Billing.

## Required before the signed release AAB
- GitHub secret `SUPPORT_EMAIL` holds the public privacy/support address.
- The upload keystore stays backed up offline; the existing Android signing secrets are configured. Never change `applicationId`, the keystore or the upload certificate.
- Run the `Release AAB` workflow; `scripts/verify-release-aab.sh` must pass (package, not debuggable, no INTERNET, no datatransport CCT backend, foreground-service permissions as declared, R8 + resource shrinking).

## Play Console — in this order
1. **In-app products.** Subscription `pro` with base plans `yearly` (auto-renewing, 1 year) and `week-pass` (prepaid, 1 week); offers `trial-3d` (on `yearly`, new customers) and `upgrade-yearly` (on `yearly`, eligibility **Developer determined**); one-time product `pro_lifetime`. Set prices and activate.
2. **App content > Ads:** "No, my app does not contain ads".
3. **App content > Advertising ID:** the app does not use the advertising ID.
4. **App content > Data safety:** see `docs/release-2.0/DATA_SAFETY_2.0.md` for every box.
5. **App content > Foreground service permissions:** declare `mediaProcessing` and `dataSync` for video shrinking that the user starts (show the shrinking screen and its Stop notification in the video). If refused, set `VIDEO_COMPRESSION_FGS = false`, remove the service and mark `FOREGROUND_SERVICE` `tools:node="remove"` (validator-checked) and upload a new build.
6. **App content > All files access (MANAGE_EXTERNAL_STORAGE):** keep the existing declaration (file management is the core feature); add video shrinking to the description.
7. **Privacy policy URL:** publish `docs/site/privacy.html` (and `terms.html`) at the same public HTTPS address used in Play Console.
8. **Content rating:** answer again (no ads, no user-generated content shared).
9. **Target audience:** 13+.
10. **Store listing:** texts come from the owner; `store-assets/whatsnew-2.0-en-US.txt` and `store-assets/whatsnew-2.0-tr-TR.txt` hold the 2.0 release note. No "free", no prices, no RAM/CPU/battery claims.
11. **Release:** upload the 2.0 AAB to the closed test first; check purchases with license testers; then production.

## MANAGE_EXTERNAL_STORAGE declaration
Use only the real core storage-manager reasons:
- exact duplicate discovery across accessible shared storage,
- large-file review and video shrinking across shared storage,
- APK installer and old-download management,
- Storage Analyzer / user-controlled file management across accessible shared volumes.

Do **not** justify All files access with WhatsApp Cleaner, RAM boosting, generic optimization, CPU cooling, battery boosting or private app-data claims.

## Release binary gate
`scripts/verify-release-aab.sh` shows: package `com.mrzekai.depoakilli`, release not debuggable, no `.qa`, no INTERNET, no CCT backend, the video service and its foreground-service permissions only when `VIDEO_COMPRESSION_FGS` is on, measured AAB/universal APK size.

## Closed-test device priorities
1. First scan, cleanup, Trash restore.
2. Video shrinking: approve a copy, keep the original, Stop.
3. Similar photos, blurry/dark shots, photo types (models from Play services; a phone with old receipts/documents).
4. Storage Watch: 90 %/95 % notices, weekly summary.
5. Purchases with a license tester: trial, week pass, lifetime, restore, Manage subscription.
6. Android Vitals after the first sessions.

## Slim QA APK
The external tester APK is `assembleQa`: non-debuggable, stable QA signing key, R8 + resource shrinking like release. `scripts/verify-qa-apk.sh` is the gate.
