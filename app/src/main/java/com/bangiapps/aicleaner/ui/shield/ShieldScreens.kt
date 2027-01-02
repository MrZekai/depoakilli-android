package com.bangiapps.aicleaner.ui.shield

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.CleanableItem
import com.bangiapps.aicleaner.shield.DocumentKind
import com.bangiapps.aicleaner.shield.ShieldState
import com.bangiapps.aicleaner.ui.common.AccentProgressBar
import com.bangiapps.aicleaner.ui.common.AppSheet
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.SurfaceCard
import com.bangiapps.aicleaner.ui.media.MediaPreviewContent
import com.bangiapps.aicleaner.ui.media.MediaPreviewFile
import com.bangiapps.aicleaner.ui.media.rememberThumbnail
import com.bangiapps.aicleaner.ui.robot.Robot
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.Turquoise

/** What the plan page shows about the shield; provided by CleanerApp. */
internal class ShieldEntry(private val live: State<ShieldState>, val items: List<CleanableItem>, val onOpen: () -> Unit) {
    /** Read where it is shown: the count moves every second and must not redraw the whole app. */
    val state: ShieldState get() = live.value
}

internal val LocalShieldEntry = compositionLocalOf<ShieldEntry?> { null }

internal fun DocumentKind.titleRes(): Int = when (this) {
    DocumentKind.RECEIPT -> R.string.shield_kind_receipt
    DocumentKind.BANK -> R.string.shield_kind_bank
    DocumentKind.ID -> R.string.shield_kind_id
    DocumentKind.TRAVEL -> R.string.shield_kind_travel
    DocumentKind.CODES -> R.string.shield_kind_codes
    DocumentKind.OFFICIAL -> R.string.shield_kind_official
    DocumentKind.LOCKED -> R.string.shield_kind_locked
}

/** "Reading the text in your files: 120 of 430", while it runs. */
@Composable
internal fun ShieldReadingLine(entry: ShieldEntry) {
    if (!entry.state.reading || entry.state.total <= 0) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
        Text(
            stringResource(R.string.shield_reading, entry.state.done, entry.state.total),
            color = InkSoft,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = AppWeights.Strong,
        )
        AccentProgressBar(
            progress = entry.state.done.toFloat() / entry.state.total,
            color = Turquoise,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
    }
}

/** "41 documents protected" with what they are; opens the list. */
@Composable
internal fun ShieldCard(entry: ShieldEntry) {
    SurfaceCard(Modifier.padding(top = 6.dp).clickable(role = Role.Button, onClick = entry.onOpen), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Robot(RobotPose.GUARDING, width = 84.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    if (entry.items.isEmpty()) stringResource(R.string.shield_title) else pluralStringResource(R.plurals.shield_count, entry.items.size, entry.items.size),
                    color = OnCard,
                    fontSize = 18.sp,
                    lineHeight = 23.sp,
                    fontWeight = AppWeights.Title,
                )
                val kinds = entry.items.mapNotNull(CleanableItem::documentKind).groupingBy { it }.eachCount().entries
                    .sortedByDescending { it.value }.take(3)
                val line = if (kinds.isEmpty()) stringResource(R.string.shield_none) else kinds.map { stringResource(it.key.titleRes()) }.joinToString(", ")
                Text(line, color = OnCardSoft, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** Every protected file, what it looks like, and the way out when the robot is wrong. */
@Composable
internal fun ProtectedScreen(
    items: List<CleanableItem>,
    state: ShieldState,
    latinOnlyPhone: Boolean,
    onRelease: (CleanableItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var opened by remember { mutableStateOf<CleanableItem?>(null) }
    PageFrame(modifier = modifier) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "shield-head") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (items.isEmpty()) stringResource(R.string.shield_none) else pluralStringResource(R.plurals.shield_count, items.size, items.size),
                            color = Ink,
                            fontSize = 26.sp,
                            lineHeight = 31.sp,
                            fontWeight = AppWeights.Giant,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.shield_body), color = Ink, fontSize = 15.sp, lineHeight = 21.sp)
                    }
                    Robot(RobotPose.GUARDING, width = 104.dp)
                }
            }
            item(key = "shield-reading") { ShieldReadingLine(ShieldEntry(rememberUpdatedState(state), items) {}) }
            items(items, key = { it.id }) { item ->
                SurfaceCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        Modifier.clickable(role = Role.Button) { opened = item },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Thumbnail(item)
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource((item.documentKind ?: DocumentKind.OFFICIAL).titleRes()),
                                color = OnCard,
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                fontWeight = AppWeights.Title,
                            )
                            Text(item.name, color = OnCardSoft, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(ByteFormatter.format(item.sizeBytes), color = OnCardSoft, fontSize = 13.sp, lineHeight = 17.sp)
                        }
                    }
                    LinkButton(stringResource(R.string.shield_release), onClick = { onRelease(item) }, color = Accent)
                }
            }
            item(key = "shield-note") {
                val notes = listOfNotNull(
                    stringResource(R.string.shield_note),
                    stringResource(R.string.shield_not_read),
                    if (latinOnlyPhone) null else stringResource(R.string.shield_latin),
                )
                notes.forEach { note ->
                    Text(note, color = InkSoft, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp))
                }
            }
        }
    }
    opened?.let { item ->
        AppSheet(onDismiss = { opened = null }) {
            Box(Modifier.fillMaxWidth().height(420.dp).clip(RoundedCornerShape(16.dp))) {
                MediaPreviewContent(MediaPreviewFile(item.uri, item.name, item.mimeType, item.sizeBytes))
            }
        }
    }
}

@Composable
private fun Thumbnail(item: CleanableItem) {
    val picture by rememberThumbnail(item.uri, item.mimeType)
    Box(
        Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(CardChip),
        contentAlignment = Alignment.Center,
    ) {
        val shown = picture
        if (shown != null) {
            Image(shown, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Outlined.Description, contentDescription = null, tint = Accent, modifier = Modifier.size(26.dp))
        }
    }
}
