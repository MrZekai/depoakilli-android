package com.bangiapps.aicleaner.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.StorageFileType
import com.bangiapps.aicleaner.model.StorageSnapshot
import com.bangiapps.aicleaner.model.StorageTypeStat
import com.bangiapps.aicleaner.ui.common.MakeRoomShapes
import com.bangiapps.aicleaner.ui.motion.motionOn
import com.bangiapps.aicleaner.ui.motion.press
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.CardRule
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.Mint
import java.text.NumberFormat
import kotlinx.coroutines.delay

/** One block of the map; only measured bytes, never an estimate. */
internal data class MapPart(val key: Key, val bytes: Long) {
    enum class Key(val titleRes: Int) {
        PHOTOS(R.string.storage_type_images),
        VIDEOS(R.string.storage_type_videos),
        FILES(R.string.home_map_files),
        APPS(R.string.home_map_rest),
        USED(R.string.home_map_used),
        FREE(R.string.home_map_free),
        ;

        /** Free space and the plain "used" block have no page of their own. */
        val opens: Boolean get() = this != FREE && this != USED
    }
}

internal object StorageMapRules {
    /** Blocks thinner than this share are merged into the files block. */
    private const val MIN_SHARE = 0.02

    /** Before a scan only used and free space are known, so only those are shown. */
    fun parts(storage: StorageSnapshot, types: List<StorageTypeStat>): List<MapPart> {
        if (storage.totalBytes <= 0L) return emptyList()
        val free = MapPart(MapPart.Key.FREE, storage.availableBytes)
        val photos = types.filter { it.type == StorageFileType.IMAGES }.sumOf(StorageTypeStat::totalBytes)
        val videos = types.filter { it.type == StorageFileType.VIDEOS }.sumOf(StorageTypeStat::totalBytes)
        val files = types.sumOf(StorageTypeStat::totalBytes) - photos - videos
        val known = photos + videos + files
        // A card larger than the internal storage would make the rest negative: show the plain split.
        if (known <= 0L || known > storage.usedBytes) {
            return listOf(MapPart(MapPart.Key.USED, storage.usedBytes), free).filter { it.bytes > 0L }
        }
        val smallest = (storage.totalBytes * MIN_SHARE).toLong()
        val named = listOf(MapPart(MapPart.Key.PHOTOS, photos), MapPart(MapPart.Key.VIDEOS, videos))
        val (shown, tiny) = named.partition { it.bytes >= smallest }
        return (
            shown +
                MapPart(MapPart.Key.FILES, files + tiny.sumOf(MapPart::bytes)) +
                MapPart(MapPart.Key.APPS, storage.usedBytes - known) +
                free
            ).filter { it.bytes > 0L }
    }
}

/** The biggest box is filled this high. */
private const val FULL_FILL = .72f

/**
 * What fills the phone: one box per part, biggest first, each with its name,
 * its size and its share, filled from the bottom like a glass. Boxes drawn to
 * scale left the small ones without a name and too small to tap.
 */
@Composable
internal fun StorageMap(
    storage: StorageSnapshot,
    types: List<StorageTypeStat>,
    modifier: Modifier = Modifier,
    /** Null before a scan: there is nothing to open yet. */
    onPart: ((MapPart.Key) -> Unit)? = null,
) {
    val parts = remember(storage, types) { StorageMapRules.parts(storage, types).sortedByDescending(MapPart::bytes) }
    // Free space is not something that fills the phone.
    val biggest = parts.firstOrNull { it.key != MapPart.Key.FREE }
    val percent = NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0])
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val (boxes, free) = parts.partition { it.key != MapPart.Key.FREE }
        boxes.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { column, part ->
                    MapBox(
                        part = part,
                        share = percent.format(part.bytes.toDouble() / storage.totalBytes),
                        fill = if (biggest == null) 0f else FULL_FILL * part.bytes / biggest.bytes,
                        color = if (part == biggest) Mint else CardRule,
                        order = row * 2 + column,
                        onClick = onPart?.takeIf { part.key.opens }?.let { { it(part.key) } },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
        // Nothing to open behind it, so it does not look like something to tap.
        free.forEach { part ->
            Text(
                stringResource(part.key.titleRes) + ": " + ByteFormatter.format(part.bytes) + " · " + percent.format(part.bytes.toDouble() / storage.totalBytes),
                color = InkSoft,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = AppWeights.Strong,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun MapBox(part: MapPart, share: String, fill: Float, color: Color, order: Int, onClick: (() -> Unit)?, modifier: Modifier) {
    val touch = remember { MutableInteractionSource() }
    // The fill rises once; scrolling back finds it full.
    var grown by rememberSaveable { mutableStateOf(false) }
    val moving = motionOn()
    val rise = remember { Animatable(if (grown || !moving) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (rise.value < 1f) {
            delay(250L + order * 120L)
            rise.animateTo(1f, tween(900, easing = CubicBezierEasing(.2f, 1.2f, .4f, 1f)))
        }
        grown = true
    }
    Column(
        modifier
            .press(touch)
            .heightIn(min = 132.dp)
            .clip(MakeRoomShapes.Card)
            .background(CardBg)
            .drawBehind {
                val tall = size.height * fill * rise.value
                drawRect(color, Offset(0f, size.height - tall), Size(size.width, tall))
            }
            .then(if (onClick != null) Modifier.clickable(touch, LocalIndication.current, role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(part.key.titleRes), color = Ink, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = AppWeights.Title)
        Column(Modifier.padding(top = 10.dp)) {
            Text(ByteFormatter.format(part.bytes), color = Ink, fontSize = 23.sp, lineHeight = 28.sp, fontWeight = AppWeights.Giant)
            Text(share, color = InkSoft, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = AppWeights.Strong)
        }
    }
}
