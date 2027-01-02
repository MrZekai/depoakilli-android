package com.bangiapps.aicleaner

import android.app.Application
import android.content.ComponentCallbacks2
import com.bangiapps.aicleaner.ads.AdFreeWindowStore
import com.bangiapps.aicleaner.data.TrashPurgeWorker
import com.bangiapps.aicleaner.diagnostics.AppDiagnostics
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.rewards.RewardStore
import com.bangiapps.aicleaner.ui.media.MediaThumbnails
import com.bangiapps.aicleaner.video.PendingOutputStore
import com.bangiapps.aicleaner.video.VideoShrinkRepository
import com.bangiapps.aicleaner.watch.WatchScheduler
import com.bangiapps.aicleaner.watch.WatchStore
import kotlinx.coroutines.flow.MutableStateFlow

class CleanerApplication : Application() {
    /** Daily decisions and what rewarded videos opened, on this device only. */
    val rewards: RewardStore by lazy { RewardStore(this) }

    /** The 60 minutes without ads after a rewarded video. */
    val adFreeWindow: AdFreeWindowStore by lazy { AdFreeWindowStore(this) }

    /** True while a full-screen ad is on its way or open: banners and list ads step aside. */
    val fullScreenAdActive = MutableStateFlow(false)

    /** Faz 3A-1 Storage Watch: settings, daily samples and sent notices, on this device only. */
    val watch: WatchStore by lazy { WatchStore(this) }

    /** Faz 3A-2: shrunk copies waiting for the user's approval (7 days), on this device only. */
    val pendingVideos: PendingOutputStore by lazy { PendingOutputStore(this) }

    /** Faz 3A-2: big videos worth shrinking, and the user's answers for each copy. */
    /** Faz 3C: keep / delete counts (numbers only) and the started Personal Plan. */
    val preferences: com.bangiapps.aicleaner.plan.PreferenceStore by lazy { com.bangiapps.aicleaner.plan.PreferenceStore(this) }
    val personalPlan: com.bangiapps.aicleaner.plan.PlanStore by lazy { com.bangiapps.aicleaner.plan.PlanStore(this) }

    /** Faz 3B-1 similar photos (looks only while the app is in front). */
    val similarPhotos: com.bangiapps.aicleaner.photo.SimilarRepository by lazy { com.bangiapps.aicleaner.photo.SimilarRepository(this) }

    /** "Remove ads for good": the one thing the app sells. */
    val adFreePurchase: com.bangiapps.aicleaner.billing.AdFreePurchase by lazy { com.bangiapps.aicleaner.billing.AdFreePurchase(this) }

    /** Keeps receipts, bank and ID papers out of every cleaning list. */
    val shield: com.bangiapps.aicleaner.shield.ShieldRepository by lazy { com.bangiapps.aicleaner.shield.ShieldRepository(this) }

    val videoShrink: VideoShrinkRepository by lazy { VideoShrinkRepository(this, pendingVideos) }

    override fun onCreate() {
        super.onCreate()
        com.bangiapps.aicleaner.lab.TestLab.install(this)
        ByteFormatter.install(this)
        AppDiagnostics.initialize(this)
        // Audit 2.0 item 6: copies cut off by a killed process or a phone turned off, before any new work.
        com.bangiapps.aicleaner.video.VideoTempJournal(this).cleanUp()
        TrashPurgeWorker.schedule(this)
        // Keeps the existing daily job; it is only ever enqueued after the user turned the watch on.
        if (watch.state.value.settings.enabled) WatchScheduler.schedule(this, restart = false)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            MediaThumbnails.release()
        }
    }
}
