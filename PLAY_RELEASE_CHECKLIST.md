# Broomy AI 1.0: Play release checklist

Package `com.bangiapps.aicleaner`. A new app: nothing of the old app (package,
upload key, AdMob ids, site) is reused.

## Before the signed AAB
- `app/admob.properties`: the app id and five ad units (banner, interstitial, rewarded, app open, native advanced) of the new AdMob app.
- AdMob > Privacy & messaging: publish the European regulations message (and US states) for the new app; without it no consent form appears.
- A new upload key; its SHA-256 goes to `scripts/upload-cert-sha256.txt`. Keep the key backed up offline.
- `SUPPORT_EMAIL`: the public support address. It replaces `{{SUPPORT_EMAIL}}` in the policies and `docs/site`.
- `scripts/verify-release-aab.sh` must print `RELEASE_BINARY_GATE_PASS` (package, permissions, live ad ids, no billing, 16 KB pages, no backup, R8).

## Play Console
1. Create the app: "Broomy AI: Phone Cleaner", app, no charge, category Tools.
2. **Privacy policy:** the public address of `docs/site/privacy.html`. Put `app-ads.txt` at the root of the developer website given on the listing.
3. **Ads, Advertising ID, Data safety, Target audience:** `docs/release-1.0/DATA_SAFETY.md`.
4. **All files access:** core purpose "File management". Give: duplicate discovery across shared storage, large-file and APK review, storage analysis and user-controlled deletion with a Trash. Do not mention WhatsApp, speed, RAM or battery there. A short video shows the disclosure, the grant and a duplicate scan.
5. **Foreground service:** `mediaProcessing` and `dataSync`, for video shrinking the user starts. The video shows the start, the notification with Stop and the end. If refused: `VIDEO_COMPRESSION_FGS = false`, remove the service, new build.
6. **Usage access** is optional and explained in the app before Android's page opens.
7. **Content rating:** no user-generated content, contains ads.
8. **Listing:** `store-assets/listing-<locale>.txt`, icon, feature graphic, screenshots of this version.
9. **Release:** internal test first (licensed testers, live ads only as test devices), then production with a staged rollout starting at 20 %.

## On a real phone before production
1. First run: consent form, access page, scan, cleanup, undo from Trash.
2. Each of the five rewards: video to the end, video closed early, airplane mode.
3. Video shrinking, leaving the app while it runs, no ad on return.
4. Similar photos with the models from Play services.
5. A phone with 16 KB pages, or the 16 KB emulator image.
