package com.bangiapps.aicleaner.ui.smart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.CleanCategory
import com.bangiapps.aicleaner.model.ScanFocus
import com.bangiapps.aicleaner.ui.CleanerUiState
import com.bangiapps.aicleaner.ui.common.AccentProgressBar
import com.bangiapps.aicleaner.ui.common.IconChip
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SurfaceCard
import com.bangiapps.aicleaner.ui.common.indexingProgress
import com.bangiapps.aicleaner.ui.guide.RobotSays
import com.bangiapps.aicleaner.ui.motion.enter
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import java.text.NumberFormat

/** Asks for all-files access before a tool scan can run. */
@Composable
internal fun SmartAccessRequired(onRequest: () -> Unit, modifier: Modifier) {
    PageFrame(modifier = modifier) {
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            SurfaceCard(contentPadding = PaddingValues(22.dp)) {
                IconChip(Icons.Outlined.Security, size = 52.dp)
                Spacer(Modifier.height(14.dp))
                Text(
                    stringResource(R.string.all_files_access_title),
                    color = OnCard,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = AppWeights.Title,
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.all_files_access_clean_screen), color = OnCardSoft, fontSize = 15.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(16.dp))
                PillButton(text = stringResource(R.string.grant_access), onClick = onRequest, style = PillStyle.PRIMARY)
            }
        }
    }
}

/** A tool scan in progress: the same "Found so far" look as Home. */
@Composable
internal fun SmartScanningState(state: CleanerUiState, onCancel: () -> Unit, modifier: Modifier) {
    PageFrame(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ScanProgressBody(state = state, onCancel = onCancel)
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.scan_private),
                color = InkSoft,
                fontSize = 14.sp,
                fontWeight = AppWeights.Strong,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** No scan yet on a results screen: one card and "Start scan". */
@Composable
internal fun SmartEmptyState(onScan: () -> Unit, modifier: Modifier) {
    PageFrame(modifier = modifier) {
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            SurfaceCard(contentPadding = PaddingValues(22.dp)) {
                IconChip(Icons.Outlined.AutoAwesome, size = 52.dp)
                Spacer(Modifier.height(14.dp))
                Text(
                    stringResource(R.string.smart_clean_results_title),
                    color = OnCard,
                    fontSize = 22.sp,
                    fontWeight = AppWeights.Title,
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.smart_clean_results_empty_intro), color = OnCardSoft, fontSize = 15.sp, lineHeight = 21.sp)
                Spacer(Modifier.height(16.dp))
                PillButton(text = stringResource(R.string.start_scan), onClick = onScan, style = PillStyle.PRIMARY)
            }
        }
    }
}

/** Status of one line of the scan card. */
private enum class StageStatus { WAITING, RUNNING, DONE }

/**
 * "Found so far" (T5.1 scanning look, also used by the tool scans): the
 * measured bytes of the files classified so far (never animated up), which
 * group is running, and Cancel.
 */
@Composable
internal fun ScanProgressBody(
    state: CleanerUiState,
    onCancel: () -> Unit,
) {
    val found = state.scanFoundByCategory
    val foundBytes = found?.values?.sum() ?: 0L
    val indexing = found == null
    // B5: the category stages belong to the Smart (and Deep) scan only; a tool
    // scan shows how many files are being checked and a progress bar.
    val smartScan = state.scanFocus == ScanFocus.SMART || state.scanFocus == ScanFocus.DEEP
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RobotSays(
            // Never "0 B" (B5): until something is found, the files being checked are the news.
            title = when {
                state.scanHashing -> stringResource(R.string.scan_stage_exact_copies)
                smartScan && foundBytes > 0L -> stringResource(R.string.home_scan_label) + " " + ByteFormatter.format(foundBytes)
                else -> pluralStringResource(R.plurals.scan_files_checking, state.scanProgressFiles, state.scanProgressFiles)
            },
            text = stringResource(R.string.guide_scan_say),
            pose = RobotPose.SEARCHING,
            robot = 116.dp,
            // The count changes many times a second; the robot only moves when the stage does.
            gesture = state.scanHashing to indexing,
        )
        if (!smartScan) {
            Spacer(Modifier.height(16.dp))
            AccentProgressBar(
                progress = indexingProgress(state.scanProgressFiles, ceiling = 0.9f),
                trackColor = com.bangiapps.aicleaner.ui.theme.CardLine,
            )
        }
    }
    if (!smartScan) {
        Spacer(Modifier.height(24.dp))
        PillButton(
            text = stringResource(R.string.cancel),
            onClick = onCancel,
            style = PillStyle.INK_OUTLINE,
        )
        return
    }
    Spacer(Modifier.height(18.dp))
    SurfaceCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ScanStageLine(
                title = stringResource(R.string.smart_scan_files_label),
                value = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0]).format(state.scanProgressFiles),
                status = if (indexing) StageStatus.RUNNING else StageStatus.DONE,
            )
            val shown = if (found == null) {
                listOf(CleanCategory.JUNK, CleanCategory.LARGE_FILE, CleanCategory.OLD_DOWNLOAD, CleanCategory.APK_PACKAGE)
                    .map { it to null }
            } else {
                found.filterKeys { it != CleanCategory.DUPLICATE }
                    .filterValues { it > 0L }
                    .entries
                    .sortedByDescending { it.value }
                    .map { it.key to it.value }
            }
            shown.forEach { (category, bytes) ->
                ScanStageLine(
                    title = stringResource(category.titleRes),
                    value = bytes?.let(ByteFormatter::format),
                    status = if (bytes == null) StageStatus.WAITING else StageStatus.DONE,
                )
            }
            ScanStageLine(
                title = stringResource(CleanCategory.DUPLICATE.titleRes),
                value = null,
                status = if (state.scanHashing) StageStatus.RUNNING else StageStatus.WAITING,
            )
            val hashTotal = state.scanHashTotalBytes
            when {
                indexing -> AccentProgressBar(progress = indexingProgress(state.scanProgressFiles))
                state.scanHashing && hashTotal > 0L -> AccentProgressBar(
                    progress = 0.5f + 0.5f * (state.scanHashDoneBytes.toFloat() / hashTotal.toFloat()),
                )
                else -> AccentProgressBar(progress = 0.5f)
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    PillButton(
        text = stringResource(R.string.cancel),
        onClick = onCancel,
        style = PillStyle.INK_OUTLINE,
    )
}

@Composable
private fun ScanStageLine(title: String, value: String?, status: StageStatus) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        when (status) {
            StageStatus.DONE -> Icon(Icons.Outlined.Check, contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
            StageStatus.RUNNING -> CircularProgressIndicator(color = Accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            StageStatus.WAITING -> Text("•", color = OnCardSoft, fontSize = 20.sp, modifier = Modifier.size(20.dp), textAlign = TextAlign.Center)
        }
        Text(
            title,
            color = if (status == StageStatus.WAITING) OnCardSoft else OnCard,
            fontWeight = AppWeights.Strong,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
        )
        if (value != null) Text(value, color = Accent, fontWeight = AppWeights.Giant, fontSize = 15.sp)
    }
}


/** The Smart scan on Home: the robot looks through the phone and says at once what it finds. */
@Composable
internal fun ScanStage(state: CleanerUiState, page: androidx.compose.ui.unit.Dp, onCancel: () -> Unit) {
    val found = state.scanFoundByCategory
    val bytes = found?.values?.sum() ?: 0L
    val locale = LocalConfiguration.current.locales[0]
    com.bangiapps.aicleaner.ui.guide.StageLayout(
        page = page,
        stage = { com.bangiapps.aicleaner.ui.guide.Stage(RobotPose.SEARCHING, gesture = state.scanHashing, searching = true) },
    ) {
        Text(
            // Never "0 B": until something is found, the files being checked are the news.
            if (bytes > 0L) {
                stringResource(R.string.home_scan_label) + " " + ByteFormatter.format(bytes)
            } else {
                pluralStringResource(R.plurals.scan_files_checking, state.scanProgressFiles, state.scanProgressFiles)
            },
            color = com.bangiapps.aicleaner.ui.theme.Ink,
            fontSize = 26.sp,
            lineHeight = 31.sp,
            fontWeight = AppWeights.Giant,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.guide_scan_say),
            color = InkSoft,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = AppWeights.Strong,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 14.dp),
        )
        val hashTotal = state.scanHashTotalBytes
        AccentProgressBar(
            progress = when {
                found == null -> indexingProgress(state.scanProgressFiles)
                state.scanHashing && hashTotal > 0L -> 0.5f + 0.5f * (state.scanHashDoneBytes.toFloat() / hashTotal.toFloat())
                else -> 0.5f
            },
        )
        Spacer(Modifier.height(14.dp))
        SurfaceCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ScanStageLine(
                    title = stringResource(R.string.smart_scan_files_label),
                    value = NumberFormat.getIntegerInstance(locale).format(state.scanProgressFiles),
                    status = if (found == null) StageStatus.RUNNING else StageStatus.DONE,
                )
                found.orEmpty()
                    .filterKeys { it != CleanCategory.DUPLICATE }
                    .filterValues { it > 0L }
                    .entries.sortedByDescending { it.value }
                    .take(SCAN_LINES)
                    .forEachIndexed { index, (category, size) ->
                        androidx.compose.runtime.key(category) {
                            Box(Modifier.enter(index + 1)) { ScanStageLine(stringResource(category.titleRes), ByteFormatter.format(size), StageStatus.DONE) }
                        }
                    }
                if (state.scanHashing) ScanStageLine(stringResource(CleanCategory.DUPLICATE.titleRes), null, StageStatus.RUNNING)
            }
        }
        Spacer(Modifier.height(12.dp))
        PillButton(text = stringResource(R.string.cancel), onClick = onCancel, style = PillStyle.SOFT)
    }
}

private const val SCAN_LINES = 3
