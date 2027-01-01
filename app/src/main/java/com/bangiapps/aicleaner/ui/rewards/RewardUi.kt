package com.bangiapps.aicleaner.ui.rewards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.rewards.RewardGate
import com.bangiapps.aicleaner.rewards.RewardRules
import com.bangiapps.aicleaner.rewards.RewardState
import com.bangiapps.aicleaner.ui.common.AppSheet
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SheetBody
import com.bangiapps.aicleaner.ui.common.SheetTitle
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardLine
import com.bangiapps.aicleaner.ui.theme.CardRaised
import com.bangiapps.aicleaner.ui.theme.OnAccent
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import kotlinx.coroutines.delay

/** What the app shell needs from the ads and rewards; every request starts with a user tap. */
data class RewardHost(
    val state: RewardState = RewardState(),
    val adFreeRemainingMillis: Long = 0L,
    /** Banners, list ads and the result ad may show (consent given, no ad-free window, no full-screen ad open). */
    val adsVisible: Boolean = false,
    val fullScreenAdActive: Boolean = false,
    val privacyOptionsRequired: Boolean = false,
    /** Opens the reward sheet; the second argument runs once the reward is there. */
    val request: (RewardGate, () -> Unit) -> Unit = { _, _ -> },
    val showPrivacyOptions: () -> Unit = {},
    /** The one-time purchase is owned: no ads, and extras open without a video. */
    val adsRemoved: Boolean = false,
    /** Opens the purchase sheet. */
    val openAdFree: () -> Unit = {},
)

/** Marks what a short video opens: a Accent chip with a play sign. */
@Composable
internal fun RewardBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(Accent, RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Icon(Icons.Outlined.PlayArrow, contentDescription = stringResource(R.string.reward_badge), tint = OnAccent, modifier = Modifier.size(16.dp))
    }
}

/**
 * The one sheet in front of every rewarded video. It says what the user gets
 * and that the video is an ad before anything plays; "Not now" and Back close
 * it. When no video can be shown, the reward is given anyway a few times a day.
 */
@Composable
internal fun RewardSheet(
    gate: RewardGate,
    videoReady: Boolean,
    graceLeft: Boolean,
    /** False once today's videos are used up. */
    videosLeft: Boolean,
    onRemoveAds: () -> Unit,
    onWatch: () -> Unit,
    onWithoutVideo: () -> Unit,
    onDismiss: () -> Unit,
) {
    var waited by remember(gate) { mutableStateOf(false) }
    LaunchedEffect(gate) {
        delay(RewardRules.VIDEO_WAIT_MILLIS)
        waited = true
    }
    val (title, body) = when (gate) {
        RewardGate.DECISIONS ->
            stringResource(R.string.reward_decisions_title, RewardRules.EXTRA_DECISIONS) to stringResource(R.string.reward_decisions_body)
        RewardGate.VIDEO -> stringResource(R.string.reward_shrink_title) to stringResource(R.string.reward_shrink_body)
        RewardGate.SIMILAR -> stringResource(R.string.reward_similar_title) to stringResource(R.string.reward_similar_body)
        RewardGate.WATCH ->
            stringResource(R.string.reward_alerts_title, RewardRules.WATCH_DAYS) to stringResource(R.string.reward_alerts_body)
        RewardGate.AD_FREE ->
            stringResource(R.string.reward_ad_free_title, RewardRules.AD_FREE_MINUTES) to stringResource(R.string.reward_ad_free_body)
    }
    AppSheet(onDismiss = onDismiss) {
        Column(Modifier.testTag("reward-sheet"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTitle(title)
            SheetBody(body)
            when {
                !videosLeft -> SheetBody(stringResource(R.string.reward_daily_done), soft = true)
                videoReady -> {
                    SheetBody(stringResource(R.string.reward_note), soft = true)
                    PillButton(
                        text = stringResource(R.string.reward_watch),
                        onClick = onWatch,
                        style = PillStyle.PRIMARY,
                        icon = Icons.Outlined.PlayArrow,
                    )
                }
                !waited -> {
                    SheetBody(stringResource(R.string.reward_note), soft = true)
                    PillButton(text = stringResource(R.string.reward_loading), onClick = {}, style = PillStyle.PRIMARY, enabled = false, busy = true)
                }
                graceLeft -> {
                    SheetBody(stringResource(R.string.reward_no_video_grace), soft = true)
                    PillButton(text = stringResource(R.string.reward_continue), onClick = onWithoutVideo, style = PillStyle.PRIMARY)
                }
                else -> SheetBody(stringResource(R.string.reward_no_video), soft = true)
            }
            LinkButton(stringResource(R.string.buy_title), onClick = onRemoveAds, color = OnCard, modifier = Modifier.fillMaxWidth())
            LinkButton(stringResource(R.string.action_not_now), onClick = onDismiss, color = OnCard, modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * Today's one-by-one decisions are used. The main action cleans what was
 * marked (with the usual confirmation), the second opens the reward sheet,
 * "I'll continue tomorrow" closes. Nothing opens by itself.
 */
@Composable
internal fun DailyLimitSheet(
    used: Int,
    limit: Int,
    markedBytes: Long,
    onClean: () -> Unit,
    onMore: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(color = CardRaised, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(width = 44.dp, height = 4.dp).background(CardLine, RoundedCornerShape(2.dp)))
            Text(
                stringResource(R.string.limit_header, used.coerceAtMost(limit), limit),
                color = Accent,
                fontSize = 13.sp,
                fontWeight = AppWeights.Giant,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
            Text(
                if (markedBytes > 0L) {
                    stringResource(R.string.limit_title, ByteFormatter.format(markedBytes))
                } else {
                    stringResource(R.string.limit_title_none)
                },
                color = OnCard,
                fontSize = 26.sp,
                lineHeight = 31.sp,
                fontWeight = AppWeights.Giant,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Text(
                stringResource(R.string.limit_note),
                color = OnCardSoft,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            if (markedBytes > 0L) {
                PillButton(
                    text = stringResource(R.string.limit_clear, ByteFormatter.format(markedBytes)),
                    onClick = onClean,
                    style = PillStyle.PRIMARY,
                    modifier = Modifier.padding(top = 18.dp),
                )
            }
            PillButton(
                text = stringResource(R.string.limit_more, RewardRules.EXTRA_DECISIONS),
                onClick = onMore,
                style = if (markedBytes > 0L) PillStyle.OUTLINE else PillStyle.PRIMARY,
                icon = Icons.Outlined.PlayArrow,
                modifier = Modifier.padding(top = if (markedBytes > 0L) 10.dp else 18.dp),
            )
            LinkButton(stringResource(R.string.limit_tomorrow), onClick = onClose, color = OnCardSoft)
        }
    }
}
