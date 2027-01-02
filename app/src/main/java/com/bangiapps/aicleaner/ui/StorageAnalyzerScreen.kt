package com.bangiapps.aicleaner.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.IndexedFile
import com.bangiapps.aicleaner.model.StorageFileType
import com.bangiapps.aicleaner.model.StorageTypeStat
import com.bangiapps.aicleaner.ui.motion.motionOn
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.CardLine
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.Mint
import com.bangiapps.aicleaner.ui.theme.Notice
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.PageBg
import com.bangiapps.aicleaner.ui.theme.Turquoise
import kotlin.math.roundToInt

// Faz 5: Accent page and black cards; the per-type chart colours are at the end of the file.
private val AnalyzerBackground = PageBg
private val AnalyzerCard = CardBg
private val AnalyzerCardAlt = CardChip
private val AnalyzerTextSecondary = OnCardSoft
private val AnalyzerCyan = Accent
private val AnalyzerGreen = Accent
private val AnalyzerAmber = Notice

@Composable
internal fun StorageAnalyzerScreen(
    state: CleanerUiState,
    onRequestAllFilesAccess: () -> Unit,
    onScan: () -> Unit,
    onReviewType: (StorageFileType) -> Unit,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit = onScan,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = AnalyzerBackground,
        contentColor = Ink,
    ) {
        when {
            !state.hasAllFilesAccess -> AnalyzerAccessRequired(
                onRequest = onRequestAllFilesAccess,
            )

            state.scanning -> AnalyzerScanning(state)

            !state.lastScanCompleted -> AnalyzerEmpty(
                onScan = onScan,
            )

            else -> AnalyzerResults(
                state = state,
                onScan = onRefresh,
                onReviewType = onReviewType,
            )
        }
    }
}

@Composable
private fun AnalyzerAccessRequired(
    onRequest: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = AnalyzerCard),
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    color = AnalyzerCyan.copy(alpha = .14f),
                    shape = CircleShape,
                ) {
                    Icon(
                        Icons.Outlined.Storage,
                        contentDescription = null,
                        tint = AnalyzerCyan,
                        modifier = Modifier
                            .padding(18.dp)
                            .size(44.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.all_files_access_title),
                    color = OnCard,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                )

                Text(
                    text = stringResource(R.string.all_files_access_clean_screen),
                    color = AnalyzerTextSecondary,
                )

                Button(
                    onClick = onRequest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.grant_access))
                }
            }
        }
    }
}

@Composable
private fun AnalyzerScanning(
    state: CleanerUiState,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = AnalyzerCard),
            shape = RoundedCornerShape(28.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(84.dp),
                        color = Accent,
                        trackColor = CardChip,
                        strokeWidth = 7.dp,
                    )
                    Icon(
                        Icons.Outlined.Storage,
                        contentDescription = null,
                        tint = AnalyzerGreen,
                        modifier = Modifier.size(32.dp),
                    )
                }

                Spacer(Modifier.width(16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = stringResource(R.string.storage_analyzer_title),
                        color = OnCard,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = stringResource(R.string.storage_analyzer_scanning_subtitle),
                        color = OnCard.copy(alpha = .84f),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnalyzerMetric(
                value = state.scanProgressFiles.toString(),
                label = stringResource(R.string.smart_scan_files_label),
                icon = Icons.Outlined.InsertDriveFile,
                modifier = Modifier.weight(1f),
            )
            AnalyzerMetric(
                value = state.scanProgressDirectories.toString(),
                label = stringResource(R.string.smart_scan_folders_label),
                icon = Icons.Outlined.Folder,
                modifier = Modifier.weight(1f),
            )
        }

        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = Ink,
            trackColor = InkSoft.copy(alpha = .25f),
        )
    }
}

@Composable
private fun AnalyzerEmpty(
    onScan: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = AnalyzerCard),
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    color = AnalyzerCyan.copy(alpha = .14f),
                    shape = CircleShape,
                ) {
                    Icon(
                        Icons.Outlined.Storage,
                        contentDescription = null,
                        tint = AnalyzerCyan,
                        modifier = Modifier
                            .padding(20.dp)
                            .size(48.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.storage_analyzer_title),
                    color = OnCard,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                )

                Text(
                    text = stringResource(R.string.storage_analyzer_empty_subtitle),
                    color = AnalyzerTextSecondary,
                )

                Button(
                    onClick = onScan,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.start_scan))
                }
            }
        }
    }
}

@Composable
private fun AnalyzerResults(
    state: CleanerUiState,
    onScan: () -> Unit,
    onReviewType: (StorageFileType) -> Unit,
) {
    val summary = state.summary
    val totalIndexedBytes = summary.scannedBytes.coerceAtLeast(0L)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 16.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        item {
            AnalyzerHero(
                scannedFileCount = summary.scannedFileCount,
                scannedBytes = totalIndexedBytes,
                freeBytes = state.storage.availableBytes,
            )
        }

        item {
            Text(
                text = stringResource(R.string.storage_analyzer_types_title),
                color = Ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
            )
        }

        if (summary.storageTypes.isEmpty()) {
            item {
                Surface(
                    color = AnalyzerCard,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(
                        text = stringResource(R.string.storage_analyzer_no_files),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        color = AnalyzerTextSecondary,
                    )
                }
            }
        } else {
            summary.storageTypes.forEach { stat ->
                item(key = stat.type.name, contentType = "storage_analyzer_type") {
                    AnalyzerTypeCard(
                        stat = stat,
                        totalIndexedBytes = totalIndexedBytes,
                        previews = summary.storagePreviews[stat.type].orEmpty().take(3),
                        onReview = { onReviewType(stat.type) },
                    )
                }
            }
        }

        if (summary.scanLimitReached) {
            item {
                Text(
                    text = stringResource(R.string.scan_limit_note_v050),
                    color = Ink,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        item {
            Surface(
                color = CardBg,
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Outlined.Security,
                        contentDescription = null,
                        tint = AnalyzerGreen,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = stringResource(R.string.storage_analyzer_truth_note),
                        color = OnCardSoft,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
        }

        item {
            TextButton(
                onClick = onScan,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = Ink),
            ) {
                Icon(
                    Icons.Outlined.Refresh,
                    contentDescription = null,
                )
                Spacer(Modifier.width(7.dp))
                Text(stringResource(R.string.cache_refresh))
            }
        }
    }
}

@Composable
private fun AnalyzerHero(
    scannedFileCount: Int,
    scannedBytes: Long,
    freeBytes: Long,
) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = AnalyzerCard),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.storage_analyzer_indexed_label),
                color = OnCard.copy(alpha = .78f),
                fontWeight = FontWeight.Bold,
            )

            Text(
                text = ByteFormatter.format(scannedBytes),
                color = Accent,
                fontSize = 36.sp,
                lineHeight = 39.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = stringResource(
                    R.string.storage_analyzer_indexed_summary,
                    scannedFileCount,
                    ByteFormatter.format(freeBytes),
                ),
                color = OnCard.copy(alpha = .86f),
            )
        }
    }
}

@Composable
private fun AnalyzerMetric(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.height(88.dp),
        colors = CardDefaults.cardColors(containerColor = AnalyzerCard),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = AnalyzerCyan.copy(alpha = .13f),
                shape = RoundedCornerShape(13.dp),
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = AnalyzerCyan,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(22.dp),
                )
            }

            Spacer(Modifier.width(9.dp))

            Column {
                Text(
                    text = value,
                    color = OnCard,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = label,
                    color = AnalyzerTextSecondary,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun AnalyzerTypeCard(
    stat: StorageTypeStat,
    totalIndexedBytes: Long,
    previews: List<IndexedFile>,
    onReview: () -> Unit,
) {
    val colors = analyzerTone(stat.type)
    val percent = if (totalIndexedBytes > 0L) {
        ((stat.totalBytes.toDouble() / totalIndexedBytes.toDouble()) * 100.0)
            .coerceIn(0.0, 100.0)
            .roundToInt()
    } else {
        0
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = AnalyzerCard),
        shape = RoundedCornerShape(21.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = colors.tone.copy(alpha = .14f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        analyzerIcon(stat.type),
                        contentDescription = null,
                        tint = colors.ink,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(25.dp),
                    )
                }

                Spacer(Modifier.width(11.dp))

                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(stat.type.titleRes),
                        color = OnCard,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.storage_analyzer_type_summary,
                            stat.fileCount,
                            stat.fileCount,
                            ByteFormatter.format(stat.totalBytes),
                            percent,
                        ),
                        color = AnalyzerTextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Text(
                    text = ByteFormatter.format(stat.totalBytes),
                    modifier = Modifier.padding(start = 8.dp),
                    color = colors.ink,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                )
            }

            ShareBar(
                share = if (totalIndexedBytes > 0L) (stat.totalBytes.toFloat() / totalIndexedBytes).coerceIn(0f, 1f) else 0f,
                color = colors.tone,
            )

            if (previews.isNotEmpty()) {
                Surface(
                    color = AnalyzerCardAlt,
                    shape = RoundedCornerShape(15.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.storage_analyzer_largest_examples),
                            color = colors.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )

                        previews.forEach { file ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = file.name,
                                    modifier = Modifier.weight(1f),
                                    color = OnCard,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = ByteFormatter.format(file.sizeBytes),
                                    color = AnalyzerTextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            TextButton(
                onClick = onReview,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.storage_analyzer_review_action),
                    color = colors.ink,
                    fontWeight = FontWeight.Black,
                )
            }
        }
    }
}

private fun analyzerIcon(type: StorageFileType): ImageVector = when (type) {
    StorageFileType.IMAGES -> Icons.Outlined.PhotoLibrary
    StorageFileType.VIDEOS -> Icons.Outlined.VideoFile
    StorageFileType.AUDIO -> Icons.Outlined.MusicNote
    StorageFileType.DOCUMENTS -> Icons.Outlined.Description
    StorageFileType.ARCHIVES -> Icons.Outlined.Folder
    StorageFileType.APK -> Icons.Outlined.Android
    StorageFileType.OTHER -> Icons.Outlined.InsertDriveFile
}

/** Chart colours: tones of the brand only. [tone] paints icons and bars; [ink] is the same family dark enough to read on white. */
private class AnalyzerTone(val tone: Color, val ink: Color = tone)

private val DeepBlue = lerp(Accent, Ink, .55f)
private val DeepTurquoise = lerp(Turquoise, Ink, .5f)
private val Periwinkle = lerp(CardLine, Accent, .4f)

private fun analyzerTone(type: StorageFileType): AnalyzerTone = when (type) {
    StorageFileType.IMAGES -> AnalyzerTone(Accent)
    StorageFileType.VIDEOS -> AnalyzerTone(Ink)
    StorageFileType.AUDIO -> AnalyzerTone(Turquoise, DeepTurquoise)
    StorageFileType.DOCUMENTS -> AnalyzerTone(DeepBlue)
    StorageFileType.ARCHIVES -> AnalyzerTone(DeepTurquoise)
    StorageFileType.APK -> AnalyzerTone(Periwinkle, DeepBlue)
    StorageFileType.OTHER -> AnalyzerTone(lerp(Mint, InkSoft, .45f), InkSoft)
}

/** This type's part of all files; it grows once, the first time the card is seen. */
@Composable
private fun ShareBar(share: Float, color: Color) {
    var seen by rememberSaveable { mutableStateOf(false) }
    val moving = motionOn()
    val grown = remember { Animatable(if (seen || !moving) 1f else 0f) }
    LaunchedEffect(Unit) {
        seen = true
        grown.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        val round = CornerRadius(size.height / 2f)
        drawRoundRect(CardChip, cornerRadius = round)
        if (share <= 0f) return@Canvas
        // A small share still shows as a dot.
        val width = (size.width * share * grown.value).coerceAtLeast(size.height)
        val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
        drawRoundRect(color, Offset(left, 0f), Size(width, size.height), round)
    }
}
