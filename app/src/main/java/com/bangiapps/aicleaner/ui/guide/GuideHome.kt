package com.bangiapps.aicleaner.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.guide.GuideAdvice
import com.bangiapps.aicleaner.guide.GuideStep
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.CleanupPlan
import com.bangiapps.aicleaner.model.rowGroup
import com.bangiapps.aicleaner.ui.common.CardDivider
import com.bangiapps.aicleaner.ui.common.CardRow
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.MainButton
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SurfaceCard
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.smart.askReasonRes
import com.bangiapps.aicleaner.ui.smart.planGroupIcon
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.Mint
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.Turquoise

/** How many of the coming steps Home lists; the rest wait behind "See everything I found". */
private const val NEXT_SHOWN = 3
private const val COMPACT_BELOW_DP = 700f

/**
 * The robot leads: it says what to do first and why, one step has the page's
 * only big button, and the steps after it are listed below in its order.
 */
@Composable
internal fun GuideSteps(
    plan: CleanupPlan,
    steps: List<GuideStep>,
    maxBytes: Long,
    /** False once the user cleaned or put off a step: the robot goes on instead of introducing itself. */
    starting: Boolean,
    busy: Boolean,
    onGo: (GuideStep) -> Unit,
    onSkip: (GuideStep) -> Unit,
    onSeeAll: () -> Unit,
) {
    val step = steps.first()
    // On a small screen or with large letters the one button must stay above the banner.
    val compact = LocalConfiguration.current.screenHeightDp / LocalDensity.current.fontScale < COMPACT_BELOW_DP
    Column(Modifier.fillMaxWidth()) {
        RobotSays(
            robot = if (compact) 60.dp else 92.dp,
            title = if (compact) null else if (starting) stringResource(R.string.guide_intro, ByteFormatter.format(maxBytes)) else stringResource(R.string.guide_go_on),
            text = step.say(plan),
            pose = if (step.kind.advice == GuideAdvice.DELETE) RobotPose.HELLO else RobotPose.ASKING,
        )
        Spacer(Modifier.height(10.dp))
        SurfaceCard(contentPadding = PaddingValues(if (compact) 14.dp else 18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    step.title(),
                    color = OnCard,
                    fontSize = 18.sp,
                    lineHeight = 23.sp,
                    fontWeight = AppWeights.Title,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                AdviceChip(step.kind.advice)
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(ByteFormatter.format(step.bytes), color = Accent, fontSize = 40.sp, lineHeight = 46.sp, fontWeight = AppWeights.Giant, maxLines = 1)
                step.countText()?.let { Text(it, color = OnCardSoft, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = AppWeights.Strong, modifier = Modifier.padding(bottom = 7.dp)) }
            }
            Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
            MainButton(label = stringResource(step.actionRes()), onClick = { onGo(step) }, busy = busy)
            if (step.kind.advice == GuideAdvice.DELETE) {
                Text(
                    stringResource(R.string.guide_trash_hint),
                    color = OnCardSoft,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
            }
            LinkButton(stringResource(R.string.guide_skip), onClick = { onSkip(step) }, color = InkSoft, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        val next = steps.drop(1)
        if (next.isNotEmpty()) {
            SectionHead(pluralStringResource(R.plurals.guide_next, next.size, next.size))
            SurfaceCard {
                next.take(NEXT_SHOWN).forEachIndexed { index, coming ->
                    if (index > 0) CardDivider()
                    CardRow(
                        title = coming.title(),
                        detail = stringResource(coming.kind.advice.labelRes()),
                        status = ByteFormatter.format(coming.bytes),
                        icon = coming.icon(),
                        onClick = { onGo(coming) },
                    )
                }
                CardDivider()
                CardRow(title = stringResource(R.string.guide_all), onClick = onSeeAll, icon = Icons.Outlined.AutoAwesome)
            }
        } else {
            LinkButton(stringResource(R.string.guide_all), onClick = onSeeAll, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** Every step was put off: the robot stops asking and offers to start over. */
@Composable
internal fun GuideRest(onAgain: () -> Unit, onSeeAll: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        RobotSays(title = stringResource(R.string.guide_done_title), text = stringResource(R.string.guide_done_body), pose = RobotPose.ASKING)
        Spacer(Modifier.height(14.dp))
        PillButton(stringResource(R.string.guide_done_again), onClick = onAgain, style = PillStyle.PAGE_PRIMARY)
        LinkButton(stringResource(R.string.guide_all), onClick = onSeeAll)
    }
}

@Composable
internal fun SectionHead(text: String, hint: String? = null) {
    Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 8.dp)) {
        Text(text, color = Ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = AppWeights.Title, modifier = Modifier.semantics { heading() })
        if (hint != null) Text(hint, color = InkSoft, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = AppWeights.Strong)
    }
}

@Composable
private fun AdviceChip(advice: GuideAdvice) {
    val (ground, text) = when (advice) {
        GuideAdvice.DELETE -> Mint to Ink
        GuideAdvice.SHRINK, GuideAdvice.EMPTY -> Turquoise to Ink
        GuideAdvice.CHOOSE -> CardChip to Accent
    }
    Chip(stringResource(advice.labelRes()), ground, text)
}

@Composable
private fun Chip(label: String, ground: Color, text: Color) {
    Box(Modifier.background(ground, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(label, color = text, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = AppWeights.Title, textAlign = TextAlign.Center)
    }
}

private fun GuideAdvice.labelRes(): Int = when (this) {
    GuideAdvice.DELETE -> R.string.guide_advice_delete
    GuideAdvice.CHOOSE -> R.string.guide_advice_choose
    GuideAdvice.SHRINK -> R.string.guide_advice_shrink
    GuideAdvice.EMPTY -> R.string.guide_advice_empty
}

@Composable
private fun GuideStep.title(): String = if (kind == GuideStep.Kind.APPS) pluralStringResource(R.plurals.plan_unused_apps, count, count) else stringResource(
    when (kind) {
        GuideStep.Kind.SAFE -> R.string.guide_safe_title
        GuideStep.Kind.PICKS -> R.string.guide_picks_title
        GuideStep.Kind.SIMILAR -> R.string.similar_title
        GuideStep.Kind.REVIEW -> group?.titleRes ?: R.string.home_map_files
        GuideStep.Kind.SHRINK -> R.string.guide_shrink_title
        GuideStep.Kind.APPS -> R.string.home_hard_apps
        GuideStep.Kind.TRASH -> R.string.tab_trash
    },
)

/** The apps row names its count in the title; for videos the figure is what shrinking saves, not their size. */
@Composable
private fun GuideStep.countText(): String? {
    val files = pluralStringResource(R.plurals.home_scan_files_count, count, count)
    return when (kind) {
        GuideStep.Kind.APPS -> null
        GuideStep.Kind.SHRINK -> stringResource(R.string.guide_saving, files)
        else -> files
    }
}

private fun GuideStep.actionRes(): Int = when (kind) {
    GuideStep.Kind.SAFE -> R.string.home_cta_clean
    GuideStep.Kind.PICKS -> R.string.guide_go_picks
    GuideStep.Kind.TRASH -> R.string.guide_go_trash
    else -> R.string.guide_go_show
}

private fun GuideStep.icon(): ImageVector = when (kind) {
    GuideStep.Kind.SAFE, GuideStep.Kind.PICKS -> Icons.Outlined.CleaningServices
    GuideStep.Kind.SIMILAR -> Icons.Outlined.PhotoLibrary
    GuideStep.Kind.REVIEW -> planGroupIcon(group)
    GuideStep.Kind.SHRINK -> Icons.Outlined.VideoFile
    GuideStep.Kind.APPS -> Icons.Outlined.Apps
    GuideStep.Kind.TRASH -> Icons.Outlined.Delete
}

/** What the robot says about the step: what to do and why. */
@Composable
private fun GuideStep.say(plan: CleanupPlan): String = when (kind) {
    GuideStep.Kind.SAFE -> stringResource(R.string.guide_safe_say)
    GuideStep.Kind.PICKS -> stringResource(
        R.string.guide_picks_say,
        plan.suggestedItems.groupBy { it.rowGroup }.entries
            .sortedByDescending { (_, items) -> items.sumOf { it.sizeBytes } }
            .take(2)
            .map { (group, _) -> inSentence(stringResource(group.titleRes), LocalConfiguration.current.locales[0]) }
            .joinToString(", "),
    )
    GuideStep.Kind.SIMILAR -> stringResource(R.string.guide_similar_say)
    GuideStep.Kind.REVIEW -> listOfNotNull(askReasonRes(group)?.let { stringResource(it) }, stringResource(R.string.guide_review_say)).joinToString(" ")
    GuideStep.Kind.SHRINK -> stringResource(R.string.guide_shrink_say)
    GuideStep.Kind.APPS -> stringResource(R.string.guide_apps_say)
    GuideStep.Kind.TRASH -> stringResource(R.string.guide_trash_say)
}

/** A title inside a sentence starts small; German nouns and names like "WhatsApp" keep their capital. */
internal fun inSentence(title: String, locale: java.util.Locale): String =
    if (locale.language == "de" || title.startsWith("WhatsApp") || title.getOrNull(1)?.isUpperCase() == true) {
        title
    } else {
        title.replaceFirstChar { it.lowercase(locale) }
    }
