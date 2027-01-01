package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.ads.AdPolicy
import com.bangiapps.aicleaner.ads.ListNativeAdCard
import com.bangiapps.aicleaner.model.AppCacheEntry
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.ui.common.ActionCard
import com.bangiapps.aicleaner.ui.common.listBottomPadding
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.Notice
import com.bangiapps.aicleaner.ui.theme.OnAccent
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.PageBg
import java.util.Locale

internal enum class CacheSortMode {
    LARGEST,
    A_TO_Z,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppCacheManagerScreen(
    state: CleanerUiState,
    onRequestUsageAccess: () -> Unit,
    onRefresh: () -> Unit,
    onClearAllAppCaches: () -> Unit,
    onClearOwnCache: () -> Unit,
    onOpenAppDetails: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableStateOf(CacheSortMode.LARGEST) }
    var selectedApp by remember { mutableStateOf<AppCacheEntry?>(null) }

    val entries = state.appCache.entries
    val maxCacheBytes = entries.maxOfOrNull(AppCacheEntry::cacheBytes)?.coerceAtLeast(1L) ?: 1L
    val visibleEntries = remember(entries, query, sortMode) {
        val normalized = query.trim().lowercase(Locale.ROOT)
        val filtered = if (normalized.isBlank()) {
            entries
        } else {
            entries.filter { app ->
                app.label.lowercase(Locale.ROOT).contains(normalized) ||
                    app.packageName.lowercase(Locale.ROOT).contains(normalized)
            }
        }
        when (sortMode) {
            CacheSortMode.LARGEST -> filtered.sortedByDescending(AppCacheEntry::cacheBytes)
            CacheSortMode.A_TO_Z -> filtered.sortedBy { it.label.lowercase(Locale.getDefault()) }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PageBg),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 16.dp,
            bottom = listBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        item {
            CacheManagerHero(
                totalCacheBytes = state.appCache.totalCacheBytes,
                scannedAppCount = state.appCache.scannedAppCount,
                measured = state.appCache.accessGranted,
                usageAccessMissing = !state.hasUsageAccess,
            )
        }

        if (!state.hasUsageAccess) {
            item {
                CachePermissionCard(onClick = onRequestUsageAccess)
            }
        }

        item {
            CacheSystemActionCard(
                enabled = !state.cleanupInProgress,
                onClick = onClearAllAppCaches,
            )
        }

        if (state.scanningAppCaches) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = Ink,
                    trackColor = InkSoft.copy(alpha = .25f),
                )
            }
        }

        if (state.hasUsageAccess) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.cache_modern_list_title),
                            modifier = Modifier.weight(1f),
                            color = Ink,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                        )
                        TextButton(
                            onClick = onRefresh,
                            enabled = !state.scanningAppCaches,
                            colors = ButtonDefaults.textButtonColors(contentColor = Ink),
                        ) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.cache_refresh))
                        }
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null)
                        },
                        placeholder = {
                            Text(stringResource(R.string.cache_modern_search_hint))
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CardBg,
                            unfocusedContainerColor = CardBg,
                            focusedTextColor = OnCard,
                            unfocusedTextColor = OnCard,
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = CardBg,
                            focusedLeadingIconColor = Accent,
                            unfocusedLeadingIconColor = OnCardSoft,
                            focusedPlaceholderColor = OnCardSoft,
                            unfocusedPlaceholderColor = OnCardSoft,
                            cursorColor = Accent,
                        ),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = sortMode == CacheSortMode.LARGEST,
                            onClick = { sortMode = CacheSortMode.LARGEST },
                            label = {
                                Text(
                                    stringResource(R.string.cache_modern_sort_largest),
                                    maxLines = 1,
                                )
                            },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = PageBg,
                                labelColor = Ink,
                                selectedContainerColor = Accent,
                                selectedLabelColor = OnAccent,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = sortMode == CacheSortMode.LARGEST,
                                borderColor = Ink,
                                selectedBorderColor = Accent,
                            ),
                        )
                        FilterChip(
                            selected = sortMode == CacheSortMode.A_TO_Z,
                            onClick = { sortMode = CacheSortMode.A_TO_Z },
                            label = {
                                Text(
                                    stringResource(R.string.cache_modern_sort_az),
                                    maxLines = 1,
                                )
                            },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = PageBg,
                                labelColor = Ink,
                                selectedContainerColor = Accent,
                                selectedLabelColor = OnAccent,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = sortMode == CacheSortMode.A_TO_Z,
                                borderColor = Ink,
                                selectedBorderColor = Accent,
                            ),
                        )
                    }
                }
            }

            if (visibleEntries.isEmpty()) {
                item {
                    Surface(
                        color = CardBg,
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    if (query.isBlank()) R.string.cache_none_found else R.string.cache_modern_no_result,
                                ),
                                color = OnCard,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.cache_modern_no_result_subtitle),
                                color = OnCardSoft,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            } else {
                // One small list ad after the third row, in lists of six or more.
                val showAd = visibleEntries.size >= AdPolicy.NATIVE_LIST_MIN_ROWS
                visibleEntries.forEachIndexed { index, app ->
                    item(key = app.packageName, contentType = "cache_app_row") {
                        CacheAppRow(
                            app = app,
                            maxCacheBytes = maxCacheBytes,
                            onClick = { selectedApp = app },
                        )
                    }
                    if (showAd && index == AdPolicy.NATIVE_LIST_AFTER_ROW - 1) {
                        item(key = "app-cache-native") { ListNativeAdCard() }
                    }
                }
            }
        }

        item {
            OwnCacheCard(
                ownCacheBytes = state.ownCacheBytes,
                onClearOwnCache = onClearOwnCache,
            )
        }

        item { CacheSafetyNote() }
    }

    selectedApp?.let { app ->
        AppCacheActionSheet(
            app = app,
            onDismiss = { selectedApp = null },
            onOpenAndroidSettings = {
                selectedApp = null
                onOpenAppDetails(app.packageName)
            },
        )
    }
}

@Composable
internal fun CacheManagerHero(
    totalCacheBytes: Long,
    scannedAppCount: Int,
    measured: Boolean,
    usageAccessMissing: Boolean,
) {
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardBg, shape)
            .padding(horizontal = 19.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.cache_modern_total_label),
                color = OnCardSoft,
                fontWeight = FontWeight.Bold,
            )
            // Unmeasured is not zero: without Usage Access Android reports
            // nothing, so no figure is shown (QA v43 #03).
            Text(
                text = if (measured) ByteFormatter.format(totalCacheBytes) else "—",
                color = Accent,
                fontSize = 38.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            if (measured) {
                Text(
                    text = pluralStringResource(
                        R.plurals.cache_modern_measured_apps,
                        scannedAppCount,
                        scannedAppCount,
                    ),
                    color = OnCardSoft,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else if (usageAccessMissing) {
                Text(
                    text = stringResource(R.string.cache_modern_not_measured),
                    color = Notice,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = stringResource(R.string.cache_modern_hero_helper),
                color = OnCardSoft,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        CacheHeroGraphic()
    }
}

@Composable
internal fun CacheHeroGraphic() {
    Box(
        modifier = Modifier.size(112.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val ring = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            drawArc(
                color = CardChip,
                startAngle = -120f,
                sweepAngle = 300f,
                useCenter = false,
                topLeft = topLeft,
                size = ring,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = Accent,
                startAngle = -120f,
                sweepAngle = 225f,
                useCenter = false,
                topLeft = topLeft,
                size = ring,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }

        Surface(
            modifier = Modifier.size(62.dp),
            color = CardChip,
            shape = CircleShape,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.Storage,
                    contentDescription = null,
                    tint = Accent,
                    modifier = Modifier.size(31.dp),
                )
            }
        }
    }
}

@Composable
internal fun CachePermissionCard(
    onClick: () -> Unit,
) {
    // B2: the long "Allow cache scan" button sits under the text, never beside it.
    ActionCard(
        icon = Icons.Outlined.Info,
        title = stringResource(R.string.cache_access_required),
        body = stringResource(R.string.cache_access_explanation_v050),
        action = stringResource(R.string.cache_grant_action),
        onClick = onClick,
        iconTint = Notice,
    )
}

@Composable
internal fun CacheSystemActionCard(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Accent, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            color = OnAccent.copy(alpha = .12f),
            shape = CircleShape,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.CleaningServices,
                    contentDescription = null,
                    tint = OnAccent,
                    modifier = Modifier.size(27.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.cache_modern_system_action),
                color = OnAccent,
                fontWeight = FontWeight.Black,
                fontSize = 17.sp,
            )
            Text(
                text = stringResource(R.string.cache_modern_system_action_subtitle),
                color = OnAccent,
                fontSize = 13.sp,
                lineHeight = 17.sp,
            )
        }
        Icon(
            Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = null,
            tint = OnAccent,
        )
    }
}
