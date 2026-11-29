# Smart Cleaner 2.0 — Data safety form (Play Console)

Basis: Smart Cleaner 2.0 has **no INTERNET permission** (removed with `tools:node="remove"`, checked by the build gate), no ads, no analytics, no crash reporting and no server. The datatransport CCT backend (the only network sender of the Google libraries' usage logs) is unregistered. Google defines "collect" as transmitting data from the app off the device, including by SDKs; data processed only on the device is not declared.

## Data collection and security

| Question | Answer |
| --- | --- |
| Does your app collect or share any of the required user data types? | **No** |
| (Shown only if Yes) Is all user data encrypted in transit? | — |
| (Shown only if Yes) Do you provide a way to request data deletion? | — |

With "No", the form ends; the listing shows "No data collected" and "No data shared with third parties".

## Why each data type is "not collected"

| Data type in the form | What the app does | Leaves the device? |
| --- | --- | --- |
| Photos and videos | Thumbnails compared, sharpness/brightness measured, ML Kit face detection (eyes open only) and image labeling, MediaPipe similarity, video shrinking — all on the device | No |
| Files and docs | File names, sizes, dates, folders, duplicate fingerprints read on the device | No |
| App activity (in-app actions) | Personal-plan counts of kept/deleted kinds, free-tier counters, scan history in local storage | No |
| App info and performance (crash logs, diagnostics) | No crash reporter; Google library usage logs are dropped on the device (no uploader, no INTERNET) | No |
| Installed apps | Usage Access (optional) for Android-reported cache sizes, on the device | No |
| Financial info (purchase history, payment info) | Purchases go through Google Play; the app only asks Google Play whether Pro is active, on the device; payment details never reach the app | No (Google Play processes the payment) |
| Device or other IDs, Location, Personal info, Messages, Contacts, Calendar, Audio, Health, Web browsing | Not accessed | No |

## Points for the owner / Fable to confirm

- **Purchases:** many apps with their own servers declare "Purchase history". Smart Cleaner has none and cannot send data; Google Play itself is the processor. Recommended answer: not collected. If Play review asks, change to Financial info > Purchase history: collected, not shared, required, purpose "App functionality".
- **Security practices** section does not apply when nothing is collected.
- Keep the answers in step with `PRIVACY_POLICY_EN.md` / `_TR.md` and the published web page.
