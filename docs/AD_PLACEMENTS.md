# Ads and rewarded videos

Limits live in `ads/AdPolicy.kt` and `rewards/RewardRules.kt`. Ads are requested
only when consent allows it (`canRequestAds`). Debug, QA and closed-test builds
use Google's sample ids; production reads `app/admob.properties` and is refused
while a line is empty.

## Rewarded videos: the main income

Every video starts from one sheet that says what opens and that the video is an
ad, and can be refused. The reward is stored when Google reports it as earned.

| Gate | Open to everyone | One video opens |
| --- | --- | --- |
| One-by-one decisions | 20 a day | 20 more today, any number of times |
| Shrinking videos | the first video | one round with every chosen video |
| Similar photos | 3 groups a day | all groups and "Approve all groups" for 24 hours |
| Storage Watch | the 90 % and 95 % alerts | weekly summary, WhatsApp, new videos and new similar photos for 7 days |
| Ad-free time | – | 60 minutes without banners, list ads and full-screen ads |

Never behind a video: the scan, the safe clean, "My pick", picking files by
hand, Trash and undo. AdMob requires that declining a rewarded ad does not get in
the way of normal use. When no video can be shown, the reward is given anyway
twice a day.

## Other ads

| Place | Format | Rule |
| --- | --- | --- |
| App start | App open | **off in the first version** (`AdPolicy.APP_OPEN_ENABLED = false`) |
| Home, Tools, Trash, findings, analyzer, storage change | Anchored banner | only after storage access is granted; 24 dp from every action; hidden while scanning, cleaning and on sheets |
| Findings, apps, app cache | Small native after the 3rd row | lists of 4 / 6 rows or more |
| Cleanup result | Native, or a 300×250 banner | last on the page, 24 dp below the buttons, fixed height |
| "Done" on a finished cleanup's result | Interstitial | at least 10 min apart, at most 2 a day, none on a day a rewarded video was watched, never in the first session before a cleanup, never with the Play review sheet, none once ads are removed |

No ads on permission pages, confirmation sheets, settings, legal pages, the
one-by-one review, similar photos and video shrinking. Any two full-screen ads
are at least 60 s apart.

## Limits on rewarded videos and the purchase

- At most 3 rewarded videos a day (`RewardRules.VIDEOS_PER_DAY`; debug builds allow 20 so tests can open every gate).
- Never in front of deleting, restoring or document protection.
- `ad_free_forever` (one-time, Play Console product): removes every ad and opens every extra without a video. Planned price 7.99 USD, set in Play Console, never written in the app.
