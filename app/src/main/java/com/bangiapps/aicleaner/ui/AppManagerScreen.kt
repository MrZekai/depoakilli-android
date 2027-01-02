package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.ads.AdPolicy
import com.bangiapps.aicleaner.ads.ListNativeAdCard
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.InstalledAppEntry
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.listBottomPadding
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.OnAccent
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft

@Composable
internal fun AppManagerScreen(
    state: CleanerUiState,
    onRequestUsageAccess: () -> Unit,
    onRefresh: () -> Unit,
    onUninstallApp: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    modifier: Modifier = Modifier,
    unusedOnly: Boolean = false,
) {
    var onlyUnused by rememberSaveable { mutableStateOf(unusedOnly) }
    // Null without Usage access or an app list: nothing is known, so all apps show.
    val unused = remember(state.installedApps, state.hasUsageAccess) { state.findingsUnusedApps() }
    val apps = if (onlyUnused) unused ?: state.installedApps else state.installedApps
    PageFrame(modifier = modifier) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = listBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!state.hasUsageAccess) {
            item {
                PermissionToolCard(
                    title = stringResource(R.string.app_manager_usage_title),
                    subtitle = stringResource(R.string.app_manager_usage_description),
                    action = stringResource(R.string.grant_access),
                    onClick = onRequestUsageAccess,
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    pluralStringResource(R.plurals.apps_found, apps.size, apps.size),
                    color = Ink,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                )
                LinkButton(stringResource(R.string.cache_refresh), onClick = onRefresh)
            }
        }
        if (unusedOnly && unused != null) {
            item(key = "app-manager-unused-filter") {
                FilterChip(
                    selected = onlyUnused,
                    onClick = { onlyUnused = !onlyUnused },
                    label = { Text(pluralStringResource(R.plurals.plan_unused_apps, unused.size, unused.size)) },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = Ink,
                        selectedContainerColor = Accent,
                        selectedLabelColor = OnAccent,
                    ),
                )
            }
        }
        // One small list ad after the third row, in lists of six or more.
        val showAd = apps.size >= AdPolicy.NATIVE_LIST_MIN_ROWS
        apps.forEachIndexed { index, app ->
            item(key = app.packageName) { AppManagerRow(app, onUninstallApp, onOpenAppInfo) }
            if (showAd && index == AdPolicy.NATIVE_LIST_AFTER_ROW - 1) {
                item(key = "app-manager-native") { ListNativeAdCard() }
            }
        }
    }
    }
}

@Composable
internal fun AppManagerRow(
    app: InstalledAppEntry,
    onUninstallApp: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
) {
    // B6: the real app icon, no package name, the total big in Accent and the
    // cache as a second line. Inline actions stay one word ("Uninstall"); the
    // App info page of system apps is an icon button, so the name keeps its width.
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = CardBg, contentColor = OnCard)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncAppIcon(packageName = app.packageName, modifier = Modifier.size(44.dp))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, color = OnCard, fontWeight = AppWeights.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (app.totalBytes > 0L) {
                    Text(
                        ByteFormatter.format(app.totalBytes),
                        color = Accent,
                        fontSize = 20.sp,
                        lineHeight = 24.sp,
                        fontWeight = AppWeights.Giant,
                        maxLines = 1,
                    )
                    Text(
                        stringResource(R.string.app_manager_cache_line, ByteFormatter.format(app.cacheBytes)),
                        color = OnCardSoft,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // Preinstalled system apps cannot be uninstalled by the user.
            // Offer Android's App info page instead, where Android shows what
            // is actually allowed (disable, clear storage) (QA v43 #08).
            if (app.systemApp) {
                IconButton(onClick = { onOpenAppInfo(app.packageName) }) {
                    Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.app_info), tint = Accent)
                }
            } else {
                TextButton(
                    onClick = { onUninstallApp(app.packageName) },
                    colors = ButtonDefaults.textButtonColors(contentColor = Accent),
                ) {
                    Text(stringResource(R.string.uninstall), fontWeight = AppWeights.Strong, maxLines = 1)
                }
            }
        }
    }
}
