package com.bangiapps.aicleaner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.data.TrashEntry
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.ui.common.CardDivider
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.MakeRoomShapes
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.PermanentDeleteSheet
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.bidiWrap
import com.bangiapps.aicleaner.ui.guide.Stage
import com.bangiapps.aicleaner.ui.guide.StageLayout
import com.bangiapps.aicleaner.ui.motion.Bin
import com.bangiapps.aicleaner.ui.motion.SpokenTitle
import com.bangiapps.aicleaner.ui.motion.enter
import com.bangiapps.aicleaner.ui.motion.runningBytes
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.OnAccent
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.PageBg
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay

/** How long the first rows take to slide in. */
private const val ARRIVAL_MILLIS = 900L

/** How many rows slide in one after the other. */
private const val STAGGERED_ROWS = 8

/** Whole days until an entry is deleted, rounded up, never negative. */
internal fun trashDaysLeft(entry: TrashEntry, nowMillis: Long): Int {
    val left = entry.expiresAtMillis() - nowMillis
    if (left <= 0L) return 0
    return ((left + TimeUnit.DAYS.toMillis(1) - 1) / TimeUnit.DAYS.toMillis(1)).toInt()
}

/**
 * Trash tab (T1.8, Faz 5 T5.9) on Accent: the giant amount waiting in Trash and
 * that it is freed only when Trash is emptied; the files in one black card
 * (days left in Accent); a big black "Restore all" (or the selected files) and
 * "Empty Trash and free X" behind the permanent-delete sheet. An empty Trash
 * is one sentence without buttons.
 */
@Composable
internal fun TrashScreen(
    entries: List<TrashEntry>,
    onRefresh: () -> Unit,
    onRestore: (Set<String>) -> Unit,
    onDeleteForever: (Set<String>?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var confirmDelete by remember { mutableStateOf<Set<String>?>(null) }
    var confirmEmptyAll by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val visibleIds = entries.mapTo(hashSetOf(), TrashEntry::id)
    val activeSelection = selected intersect visibleIds
    val totalBytes = entries.sumOf(TrashEntry::sizeBytes)

    LaunchedEffect(Unit) { onRefresh() }

    // Rows slide in when the page opens, not again when scrolled back to.
    var arrived by remember { mutableStateOf(false) }
    LaunchedEffect(entries.isNotEmpty()) {
        if (entries.isNotEmpty()) {
            delay(ARRIVAL_MILLIS)
            arrived = true
        }
    }
    val shownBytes by runningBytes(totalBytes)

    PageFrame(modifier = modifier) {
        if (entries.isEmpty()) {
            EmptyTrash()
            return@PageFrame
        }
        val sorted = entries.sortedBy { it.deletedAtMillis }
        Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "trash-head") {
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    com.bangiapps.aicleaner.ui.guide.RobotSays(
                        title = ByteFormatter.format(shownBytes) + " " + stringResource(R.string.trash_waiting),
                        // The running figure is not new words on every frame.
                        gesture = "trash",
                        text = stringResource(R.string.trash_note_v2),
                        pose = com.bangiapps.aicleaner.ui.robot.RobotPose.GUARDING,
                    )
                }
            }
            itemsIndexed(sorted, key = { _, entry -> entry.id }) { index, entry ->
                val shape = when {
                    sorted.size == 1 -> MakeRoomShapes.Card
                    index == 0 -> androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    index == sorted.lastIndex -> androidx.compose.foundation.shape.RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                    else -> androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
                }
                // Restored rows fade out and the rest close up.
                val row = Modifier.animateItem()
                    .then(if (!arrived && index < STAGGERED_ROWS) Modifier.enter(2 + index) else Modifier)
                androidx.compose.material3.Surface(modifier = row, color = CardBg, contentColor = OnCard, shape = shape) {
                    Column {
                        TrashRow(
                            entry = entry,
                            selected = entry.id in activeSelection,
                            daysLeft = trashDaysLeft(entry, now),
                            onToggle = { checked ->
                                selected = if (checked) selected + entry.id else selected - entry.id
                            },
                        )
                        if (index != sorted.lastIndex) CardDivider()
                    }
                }
            }
        }
            // Always in sight: a way back for every file, and the one way to get the space now.
            Column(
                Modifier.fillMaxWidth().background(PageBg).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (activeSelection.isEmpty()) {
                    PillButton(
                        text = stringResource(R.string.trash_restore_all),
                        onClick = { onRestore(visibleIds) },
                        // D6: restore reads in Accent on the black pill.
                        style = PillStyle.PAGE_ACTION,
                    )
                    LinkButton(
                        text = stringResource(R.string.trash_empty_v2, ByteFormatter.format(totalBytes)),
                        onClick = { confirmEmptyAll = true },
                    )
                } else {
                    PillButton(
                        text = stringResource(R.string.trash_restore),
                        onClick = {
                            onRestore(activeSelection)
                            selected = emptySet()
                        },
                        style = PillStyle.PAGE_ACTION,
                    )
                    LinkButton(
                        text = stringResource(R.string.trash_delete_forever),
                        onClick = { confirmDelete = activeSelection },
                    )
                }
            }
        }
    }

    confirmDelete?.let { ids ->
        val bytes = entries.filter { it.id in ids }.sumOf(TrashEntry::sizeBytes)
        PermanentDeleteSheet(
            bytes = bytes,
            body = stringResource(R.string.result_empty_trash_confirm, ByteFormatter.format(bytes)),
            onDismiss = { confirmDelete = null },
            onDeletePermanently = {
                confirmDelete = null
                onDeleteForever(ids)
                selected = selected - ids
            },
        )
    }
    if (confirmEmptyAll) {
        PermanentDeleteSheet(
            bytes = totalBytes,
            body = stringResource(R.string.result_empty_trash_confirm, ByteFormatter.format(totalBytes)),
            onDismiss = { confirmEmptyAll = false },
            onDeletePermanently = {
                confirmEmptyAll = false
                onDeleteForever(null)
                selected = emptySet()
            },
        )
    }
}

/** Nothing waiting: the robot beside its closed bin. */
@Composable
private fun EmptyTrash() {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        val page = maxHeight
        val title = stringResource(R.string.trash_empty_state)
        StageLayout(
            page = page,
            modifier = Modifier.verticalScroll(rememberScrollState()),
            stage = {
                Stage(RobotPose.WAITING, gesture = title, beside = {
                    BoxWithConstraints(Modifier.matchParentSize(), contentAlignment = Alignment.BottomEnd) {
                        val side = min(maxHeight, maxWidth).coerceAtMost(310.dp)
                        Bin(side * .4f, open = { 0f }, modifier = Modifier.padding(end = (maxWidth - side) / 2, bottom = side * .06f).enter(2))
                    }
                })
            },
        ) {
            SpokenTitle(title, Modifier.fillMaxWidth())
            // C6: one line on what Trash is for.
            Text(
                stringResource(R.string.trash_empty_hint),
                color = InkSoft,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = AppWeights.Strong,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp).enter(2),
            )
        }
    }
}

@Composable
private fun TrashRow(entry: TrashEntry, selected: Boolean, daysLeft: Int, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = onToggle)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = selected,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = Accent, checkmarkColor = OnAccent, uncheckedColor = OnCardSoft),
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        Column(Modifier.weight(1f)) {
            val original = File(entry.originalPath)
            Text(
                original.name,
                color = OnCard,
                fontWeight = AppWeights.Strong,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // D6: only the folder's name ("Download"), not the full storage path.
            Text(
                bidiWrap(original.parentFile?.name.orEmpty()),
                color = OnCardSoft,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                ByteFormatter.format(entry.sizeBytes),
                color = OnCardSoft,
                fontSize = 13.sp,
            )
        }
        Text(
            pluralStringResource(R.plurals.trash_days_left, daysLeft, daysLeft),
            color = Accent,
            fontWeight = AppWeights.Title,
            fontSize = 14.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp),
        )
    }
}
