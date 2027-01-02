package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.CardLine
import com.bangiapps.aicleaner.ui.theme.CardRule
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.OnAccent
import com.bangiapps.aicleaner.ui.theme.Turquoise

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

/**
 * What fills the phone: one box per part, biggest first, each with its name,
 * its size and a bar for its share. Boxes drawn to scale left the small ones
 * without a name and too small to tap.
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
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        parts.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { part ->
                    MapBox(
                        part = part,
                        share = (part.bytes.toDouble() / storage.totalBytes).toFloat().coerceIn(0f, 1f),
                        onClick = onPart?.takeIf { part.key.opens }?.let { { it(part.key) } },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MapBox(part: MapPart, share: Float, onClick: (() -> Unit)?, modifier: Modifier) {
    val (ground, text) = part.key.colors()
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .heightIn(min = 92.dp)
            .clip(shape)
            .background(ground)
            .border(1.dp, if (ground == CardBg) CardLine else ground, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                stringResource(part.key.titleRes),
                color = text,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = AppWeights.Strong,
                modifier = Modifier.weight(1f),
            )
            if (onClick != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = text, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.padding(top = 8.dp)) {
            Text(ByteFormatter.format(part.bytes), color = text, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = AppWeights.Giant, maxLines = 1)
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(5.dp).clip(CircleShape).background(text.copy(alpha = .22f))) {
                Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(text, CircleShape))
            }
        }
    }
}

private fun MapPart.Key.colors(): Pair<Color, Color> = when (this) {
    MapPart.Key.PHOTOS, MapPart.Key.USED -> Accent to OnAccent
    MapPart.Key.VIDEOS -> Ink to OnAccent
    MapPart.Key.FILES -> Turquoise to Ink
    MapPart.Key.APPS -> CardRule to Ink
    MapPart.Key.FREE -> CardBg to Ink
}
