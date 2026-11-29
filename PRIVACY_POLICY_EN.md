# Smart Cleaner Privacy Policy

Last updated: November 29, 2026 (version 2.0)

Smart Cleaner (`com.mrzekai.depoakilli`) is provided by MrZekai. Privacy and support contact: {{SUPPORT_EMAIL}}.

## Summary

- Smart Cleaner has no internet permission. The app does not send any data off your device.
- All scanning, video shrinking and photo analysis happen on your phone.
- Smart Cleaner shows no ads and contains no advertising or analytics SDK.
- Purchases are handled by Google Play. Your payment details never reach the app.

## Data accessed and processed on the device

Smart Cleaner analyzes accessible shared-storage file metadata (names, sizes, dates, folders). For exact duplicate detection it may calculate content fingerprints on the device. All files access is requested because storage management is the app's core feature: junk maintenance, duplicate detection, large-file review, Downloads and APK management, storage analysis, WhatsApp shared-media management and video shrinking. Android continues to protect other apps' private data.

Usage Access is optional. When granted, it is used for Android-reported app storage and cache statistics and last-used information.

**Video shrinking.** When you start it, the app makes a smaller copy of a video on your phone. The original stays until you approve the copy; it then moves to the app's Trash.

**Photo analysis.** Similar photos, blurry or dark shots, closed eyes in a group and photo types (for example documents or screenshots) are found on your phone. The app compares small thumbnails, measures sharpness and brightness, and uses on-device models: an image model for similarity, Google ML Kit face detection only to read whether eyes are open, and ML Kit image labeling for photo types. There is no face recognition: the app never identifies who is in a photo and keeps no face data. Photos and thumbnails never leave the phone. The face and label models are provided on the device by Google Play services.

**Personal plan.** The app counts, on the phone, which kinds of files you keep or delete, only to order its suggestions. You can see these numbers and reset them in Settings > What I learned.

**Notifications.** If you turn on Storage Watch, the app checks your storage in the background (only sizes and counts, about once a day) and may notify you when storage gets full, when new large videos or similar photos appear, or with a weekly summary. You can turn each notice off in the app or in Android settings.

None of this data is uploaded. Smart Cleaner has no server and does not sell, share or transfer personal data.

## Purchases and subscriptions

Smart Cleaner Pro is offered as a subscription (yearly, with a trial period where offered, and a one-week pass) and as a one-time purchase, all through Google Play.

- Google Play processes the payment. The app never receives your card or payment details; it only learns from Google Play whether Pro is active.
- Subscriptions renew automatically until you cancel. You can cancel at any time in Google Play > Subscriptions (or from Settings > Manage subscription in the app).
- If a trial period is offered, you are charged when it ends unless you cancel before then. Before a trial ends, the app may remind you with a notification or a card on the Home screen.
- Refunds follow Google Play's refund policies.

## Third-party components

Google Play Billing (purchases), Google ML Kit and Google Play services (on-device face detection and image labeling) and MediaPipe (on-device image similarity) run inside the app. These components can produce usage logs for Google; Smart Cleaner has no internet permission and disables their uploader, so these logs are not sent from the app. Smart Cleaner includes no crash-reporting, analytics or advertising service.

## File deletion and local retention

Files are removed only after you select them or confirm an Android system prompt. Most files you clean first move to Smart Cleaner's Trash on this device (the hidden `.SmartCleanerTrash` folder) and can be restored for 7 days. Files deleted permanently, and Trash once it is emptied, cannot be restored. If you uninstall Smart Cleaner, delete the `.SmartCleanerTrash` folder with a file manager to free that space.

Preferences, scan and cleanup history, Storage Watch samples and personal-plan counts are stored only in local app storage until you clear Smart Cleaner's app data or uninstall it.

## Choices

You can deny or revoke All files access, Usage Access and notifications in Android Settings; related features will then be limited. You can reset the personal plan's counts in Settings > What I learned.

## Children

Smart Cleaner is not directed to children under 13.

## Changes and contact

Material changes will be reflected by updating this policy and its date. Questions or privacy requests: {{SUPPORT_EMAIL}}.
