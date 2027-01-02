package com.bangiapps.aicleaner.ui.smart

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.guide.FileAdvice
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.CleanCategory
import com.bangiapps.aicleaner.model.CleanableItem
import com.bangiapps.aicleaner.model.DeleteMode
import com.bangiapps.aicleaner.model.StorageFileType
import com.bangiapps.aicleaner.model.StorageReviewItem
import com.bangiapps.aicleaner.model.WhatsAppMediaItem
import com.bangiapps.aicleaner.ui.*
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.PermanentDeleteSheet
import com.bangiapps.aicleaner.ui.common.bidiWrap
import com.bangiapps.aicleaner.ui.guide.RobotSays
import com.bangiapps.aicleaner.ui.guide.pose
import com.bangiapps.aicleaner.ui.guide.textRes
import com.bangiapps.aicleaner.ui.guide.wouldKeep
import com.bangiapps.aicleaner.ui.media.MediaPreviewContent
import com.bangiapps.aicleaner.ui.motion.SwipeAway
import com.bangiapps.aicleaner.ui.motion.SwipeStamp
import com.bangiapps.aicleaner.ui.review.SwipeChoiceButton
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.CardRule
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.Mint
import com.bangiapps.aicleaner.ui.theme.OnAccent
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft

@Composable
internal fun DialogHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        Text(
            title,
            color = Ink,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Puts one file into Trash straight from its own page; provided by CleanerApp. */
internal class TrashOne(
    val item: (CleanableItem) -> Unit,
    val review: (StorageReviewItem) -> Unit,
    val whatsApp: (WhatsAppMediaItem) -> Unit,
)

internal val LocalTrashOne = staticCompositionLocalOf<TrashOne?> { null }

/** The page of a file the scan found: the robot's word on it and the two answers. */
@Composable
internal fun ItemPreviewDialog(item: CleanableItem, onDismiss: () -> Unit, onExcludeFolder: (() -> Unit)? = null) {
    val trash = LocalTrashOne.current
    val found = item.assessment.group.auto || item.protectedDuplicateName != null
    FilePreviewDialog(
        file = item.toSmartPreview(),
        says = when {
            item.protectedDuplicateName != null -> stringResource(R.string.duplicate_original_kept, item.protectedDuplicateName)
            found -> assessmentReason(item.assessment)
            else -> null
        },
        advice = if (found) FileAdvice.DELETE_OLD else remember(item.id) { FileAdvice.of(item, System.currentTimeMillis()) },
        onDismiss = onDismiss,
        onTrash = trash?.let { { it.item(item) } },
        permanent = item.assessment.group.deleteMode == DeleteMode.PERMANENT,
        onExcludeFolder = onExcludeFolder,
    )
}

/**
 * One file, large, with what to do about it. With [onTrash] the picture can be
 * thrown left (Trash) or right (keep), like the cards of the one-by-one review;
 * with [onToggleSelection] (files already on their way out) it only offers the tick.
 */
@Composable
internal fun FilePreviewDialog(
    file: SmartPreviewFile,
    onDismiss: () -> Unit,
    says: String? = null,
    advice: FileAdvice = FileAdvice.UNSURE,
    onTrash: (() -> Unit)? = null,
    /** This kind is not kept in Trash: a sheet asks once more. */
    permanent: Boolean = false,
    selected: Boolean = false,
    onToggleSelection: (() -> Unit)? = null,
    onExcludeFolder: (() -> Unit)? = null,
    voiceNote: Boolean = false,
) {
    var leaving by remember(file.uri) { mutableStateOf<Boolean?>(null) }
    var returned by remember(file.uri) { mutableIntStateOf(0) }
    var askPermanent by remember(file.uri) { mutableStateOf(false) }
    fun answer(delete: Boolean) {
        when {
            !delete -> onDismiss()
            permanent -> askPermanent = true
            else -> {
                onDismiss()
                onTrash?.invoke()
            }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        FilePage(file, says, advice, onTrash != null, leaving, returned, ::answer, { if (leaving == null) leaving = it }, selected, onToggleSelection, onExcludeFolder, voiceNote, onDismiss)
    }
    if (askPermanent) {
        PermanentDeleteSheet(
            bytes = file.sizeBytes,
            body = stringResource(R.string.confirm_permanent_body),
            onDismiss = {
                askPermanent = false
                leaving = null
                returned++
            },
            onDeletePermanently = {
                askPermanent = false
                onDismiss()
                onTrash?.invoke()
            },
        )
    }
}

/** What [FilePreviewDialog] shows; drawn without the dialog in previews. */
@Composable
internal fun FilePage(
    file: SmartPreviewFile,
    says: String?,
    advice: FileAdvice,
    canTrash: Boolean,
    leaving: Boolean?,
    returned: Int,
    onAnswer: (Boolean) -> Unit,
    onLeave: (Boolean) -> Unit,
    selected: Boolean,
    onToggleSelection: (() -> Unit)?,
    onExcludeFolder: (() -> Unit)?,
    voiceNote: Boolean,
    onBack: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = SmartBackground) {
        Column(Modifier.fillMaxSize()) {
            DialogHeader(title = file.name, onBack = onBack)
            val picture: @Composable (Modifier) -> Unit = { modifier ->
                Box(
                    modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(CardBg),
                    contentAlignment = Alignment.Center,
                ) { MediaPreviewContent(file.toMediaPreview().copy(voiceNote = voiceNote)) }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp)) {
                if (!canTrash) {
                    picture(Modifier.fillMaxSize())
                } else {
                    key(file.uri) {
                        SwipeAway(leaving = leaving, onAnswer = onAnswer, modifier = Modifier.fillMaxSize(), returned = returned) { amount ->
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                picture(Modifier.fillMaxSize())
                                SwipeStamp(stringResource(R.string.swipe_delete), Alignment.TopEnd, CardChip) { -amount() }
                                SwipeStamp(stringResource(R.string.swipe_keep), Alignment.TopStart, Mint) { amount() }
                            }
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    listOf(
                        ByteFormatter.format(file.sizeBytes),
                        java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(file.modifiedAtMillis)),
                        compactRelativePath(file.relativePath),
                    ).joinToString(" · "),
                    color = InkSoft,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = AppWeights.Strong,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (canTrash) {
                    RobotSays(
                        title = stringResource(R.string.file_ask),
                        text = says ?: stringResource(advice.textRes),
                        pose = advice.pose(answered = leaving != null),
                        robot = 76.dp,
                        gesture = file.uri,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SwipeChoiceButton(
                            text = stringResource(R.string.review_trash),
                            icon = Icons.Outlined.Delete,
                            strong = !advice.wouldKeep,
                            onClick = { onLeave(true) },
                            modifier = Modifier.weight(1f),
                        )
                        SwipeChoiceButton(
                            text = stringResource(R.string.review_keep),
                            icon = Icons.Outlined.Check,
                            strong = advice.wouldKeep,
                            onClick = { onLeave(false) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else if (onToggleSelection != null) {
                    SelectionRow(selected, onToggleSelection)
                }
                // V11: "this is my archive" for the file's folder.
                if (onExcludeFolder != null) {
                    LinkButton(stringResource(R.string.exclude_folder_action), onClick = onExcludeFolder, color = Accent, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Included in this cleanup or not. */
@Composable
private fun SelectionRow(selected: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardChip)
            .border(1.dp, if (selected) Accent else CardRule, RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = selected,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(checkedColor = Accent, uncheckedColor = OnCardSoft, checkmarkColor = OnAccent),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (selected) R.string.smart_included_in_cleanup else R.string.smart_not_included_in_cleanup),
                color = OnCard,
                fontWeight = AppWeights.Title,
            )
            Text(
                stringResource(if (selected) R.string.smart_selection_remove_hint else R.string.smart_selection_add_hint),
                color = OnCardSoft,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

internal fun compactRelativePath(path: String): String {
    val clean = path.trim().trim('/')
    if (clean.isBlank()) return "—"
    val parts = clean.split('/').filter(String::isNotBlank)
    return bidiWrap(parts.takeLast(2).joinToString("/"))
}

@Composable
internal fun previewKindLabel(file: SmartPreviewFile): String {
    val extension = file.name.substringAfterLast('.', "").lowercase()
    return when {
        file.mimeType.startsWith("image/") -> stringResource(R.string.smart_file_type_image)
        file.mimeType.startsWith("video/") -> stringResource(R.string.smart_file_type_video)
        file.mimeType.startsWith("audio/") -> stringResource(R.string.smart_file_type_audio)
        extension == "apk" -> stringResource(R.string.smart_file_type_apk)
        extension in setOf("zip", "rar", "7z", "tar", "gz") -> stringResource(R.string.smart_file_type_archive)
        file.mimeType.startsWith("text/") || extension in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt") ->
            stringResource(R.string.smart_file_type_document)
        else -> stringResource(R.string.smart_file_type_other)
    }
}

/** One accent in the Faz 5 design: every category uses Accent on black. */
@Suppress("UNUSED_PARAMETER")
internal fun categoryAccent(category: CleanCategory): Color = Accent

internal fun categoryVisual(category: CleanCategory): ImageVector = when (category) {
    CleanCategory.JUNK -> Icons.Outlined.DeleteSweep
    CleanCategory.DUPLICATE -> Icons.Outlined.ContentCopy
    CleanCategory.SCREENSHOT -> Icons.Outlined.PhotoLibrary
    CleanCategory.LARGE_FILE -> Icons.Outlined.VideoFile
    CleanCategory.OLD_DOWNLOAD -> Icons.Outlined.Folder
    CleanCategory.APK_PACKAGE -> Icons.Outlined.Android
    CleanCategory.APP_CACHE -> Icons.Outlined.CleaningServices
    CleanCategory.WHATSAPP_MEDIA -> Icons.Outlined.Chat
}

/** Accent on black for the storage review lists; chart colours live in StorageAnalyzerScreen. */
@Suppress("UNUSED_PARAMETER")
internal fun storageAccent(type: StorageFileType): Color = Accent

internal fun storageTypeVisual(type: StorageFileType): ImageVector = when (type) {
    StorageFileType.IMAGES -> Icons.Outlined.PhotoLibrary
    StorageFileType.VIDEOS -> Icons.Outlined.VideoFile
    StorageFileType.AUDIO -> Icons.Outlined.MusicNote
    StorageFileType.DOCUMENTS -> Icons.Outlined.Description
    StorageFileType.ARCHIVES -> Icons.Outlined.Folder
    StorageFileType.APK -> Icons.Outlined.Android
    StorageFileType.OTHER -> Icons.Outlined.InsertDriveFile
}

/** Files at the volume root have no folder to exclude (V11). */
internal fun canExcludeFolder(relativePath: String): Boolean =
    com.bangiapps.aicleaner.data.ExcludedFolder.normalize(relativePath).isNotEmpty()
