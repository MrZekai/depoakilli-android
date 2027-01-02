package com.bangiapps.aicleaner.ui.tools

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.CleanableItem
import com.bangiapps.aicleaner.ui.*
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.SelectionBar
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.Ink

/** Every file of one group (opened with "View all"); the same rows as the tool list. */
@Composable
internal fun CleanerToolDetailPage(
    section: ToolSection,
    sortMode: ToolSortMode,
    cleanupInProgress: Boolean,
    selectedCount: Int,
    selectedBytes: Long,
    onSortMode: (ToolSortMode) -> Unit,
    onBack: () -> Unit,
    onPreview: (CleanableItem) -> Unit,
    onToggleItem: (String) -> Unit,
    onToggleAll: () -> Unit,
    onClean: () -> Unit,
) {
    val sorted = sortItems(section.items, sortMode)
    PageFrame {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back), tint = Ink)
                }
                Text(
                    section.title,
                    color = Ink,
                    fontWeight = AppWeights.Giant,
                    fontSize = 20.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                item(key = "detail-sort") { ToolSortRow(sortMode = sortMode, onChange = onSortMode) }
                item(key = "detail-head") { ToolSectionHeader(section = section, onToggleAll = onToggleAll) }
                sorted.forEachIndexed { index, item ->
                    item(key = "detail-row-" + item.id) {
                        ToolFileRow(
                            item = item,
                            shape = stackedShape(index, sorted.size),
                            showDivider = index < sorted.lastIndex,
                            onPreview = { onPreview(item) },
                            onToggle = { onToggleItem(item.id) },
                        )
                    }
                }
            }
            SelectionBar(
                selectedCount = selectedCount,
                selectedBytes = selectedBytes,
                enabled = selectedCount > 0 && !cleanupInProgress,
                busy = cleanupInProgress,
                onMoveToTrash = onClean,
            )
        }
    }
}
