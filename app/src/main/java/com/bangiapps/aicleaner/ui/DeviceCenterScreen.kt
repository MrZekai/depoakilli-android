package com.bangiapps.aicleaner.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.ScanFocus
import com.bangiapps.aicleaner.model.SuggestionTool
import com.bangiapps.aicleaner.model.ToolSuggestion
import com.bangiapps.aicleaner.ui.common.CardDivider
import com.bangiapps.aicleaner.ui.common.CardRow
import com.bangiapps.aicleaner.ui.common.IconChip
import com.bangiapps.aicleaner.ui.common.MainButton
import com.bangiapps.aicleaner.ui.common.MakeRoomShapes
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SurfaceCard
import com.bangiapps.aicleaner.ui.common.giantLabelSize
import com.bangiapps.aicleaner.ui.guide.RobotSays
import com.bangiapps.aicleaner.ui.motion.AppsScene
import com.bangiapps.aicleaner.ui.motion.DownloadsScene
import com.bangiapps.aicleaner.ui.motion.MediaScene
import com.bangiapps.aicleaner.ui.motion.SimilarScene
import com.bangiapps.aicleaner.ui.motion.enter
import com.bangiapps.aicleaner.ui.motion.press
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft

internal enum class LegalPage(@StringRes val titleRes: Int) {
    PRIVACY(R.string.privacy_policy),
    TERMS(R.string.terms_of_service),
    ABOUT(R.string.about_app),
    LICENSES(R.string.open_source_licenses),
}

/** One tool: a tile of the grid ([scene]) or a row of the list ([icon]). */
private data class Tool(
    val title: String,
    val subtitle: String,
    val icon: ImageVector?,
    /** Suggested size or a plain fact; null when there is nothing to say (never "0"). */
    val value: String?,
    /** Longer description for TalkBack. */
    val description: String,
    val onClick: () -> Unit,
    val scene: (@Composable () -> Unit)? = null,
) {
    val spoken: String get() = listOfNotNull(title, value, description).joinToString(". ")
}

/**
 * Tools: the robot names what takes the most space, then four big tiles with a
 * moving scene, the other tools as rows in one card and the storage map. A
 * value is the suggested amount from [ToolSuggestion], the same call the tool
 * screen makes (C1); Apps and Storage show a plain fact instead.
 */
@Composable
internal fun DeviceCenterScreen(
    state: CleanerUiState,
    onScan: (ScanFocus) -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenAppManager: () -> Unit,
    modifier: Modifier = Modifier,
    /** Faz 3A-2: about how much shrinking saves (null before the first look); the row needs the switch. */
    videoSavingBytes: Long? = null,
    onOpenVideos: (() -> Unit)? = null,
    /** Faz 3B-1: bytes of the similar frames offered (null before the first look); the tile needs the switch. */
    similarBytes: Long? = null,
    onOpenSimilar: (() -> Unit)? = null,
    /** Faz 3C: Personal Plan and ready-made filters (open to everyone; behind their switch). */
    onOpenPlan: (() -> Unit)? = null,
    onOpenFilters: (() -> Unit)? = null,
    /** Null leaves the storage map out. */
    onMapPart: ((MapPart.Key) -> Unit)? = null,
) {
    val smartPlan = state.smartSummary()?.plan
    fun size(bytes: Long?): String? = bytes?.takeIf { it > 0L }?.let(ByteFormatter::format)
    fun suggested(tool: SuggestionTool): String? = size(smartPlan?.let { ToolSuggestion.suggestedBytes(tool, it) })
    val unusedApps = state.findingsUnusedApps()?.size?.takeIf { it > 0 }
    val appsValue = unusedApps?.let { pluralStringResource(R.plurals.tools_apps_unused, it, it) }
    val storageValue = HomeLogic.usedPercent(state.storage.totalBytes, state.storage.availableBytes)?.let { percent ->
        val formatted = java.text.NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0]).format(percent / 100.0)
        stringResource(R.string.tools_storage_full, formatted)
    }
    val videos = onOpenVideos?.takeIf { com.bangiapps.aicleaner.rewards.FeatureSwitches.VIDEO_COMPRESSION_AVAILABLE }
    val similar = onOpenSimilar?.takeIf { com.bangiapps.aicleaner.rewards.FeatureSwitches.SIMILAR_PHOTOS_AVAILABLE }
    val personal = com.bangiapps.aicleaner.rewards.FeatureSwitches.PERSONAL_PLAN_AVAILABLE

    val tiles = listOfNotNull(
        // Faz 3B-1: similar photos (on-device model); shown only while the switch is on.
        similar?.let { open ->
            Tool(
                stringResource(R.string.similar_title),
                stringResource(R.string.similar_tools_detail),
                null,
                size(similarBytes),
                stringResource(R.string.similar_tools_detail),
                open,
            ) { SimilarScene() }
        },
        Tool(
            stringResource(R.string.scan_focus_downloads),
            stringResource(R.string.tools_row_downloads_sub),
            null,
            suggested(SuggestionTool.DOWNLOADS),
            stringResource(R.string.tools_downloads_subtitle) + " " + stringResource(R.string.tools_apk_subtitle),
            { onScan(ScanFocus.DOWNLOADS) },
        ) { DownloadsScene() },
        // Apps and app cache share one screen with two tabs (C4).
        Tool(
            stringResource(R.string.home_hard_apps),
            stringResource(R.string.tools_row_apps_sub),
            null,
            appsValue,
            stringResource(R.string.app_manager_subtitle) + " " + stringResource(R.string.cache_manager_subtitle),
            onOpenAppManager,
        ) { AppsScene() },
        Tool(
            stringResource(R.string.category_whatsapp),
            stringResource(R.string.tools_row_whatsapp_sub),
            null,
            suggested(SuggestionTool.WHATSAPP),
            stringResource(R.string.whatsapp_cleaner_subtitle_v050),
            onOpenWhatsApp,
        ) { MediaScene() },
    )
    val rows = listOfNotNull(
        onOpenPlan?.takeIf { personal }?.let { open ->
            Tool(
                stringResource(R.string.plan_title),
                stringResource(R.string.plan_tools_sub),
                Icons.Outlined.Flag,
                null,
                stringResource(R.string.plan_tools_sub),
                open,
            )
        },
        Tool(
            stringResource(R.string.category_large_files),
            stringResource(R.string.tools_row_large_sub),
            Icons.Outlined.VideoFile,
            suggested(SuggestionTool.LARGE_FILES),
            stringResource(R.string.large_files_tool_subtitle_v050),
            { onScan(ScanFocus.LARGE_FILES) },
        ),
        // Faz 3A-2: shrinking videos without deleting; shown only while the switch is on.
        videos?.let { open ->
            Tool(
                stringResource(R.string.video_title),
                stringResource(R.string.video_tools_detail),
                Icons.Outlined.VideoFile,
                size(videoSavingBytes),
                stringResource(R.string.video_tools_detail),
                open,
            )
        },
        Tool(
            stringResource(R.string.category_duplicates),
            stringResource(R.string.tools_row_duplicates_sub),
            Icons.Outlined.ContentCopy,
            suggested(SuggestionTool.DUPLICATES),
            stringResource(R.string.duplicates_tool_subtitle_v050),
            { onScan(ScanFocus.DUPLICATES) },
        ),
        // Storage Analyzer and Storage change share one screen with two tabs (C4).
        Tool(
            stringResource(R.string.tool_storage),
            stringResource(R.string.tools_row_storage_sub),
            Icons.Outlined.Storage,
            storageValue,
            stringResource(R.string.storage_analyzer_subtitle) + " " + stringResource(R.string.tools_storage_change_subtitle),
            { onScan(ScanFocus.ANALYZE) },
        ),
        onOpenFilters?.takeIf { personal }?.let { open ->
            Tool(
                stringResource(R.string.filters_tools),
                stringResource(R.string.filters_tools_sub),
                Icons.Outlined.FilterList,
                null,
                stringResource(R.string.filters_tools_sub),
                open,
            )
        },
    )

    val biggest = remember(state.storage, state.summary.storageTypes) {
        StorageMapRules.parts(state.storage, state.summary.storageTypes).filter { it.key.opens }.maxByOrNull(MapPart::bytes)
    }
    val title = biggest?.let { stringResource(R.string.tools_most, stringResource(it.key.titleRes), ByteFormatter.format(it.bytes)) }
    val saving = videoSavingBytes?.takeIf { it > 0L }
    val say = if (title != null && saving != null) {
        stringResource(R.string.tools_shrink_say, ByteFormatter.format(saving))
    } else {
        stringResource(R.string.guide_tools_say)
    }

    PageFrame(modifier = modifier) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
        // Room for a tile's title: half the page less the margins, the gap and the tile's padding.
        val titleRoom = (maxWidth - 40.dp - 12.dp) / 2 - 28.dp
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // The last part ends above the banner and the menu, never under them.
                contentPadding = PaddingValues(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "tools-say") {
                    RobotSays(title = title, text = say, pose = RobotPose.WAITING)
                }
                if (videos != null && saving != null) {
                    item(key = "tools-shrink") {
                        MainButton(label = stringResource(R.string.video_title), onClick = videos, modifier = Modifier.enter(2))
                    }
                }
                if (!state.hasAllFilesAccess) {
                    item(key = "tools-access") {
                        PermissionToolCard(
                            title = stringResource(R.string.all_files_access_title),
                            subtitle = stringResource(R.string.all_files_access_description),
                            action = stringResource(R.string.grant_access),
                            onClick = onRequestAllFilesAccess,
                        )
                    }
                }
                item(key = "tools-what") { Heading(stringResource(R.string.tools_what)) }
                itemsIndexed(tiles.chunked(2), key = { _, pair -> "tools-" + pair.first().title }) { index, pair ->
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min).enter(3 + index),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { Tile(it, titleRoom, Modifier.weight(1f).fillMaxHeight()) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item(key = "tools-rest") { Heading(stringResource(R.string.tools_rest)) }
                item(key = "tools-list") {
                    SurfaceCard {
                        rows.forEachIndexed { index, row ->
                            if (index > 0) CardDivider()
                            CardRow(
                                title = row.title,
                                detail = row.subtitle,
                                status = row.value,
                                icon = row.icon,
                                onClick = row.onClick,
                                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = row.spoken },
                            )
                        }
                    }
                }
                if (onMapPart != null && state.summary.storageTypes.isNotEmpty()) {
                    item(key = "tools-map-title") {
                        Column {
                            Heading(stringResource(R.string.guide_map_title))
                            Text(stringResource(R.string.guide_map_hint), color = InkSoft, fontSize = 14.sp, lineHeight = 19.sp)
                        }
                    }
                    item(key = "tools-map") {
                        StorageMap(state.storage, state.summary.storageTypes, onPart = onMapPart)
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        color = Ink,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        fontWeight = AppWeights.Giant,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).semantics { heading() },
    )
}

@Composable
private fun Tile(tool: Tool, titleRoom: Dp, modifier: Modifier = Modifier) {
    val touch = remember { MutableInteractionSource() }
    Surface(
        onClick = tool.onClick,
        interactionSource = touch,
        modifier = modifier.press(touch).semantics(mergeDescendants = true) { contentDescription = tool.spoken },
        color = CardBg,
        contentColor = OnCard,
        shape = MakeRoomShapes.Card,
    ) {
        Column(Modifier.padding(start = 14.dp, top = 10.dp, end = 14.dp, bottom = 14.dp)) {
            tool.scene?.invoke()
            // The card speaks for the whole tile.
            Column(Modifier.padding(top = 8.dp).clearAndSetSemantics {}) {
                TileTitle(tool.title, titleRoom)
                if (tool.value != null) {
                    Text(
                        tool.value,
                        color = Accent,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        fontWeight = AppWeights.Strong,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}

/** Wraps between words or at a hyphen; a word wider than [room] gets smaller letters, never a break inside it. */
@Composable
private fun TileTitle(title: String, room: Dp) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.merge(TextStyle(fontWeight = AppWeights.Title))
    val roomPx = with(LocalDensity.current) { room.roundToPx() }
    val (shown, size) = remember(title, roomPx, style) {
        fun fits(word: String, sp: Float) =
            measurer.measure(word, style.merge(TextStyle(fontSize = sp.sp)), softWrap = false, maxLines = 1).size.width <= roomPx
        val split = title.split(' ').joinToString(" ") { if (fits(it, 16f)) it else it.replace("-", "-\n") }
        split to giantLabelSize(split, 16f, ::fits)
    }
    Text(shown, color = OnCard, fontSize = size.sp, lineHeight = (size * 1.25f).sp, fontWeight = AppWeights.Title)
}

@Composable
internal fun PermissionToolCard(title: String, subtitle: String, action: String, onClick: () -> Unit) {
    SurfaceCard(contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconChip(Icons.Outlined.Security)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = OnCard, fontWeight = AppWeights.Title)
                Text(subtitle, color = OnCardSoft, fontSize = 13.sp, lineHeight = 17.sp)
            }
        }
        PillButton(text = action, onClick = onClick, style = PillStyle.PRIMARY, modifier = Modifier.padding(top = 12.dp))
    }
}
