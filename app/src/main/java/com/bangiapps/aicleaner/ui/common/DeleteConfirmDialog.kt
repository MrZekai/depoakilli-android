package com.bangiapps.aicleaner.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.data.CleaningThresholds
import com.bangiapps.aicleaner.data.StoragePathRules
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.CleanableItem
import com.bangiapps.aicleaner.model.CleanupGroup
import com.bangiapps.aicleaner.model.DeleteMode
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.Danger
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.OnDanger

/** One row of the confirmation: name, its folder and, for copies, the original that stays. */
internal data class DeleteConfirmEntry(
    val name: String,
    val folder: String,
    val keptOriginal: String? = null,
)

/**
 * Group names shown in the "Move to Trash?" body (T5.3), produced from the
 * selection itself: every group of the selected items once, biggest first.
 * Never a fixed sentence about what is or is not touched.
 */
internal object ConfirmGroups {
    fun of(items: List<CleanableItem>): List<CleanupGroup> =
        items.groupBy { it.assessment.group }
            .entries
            .sortedByDescending { (_, groupItems) -> groupItems.sumOf(CleanableItem::sizeBytes) }
            .map { it.key }
}

/**
 * How a selection really leaves the phone (Faz 5B, B1): the Trash part can be
 * restored for 7 days, the permanent part cannot. The confirmation shows the
 * total in the title and each part on its own line, so one amount is never
 * called both "restorable" and "can't be undone".
 */
internal data class DeleteSplit(val trashBytes: Long, val permanentBytes: Long) {
    enum class Sheet { TRASH, MIXED, PERMANENT }

    val totalBytes: Long get() = trashBytes + permanentBytes

    /** Permanent-only selections get the permanent sheet with a big Cancel. */
    val sheet: Sheet
        get() = when {
            trashBytes <= 0L && permanentBytes > 0L -> Sheet.PERMANENT
            permanentBytes > 0L -> Sheet.MIXED
            else -> Sheet.TRASH
        }

    /** "… goes to Trash, restorable for 7 days" is written for the Trash part only. */
    val showsRestoreLine: Boolean get() = trashBytes > 0L

    /** The Danger line appears only with a permanent amount. */
    val showsPermanentLine: Boolean get() = permanentBytes > 0L

    companion object {
        fun of(items: List<CleanableItem>): DeleteSplit {
            val (permanent, trash) = items.partition { it.assessment.group.deleteMode == DeleteMode.PERMANENT }
            return DeleteSplit(
                trashBytes = trash.sumOf(CleanableItem::sizeBytes),
                permanentBytes = permanent.sumOf(CleanableItem::sizeBytes),
            )
        }
    }
}

/** The two amounts of a [DeleteSplit]: Trash with its 7 days, then the permanent part in Danger. */
@Composable
internal fun DeleteSplitLines(split: DeleteSplit, restoreColor: Color = OnCard) {
    val days = CleaningThresholds.TRASH_RETENTION_DAYS
    if (split.showsRestoreLine) {
        Text(
            pluralStringResource(R.plurals.confirm_split_trash, days, ByteFormatter.format(split.trashBytes), days),
            color = restoreColor,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            fontWeight = AppWeights.Strong,
        )
    }
    if (split.showsPermanentLine) {
        Text(
            stringResource(R.string.confirm_split_permanent, ByteFormatter.format(split.permanentBytes)),
            color = Danger,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            fontWeight = AppWeights.Strong,
        )
    }
}

/** CardBg bottom sheet with 34 dp top corners (disclosures and confirmations). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSheet(
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    content: @Composable () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { dismissible },
    )
    ModalBottomSheet(
        onDismissRequest = { if (dismissible) onDismiss() },
        sheetState = sheetState,
        shape = MakeRoomShapes.Sheet,
        containerColor = CardBg,
        contentColor = OnCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}

/** Title of a sheet: 24 sp, weight 800, light on black. */
@Composable
internal fun SheetTitle(text: String) {
    Text(text, color = OnCard, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = AppWeights.Title)
}

/** Body text of a sheet. */
@Composable
internal fun SheetBody(text: String, soft: Boolean = false) {
    Text(
        text,
        color = if (soft) OnCardSoft else OnCard,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = AppWeights.Body,
    )
}

/**
 * "Move X to Trash?" (T5.3): size in the title, count and the real group
 * names in the body, "restore for 7 days", a link to every file, a Accent
 * "Yes, clean up" and a text "Cancel". No ad on this sheet.
 */
@Composable
internal fun TrashConfirmSheet(
    totalBytes: Long,
    count: Int,
    groupNames: List<String>,
    permanentBytes: Long,
    onSeeAll: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    inProgress: Boolean = false,
    notes: List<String> = emptyList(),
    extraContent: (@Composable () -> Unit)? = null,
) {
    val split = DeleteSplit(trashBytes = (totalBytes - permanentBytes).coerceAtLeast(0L), permanentBytes = permanentBytes)
    AppSheet(onDismiss = onDismiss, dismissible = !inProgress) {
        // B1: "Move X to Trash?" only when everything really goes to Trash;
        // a mixed selection is titled with the total ("Clean up X?").
        SheetTitle(
            stringResource(
                if (split.sheet == DeleteSplit.Sheet.TRASH) R.string.confirm_trash_title else R.string.confirm_clean_title,
                ByteFormatter.format(totalBytes),
            ),
        )
        SheetBody(
            pluralStringResource(
                R.plurals.confirm_trash_body,
                count,
                count,
                groupNames.joinToString(", "),
            ),
        )
        DeleteSplitLines(split)
        notes.forEach { SheetBody(it, soft = true) }
        extraContent?.invoke()
        LinkButton(
            text = pluralStringResource(R.plurals.confirm_see_files, count, count),
            onClick = onSeeAll,
            color = com.bangiapps.aicleaner.ui.theme.Accent,
            modifier = Modifier.padding(start = 0.dp),
        )
        PillButton(
            text = stringResource(R.string.confirm_yes_clean),
            onClick = onConfirm,
            style = PillStyle.PRIMARY,
            enabled = count > 0,
            busy = inProgress,
        )
        LinkButton(
            text = stringResource(R.string.cancel),
            onClick = onDismiss,
            color = OnCard,
            enabled = !inProgress,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Permanent delete (T5.3): a Danger warning line, the size in the title, why
 * Trash cannot be used, and the safe choice as the big button: a large
 * white "Cancel" above a Danger-outlined "Delete permanently".
 */
@Composable
internal fun PermanentDeleteSheet(
    bytes: Long,
    body: String,
    onDismiss: () -> Unit,
    onDeletePermanently: () -> Unit,
    inProgress: Boolean = false,
    extraContent: (@Composable () -> Unit)? = null,
) {
    AppSheet(onDismiss = onDismiss, dismissible = !inProgress) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Danger)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = OnDanger, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.confirm_permanent_flag),
                color = OnDanger,
                fontWeight = AppWeights.Giant,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        SheetTitle(stringResource(R.string.confirm_permanent_title, ByteFormatter.format(bytes)))
        SheetBody(body)
        extraContent?.invoke()
        PillButton(
            text = stringResource(R.string.cancel),
            onClick = onDismiss,
            style = PillStyle.STRONG,
            enabled = !inProgress,
        )
        PillButton(
            text = stringResource(R.string.confirm_permanent_action),
            onClick = onDeletePermanently,
            style = PillStyle.DANGER_OUTLINE,
            busy = inProgress,
        )
    }
}

/** Names of the files (with folder), shown when the user opens "See all N files". */
@Composable
internal fun ConfirmFileList(entries: List<DeleteConfirmEntry>) {
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
        itemsIndexed(entries) { _, entry ->
            // Name plus folder, so two files with the same name can be told
            // apart; copies also show the original that is kept.
            Column(Modifier.padding(vertical = 4.dp)) {
                Text(
                    entry.name,
                    color = OnCard,
                    fontSize = 14.sp,
                    fontWeight = AppWeights.Strong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    bidiWrap(entry.folder.ifBlank { "/" }),
                    color = OnCardSoft,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                entry.keptOriginal?.let { original ->
                    Text(
                        stringResource(R.string.duplicate_original_kept, bidiWrap(original)),
                        color = OnCardSoft,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * The one delete confirmation of the tool, WhatsApp and Storage Review
 * screens. Files that go to Trash get the "Move to Trash?" sheet; a
 * selection that can only be deleted for good gets the permanent sheet.
 */
@Composable
internal fun DeleteConfirmDialog(
    entries: List<DeleteConfirmEntry>,
    trashBytes: Long,
    permanentBytes: Long,
    groupNames: List<String>,
    inProgress: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    notes: List<String> = emptyList(),
    extraContent: (@Composable () -> Unit)? = null,
    onSeeAll: (() -> Unit)? = null,
    initiallyShowAll: Boolean = false,
) {
    var showAll by rememberSaveable { mutableStateOf(initiallyShowAll) }
    val fileList: @Composable () -> Unit = {
        extraContent?.invoke()
        if (showAll) ConfirmFileList(entries)
    }
    if (DeleteSplit(trashBytes, permanentBytes).sheet == DeleteSplit.Sheet.PERMANENT) {
        PermanentDeleteSheet(
            bytes = permanentBytes,
            body = stringResource(R.string.confirm_permanent_body),
            onDismiss = onDismiss,
            onDeletePermanently = onConfirm,
            inProgress = inProgress,
            extraContent = {
                fileList()
                if (!showAll) {
                    LinkButton(
                        text = pluralStringResource(R.plurals.confirm_see_files, entries.size, entries.size),
                        onClick = { showAll = true },
                        color = OnCard,
                    )
                }
            },
        )
    } else {
        TrashConfirmSheet(
            totalBytes = trashBytes + permanentBytes,
            count = entries.size,
            groupNames = groupNames,
            permanentBytes = permanentBytes,
            onSeeAll = onSeeAll ?: { showAll = !showAll },
            onDismiss = onDismiss,
            onConfirm = onConfirm,
            inProgress = inProgress,
            notes = notes,
            extraContent = fileList,
        )
    }
}

/** Notes that must stay with a delete: WhatsApp chats lose the media, camera files are personal. */
@Composable
internal fun deleteSafetyNotes(items: List<CleanableItem>): List<String> {
    val notes = ArrayList<String>()
    // WhatsApp media deleted here no longer opens in the chat (V2 risk).
    if (items.any { StoragePathRules.isWhatsAppPath(it.relativePath) }) {
        notes += stringResource(R.string.plan_preview_whatsapp)
    }
    val cameraCount = items.count { StoragePathRules.isCameraPath(it.relativePath) }
    if (cameraCount > 0) notes += pluralStringResource(R.plurals.plan_preview_camera, cameraCount, cameraCount)
    return notes
}

/**
 * Confirmation for [CleanableItem] lists (Faz 5D, D2): group rows that can be
 * unticked and opened, the split by delete mode, and [onConfirm] receives
 * exactly the ids still ticked.
 */
@Composable
internal fun DeleteConfirmDialog(
    items: List<CleanableItem>,
    inProgress: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
    initiallyShowAll: Boolean = false,
) {
    GroupedDeleteConfirm(
        items = items,
        inProgress = inProgress,
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        initiallyOpenGroup = if (initiallyShowAll) ConfirmGroups.of(items).singleOrNull() else null,
    )
}
