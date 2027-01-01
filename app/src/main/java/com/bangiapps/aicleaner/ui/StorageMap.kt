package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
    }
}

/** A block's place on the map, in fractions of its width and height. */
internal data class MapBlock(val part: MapPart, val x: Float, val y: Float, val w: Float, val h: Float)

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

    /**
     * Splits the area in two halves of similar weight until every part has its
     * own block, always across the longer side. Areas match the bytes exactly.
     */
    fun layout(parts: List<MapPart>, aspect: Float): List<MapBlock> {
        val out = mutableListOf<MapBlock>()
        fun place(list: List<MapPart>, x: Float, y: Float, w: Float, h: Float) {
            if (list.isEmpty()) return
            if (list.size == 1) {
                out += MapBlock(list[0], x, y, w, h)
                return
            }
            val total = list.sumOf(MapPart::bytes).toDouble()
            var cut = 1
            var best = Double.MAX_VALUE
            var sum = 0L
            for (i in 0 until list.size - 1) {
                sum += list[i].bytes
                val off = kotlin.math.abs(sum / total - 0.5)
                if (off < best) {
                    best = off
                    cut = i + 1
                }
            }
            val share = (list.take(cut).sumOf(MapPart::bytes) / total).toFloat()
            if (w * aspect >= h) {
                place(list.take(cut), x, y, w * share, h)
                place(list.drop(cut), x + w * share, y, w * (1 - share), h)
            } else {
                place(list.take(cut), x, y, w, h * share)
                place(list.drop(cut), x, y + h * share, w, h * (1 - share))
            }
        }
        place(parts.sortedByDescending(MapPart::bytes), 0f, 0f, 1f, 1f)
        return out
    }
}

/** What fills the phone, drawn to scale. */
@Composable
internal fun StorageMap(storage: StorageSnapshot, types: List<StorageTypeStat>, height: Dp, modifier: Modifier = Modifier) {
    val parts = remember(storage, types) { StorageMapRules.parts(storage, types) }
    if (parts.isEmpty()) return
    val spoken = parts.map { stringResource(it.key.titleRes) + " " + ByteFormatter.format(it.bytes) }.joinToString(", ")
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        val width = maxWidth
        val blocks = remember(parts, width, height) { StorageMapRules.layout(parts, width / height) }
        blocks.forEach { block ->
            val w = width * block.w
            val h = height * block.h
            val (ground, text) = block.part.key.colors()
            Box(
                Modifier
                    .offset(x = width * block.x, y = height * block.y)
                    .size(w, h)
                    .padding(1.5.dp)
                    .background(ground, RoundedCornerShape(10.dp))
                    .border(1.dp, if (ground == CardBg) CardLine else ground, RoundedCornerShape(10.dp)),
            ) {
                if (w >= 84.dp && h >= 42.dp) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            stringResource(block.part.key.titleRes),
                            color = text,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = AppWeights.Strong,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            ByteFormatter.format(block.part.bytes),
                            color = text,
                            fontSize = 14.sp,
                            lineHeight = 17.sp,
                            fontWeight = AppWeights.Giant,
                            maxLines = 1,
                        )
                    }
                }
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
