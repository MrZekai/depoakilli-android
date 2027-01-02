package com.bangiapps.aicleaner.ui.photo

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.photo.PhotoItem
import com.bangiapps.aicleaner.photo.SimilarFinder
import com.bangiapps.aicleaner.photo.SimilarGroup
import com.bangiapps.aicleaner.photo.SimilarRepository
import com.bangiapps.aicleaner.photo.SimilarRules
import com.bangiapps.aicleaner.photo.SimilarState
import com.bangiapps.aicleaner.rewards.RewardRules
import com.bangiapps.aicleaner.ui.common.AccentProgressBar
import com.bangiapps.aicleaner.ui.common.GiantNumber
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SurfaceCard
import com.bangiapps.aicleaner.ui.common.rememberGiantScale
import com.bangiapps.aicleaner.ui.media.rememberThumbnail
import com.bangiapps.aicleaner.ui.rewards.RewardBadge
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.OnAccent
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private const val MODE_BAD = "bad"
private const val MODE_TYPES = "types"
private const val MODE_TYPES_REVIEW = "types_review"

/** What the similar-photo screens need from the app. */
internal data class SimilarActions(
    /** Every group is open (24 hours after a video). */
    val allOpen: Boolean,
    /** Groups that may still be cleaned today; no limit while [allOpen]. */
    val groupsLeft: Int,
    /** Asks for every group; the argument runs once they are open. */
    val onOpenAll: (() -> Unit) -> Unit,
    val onGroupCleaned: () -> Unit,
    /** One-by-one decisions left today, and asking for more. */
    val decisionsLeft: Int,
    val onMoreDecisions: () -> Unit,
    /** Counts one decision (free daily limit) and teaches the Personal Plan (kind, delete?). */
    val onDecision: (String, Boolean) -> Unit = { _, _ -> },
    /** Faz 3B-2: the scan's old screenshots (count, bytes) and opening their review. */
    val screenshots: Pair<Int, Long>? = null,
    val onOpenScreenshots: (() -> Unit)? = null,
)

/**
 * Faz 3B-1: the group list and one group at a time. Nothing moves without
 * the user's tap; every frame goes to the app's Trash (7 days).
 */
@Composable
internal fun SimilarPhotosFlow(repo: SimilarRepository, actions: SimilarActions, modifier: Modifier = Modifier) {
    val state by repo.state.collectAsState()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { if (state is SimilarState.Idle) repo.start() }
    val result = (state as? SimilarState.Ready)?.result
    val groups = result?.groups.orEmpty()
    val freeLeft = actions.groupsLeft

    fun openGroup(index: Int) {
        val key = groups[index].key
        if (index >= freeLeft) actions.onOpenAll { open = key } else open = key
    }

    var mode by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(enabled = open != null || mode != null) {
        if (mode == MODE_TYPES_REVIEW) mode = MODE_TYPES else if (mode != null) mode = null else open = null
    }
    PageFrame(modifier = modifier) {
        val index = groups.indexOfFirst { it.key == open }
        val typed = result?.typed.orEmpty()
        if (mode == MODE_BAD && result != null) {
            PhotoReviewScreen(
                photos = result.badShots,
                repo = repo,
                actions = actions,
                onDone = { mode = null },
            )
        } else if (mode == MODE_TYPES && result != null) {
            PhotoTypesScreen(
                documents = typed.filter { it.type == com.bangiapps.aicleaner.photo.PhotoReviewRules.PhotoType.DOCUMENT },
                memes = typed.filter { it.type == com.bangiapps.aicleaner.photo.PhotoReviewRules.PhotoType.MEME },
                screenshots = actions.screenshots,
                onOpenScreenshots = actions.onOpenScreenshots,
                onShow = { mode = MODE_TYPES_REVIEW },
            )
        } else if (mode == MODE_TYPES_REVIEW && result != null) {
            PhotoReviewScreen(
                photos = typed.sortedBy { it.type },
                repo = repo,
                actions = actions,
                onDone = { mode = MODE_TYPES },
            )
        } else if (open != null && index >= 0) {
            GroupScreen(
                found = groups[index],
                position = index + 1,
                total = groups.size,
                repo = repo,
                actions = actions,
                onNext = { removed, usedFree ->
                    val list = (repo.state.value as? SimilarState.Ready)?.result?.groups.orEmpty()
                    val next = if (removed) index else index + 1
                    val stillFree = if (actions.allOpen) Int.MAX_VALUE else (actions.groupsLeft - if (usedFree) 1 else 0).coerceAtLeast(0)
                    open = list.getOrNull(next)?.key?.takeIf { next < stillFree }
                },
                eyesClosed = result?.eyesClosed.orEmpty(),
            )
        } else {
            ListScreen(state, result, groups, actions, freeLeft, repo, onOpen = ::openGroup, onMode = { mode = it })
        }
    }
}

@Composable
private fun ListScreen(
    state: SimilarState,
    result: SimilarFinder.Result?,
    groups: List<SimilarGroup>,
    actions: SimilarActions,
    freeLeft: Int,
    repo: SimilarRepository,
    onOpen: (Int) -> Unit,
    onMode: (String) -> Unit,
) {
    val context = LocalContext.current
    val changedText = stringResource(R.string.photo_changed_rescan)
    val scope = rememberCoroutineScope()
    var confirmAll by remember { mutableStateOf(false) }
    val viewed = repo.store.groupsViewed
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (state is SimilarState.Looking || state is SimilarState.Idle) {
            item(key = "looking") {
                val looking = state as? SimilarState.Looking
                Column(Modifier.padding(vertical = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = Ink, modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.similar_looking), color = Ink, fontSize = 16.sp, fontWeight = AppWeights.Strong)
                    }
                    if (looking != null && looking.total > 1) {
                        AccentProgressBar(
                            progress = looking.done.toFloat() / looking.total,
                            trackColor = InkSoft.copy(alpha = 0.25f),
                            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                        )
                    }
                    Text(stringResource(R.string.similar_paused), color = InkSoft, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp))
                }
            }
            return@LazyColumn
        }
        result ?: return@LazyColumn
        if (result.modelMissing) {
            item(key = "model") { Text(stringResource(R.string.similar_model_missing), color = Ink, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = AppWeights.Strong) }
        }
        if (groups.isEmpty()) {
            item(key = "none") {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text(stringResource(R.string.similar_none_title), color = Ink, fontSize = 28.sp, lineHeight = 33.sp, fontWeight = AppWeights.Giant, modifier = Modifier.semantics { heading() })
                    Text(pluralStringResource(R.plurals.similar_none_body, result.photosLooked, result.photosLooked), color = InkSoft, fontSize = 15.sp, lineHeight = 21.sp)
                }
            }
        } else {
            item(key = "head") {
                Column {
                    GiantNumber(ByteFormatter.format(result.trashBytes), rememberGiantScale(), modifier = Modifier.fillMaxWidth())
                    Text(
                        pluralStringResource(R.plurals.similar_head_body, result.trashCount, result.trashCount, groups.size),
                        color = Ink,
                        fontSize = 16.sp,
                        lineHeight = 21.sp,
                        fontWeight = AppWeights.Strong,
                    )
                }
            }
            itemsIndexed(groups, key = { _, g -> g.key }) { index, group ->
                GroupCard(group, locked = index >= freeLeft, onClick = { onOpen(index) })
            }
            item(key = "notes") {
                Text(stringResource(R.string.similar_note_ai), color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
            }
            item(key = "buttons") {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(text = stringResource(R.string.similar_open_first), onClick = { onOpen(0) }, style = PillStyle.PAGE_ACTION)
                    Box(contentAlignment = Alignment.CenterStart) {
                        PillButton(
                            text = stringResource(R.string.similar_approve_all),
                            onClick = { if (actions.allOpen) confirmAll = true else actions.onOpenAll { confirmAll = true } },
                            style = PillStyle.INK_OUTLINE,
                            enabled = SimilarRules.approveAllEnabled(viewed),
                        )
                        if (!actions.allOpen) RewardBadge(modifier = Modifier.padding(start = 22.dp))
                    }
                    if (!SimilarRules.approveAllEnabled(viewed)) {
                        val left = SimilarRules.VIEW_BEFORE_APPROVE_ALL - viewed
                        Text(pluralStringResource(R.plurals.similar_approve_all_locked, left, left), color = InkSoft, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                    if (!actions.allOpen) {
                        Text(
                            stringResource(R.string.similar_today_note, RewardRules.FREE_GROUPS_PER_DAY),
                            color = Ink,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        // Faz 3B-2: one-by-one reviews, behind their switches.
        if (com.bangiapps.aicleaner.rewards.FeatureSwitches.BAD_SHOTS_AVAILABLE && result.badShots.isNotEmpty()) {
            item(key = "bad") {
                ReviewEntryCard(
                    stringResource(R.string.review_bad_title),
                    pluralStringResource(R.plurals.types_photo_count, result.badShots.size, result.badShots.size),
                    result.badShots.sumOf { it.item.sizeBytes },
                ) { onMode(MODE_BAD) }
            }
        }
        if (com.bangiapps.aicleaner.rewards.FeatureSwitches.PHOTO_TYPES_AVAILABLE && result.typed.isNotEmpty()) {
            item(key = "types") {
                ReviewEntryCard(
                    stringResource(R.string.types_entry),
                    pluralStringResource(R.plurals.types_photo_count, result.typed.size, result.typed.size),
                    result.typed.sumOf { it.item.sizeBytes },
                ) { onMode(MODE_TYPES) }
            }
        }
        if (result.photosLeft > 0) {
            item(key = "more") {
                LinkButton(
                    pluralStringResource(R.plurals.similar_more, result.photosLeft, result.photosLeft),
                    onClick = { repo.start(all = true) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    if (confirmAll) {
        val count = groups.sumOf { it.others.size }
        val bytes = groups.sumOf(SimilarGroup::trashBytes)
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            text = { Text(stringResource(R.string.similar_trash_note)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmAll = false
                    scope.launch {
                        var moved = 0L
                        var changed = 0
                        var movedCount = 0
                        groups.forEach { g ->
                            val result = repo.moveToTrash(g, SimilarRules.chosenForTrash(g, emptyList()))
                            moved += result.movedBytes
                            changed += result.changed
                            movedCount += result.moved
                        }
                        if (movedCount > 0) Toast.makeText(context, context.resources.getQuantityString(R.plurals.similar_moved, movedCount, movedCount, ByteFormatter.format(moved)), Toast.LENGTH_SHORT).show()
                        if (changed > 0) Toast.makeText(context, changedText, Toast.LENGTH_LONG).show()
                    }
                }) { Text(pluralStringResource(R.plurals.similar_move_button, count, count, ByteFormatter.format(bytes))) }
            },
            dismissButton = { TextButton(onClick = { confirmAll = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

@Composable
private fun GroupCard(group: SimilarGroup, locked: Boolean, onClick: () -> Unit) {
    SurfaceCard(modifier = Modifier.clickable(role = Role.Button, onClick = onClick), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        pluralStringResource(R.plurals.similar_group_title, group.members.size, dateLabel(group.takenMillis), group.members.size),
                        color = OnCard,
                        fontSize = 16.sp,
                        fontWeight = AppWeights.Title,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (locked) {
                        Spacer(Modifier.width(8.dp))
                        RewardBadge()
                    }
                }
                Text(groupSubtitle(group, locked), color = OnCardSoft, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2)
            }
            Text(ByteFormatter.format(group.trashBytes), color = Accent, fontSize = 15.sp, fontWeight = AppWeights.Giant)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PhotoTile(group.keeper, Modifier.size(52.dp), keeper = true, small = true)
            group.others.take(3).forEach { PhotoTile(it, Modifier.size(52.dp), checked = true, small = true) }
            if (group.others.size > 3) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(CardChip), contentAlignment = Alignment.Center) {
                    Text("+${group.others.size - 3}", color = OnCard, fontSize = 14.sp, fontWeight = AppWeights.Title)
                }
            }
        }
    }
}

@Composable
private fun groupSubtitle(group: SimilarGroup, locked: Boolean): String {
    val folder = folderLabel(group.keeper.folder)
    if (locked) return folder + " · " + stringResource(R.string.similar_sub_video)
    val seconds = (group.spanMillis / 1000L).toInt()
    val span = when {
        seconds <= 90 -> stringResource(R.string.similar_within_seconds, seconds.coerceAtLeast(1))
        seconds <= 60 * 60 -> stringResource(R.string.similar_within_minutes, (seconds + 59) / 60)
        else -> stringResource(R.string.similar_sub_alike)
    }
    return "$folder · $span"
}

private fun folderLabel(folder: String): String {
    val last = folder.trim('/').substringAfterLast('/')
    return if (last.isBlank()) folder else last
}

private fun dateLabel(millis: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))

@Composable
private fun PhotoTile(
    item: PhotoItem,
    modifier: Modifier,
    keeper: Boolean = false,
    checked: Boolean = false,
    small: Boolean = false,
    label: String? = null,
) {
    val uri = remember(item.path) { Uri.fromFile(File(item.path)).toString() }
    val bitmap by rememberThumbnail(uri, "image/jpeg")
    Box(
        modifier
            .clip(RoundedCornerShape(if (small) 10.dp else 14.dp))
            .background(CardChip)
            .then(if (keeper) Modifier.border(if (small) 3.dp else 2.dp, Accent, RoundedCornerShape(if (small) 10.dp else 14.dp)) else Modifier),
    ) {
        bitmap?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        // Small tiles are too narrow for the word in every language (it was cut to "KEE"):
        // the thick lime frame marks the kept frame there; the word stays on the big tiles.
        if (keeper && !small) {
            Text(
                stringResource(R.string.similar_keep_badge),
                color = Ink,
                fontSize = 12.sp,
                fontWeight = AppWeights.Giant,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .background(Accent, RoundedCornerShape(5.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
        if (checked) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(if (small) 18.dp else 22.dp).background(Accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = OnAccent, modifier = Modifier.size(if (small) 13.dp else 16.dp))
            }
        }
        if (label != null) {
            Text(
                label,
                color = OnCard,
                fontSize = 12.sp,
                fontWeight = AppWeights.Title,
                maxLines = 1,
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).background(CardChip, RoundedCornerShape(5.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun GroupScreen(
    found: SimilarGroup,
    position: Int,
    total: Int,
    repo: SimilarRepository,
    actions: SimilarActions,
    onNext: (removed: Boolean, usedFree: Boolean) -> Unit,
    eyesClosed: Set<Long> = emptySet(),
) {
    val context = LocalContext.current
    val changedText = stringResource(R.string.photo_changed_rescan)
    val scope = rememberCoroutineScope()
    // Frames the user chose to keep too (unchecked).
    val keep = remember(found.key) { mutableStateListOf<Long>() }
    // Audit 2.0 v64, item 4 (design W2): tap any frame to keep it instead.
    var keeperId by remember(found.key) { mutableStateOf(found.keeper.id) }
    val group = SimilarRules.withKeeper(found, keeperId)
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(found.key) { repo.markViewed() }
    val chosen = SimilarRules.chosenForTrash(group, keep)
    val bytes = chosen.sumOf(PhotoItem::sizeBytes)
    SurfaceCard(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.similar_detail_position, position, total, dateLabel(group.takenMillis)).uppercase(),
                    color = Accent,
                    fontSize = 13.sp,
                    fontWeight = AppWeights.Giant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                LinkButton(
                    stringResource(R.string.similar_not_similar),
                    onClick = {
                        repo.dismiss(group)
                        onNext(true, false)
                    },
                    color = OnCardSoft,
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth()) {
                PhotoTile(group.keeper, Modifier.fillMaxWidth().aspectRatio(1f), keeper = true)
                Text(
                    listOfNotNull(
                        stringResource(R.string.similar_sharpest).takeIf { group.keeper.id == found.keeper.id },
                        stringResource(R.string.similar_eyes_open).takeIf { group.keeper.id !in eyesClosed && group.members.any { it.id in eyesClosed } },
                        ByteFormatter.format(group.keeper.sizeBytes),
                    ).joinToString(" · "),
                    color = OnCard,
                    fontSize = 13.sp,
                    fontWeight = AppWeights.Title,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                        .background(CardChip, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Text(
                stringResource(R.string.similar_tap_to_keep),
                color = OnCardSoft,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                pluralStringResource(R.plurals.similar_to_trash_label, chosen.size, chosen.size),
                color = OnCardSoft,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = AppWeights.Strong,
            )
            Spacer(Modifier.height(10.dp))
            val tiles = group.alsoKept.map { it to true } + group.others.map { it to false }
            tiles.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    row.forEach { (item, edited) ->
                        val checked = !edited && item.id !in keep
                        val desc = if (checked) stringResource(R.string.similar_keep_badge) else ""
                        val keepThis = stringResource(R.string.similar_tap_to_keep)
                        Box(Modifier.weight(1f).aspectRatio(1f)) {
                            // Tap the frame: it becomes the one that stays (the old keeper is offered instead).
                            PhotoTile(
                                item,
                                Modifier
                                    .fillMaxSize()
                                    .clickable(onClickLabel = keepThis) {
                                        keep.remove(item.id)
                                        keeperId = item.id
                                    },
                                checked = checked,
                                small = true,
                                label = when {
                                    edited || !checked -> stringResource(R.string.similar_also_kept)
                                    item.id in eyesClosed -> stringResource(R.string.similar_eyes_closed)
                                    else -> null
                                },
                            )
                            // Tap the corner tick: keep this frame too (unchecked) or offer it again.
                            if (!edited) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .size(44.dp)
                                        .clickable(role = Role.Checkbox) {
                                            if (item.id in keep) keep.remove(item.id) else keep.add(item.id)
                                        }
                                        .semantics { stateDescription = desc },
                                )
                            }
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            PillButton(
                text = pluralStringResource(R.plurals.similar_move_button, chosen.size, chosen.size, ByteFormatter.format(bytes)),
                onClick = {
                    if (actions.groupsLeft == 0) {
                        actions.onOpenAll {}
                        return@PillButton
                    }
                    busy = true
                    scope.launch {
                        val result = repo.moveToTrash(group, chosen)
                        val moved = result.movedBytes
                        busy = false
                        if (result.changed > 0) {
                            // Audit 2.0 v64, item 3: a photo is not what the scan saw; it stays.
                            Toast.makeText(context, changedText, Toast.LENGTH_LONG).show()
                        }
                        if (moved > 0L) {
                            actions.onGroupCleaned()
                            Toast.makeText(
                                context,
                                context.resources.getQuantityString(R.plurals.similar_moved, result.moved, result.moved, ByteFormatter.format(moved)),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        onNext(moved > 0L || result.changed > 0, moved > 0L && !actions.allOpen)
                    }
                },
                style = PillStyle.PRIMARY,
                enabled = chosen.isNotEmpty() && !busy,
                busy = busy,
            )
            LinkButton(stringResource(R.string.similar_skip), onClick = { onNext(false, false) }, color = OnCard, modifier = Modifier.fillMaxWidth())
            Text(
                stringResource(R.string.similar_trash_note),
                color = OnCardSoft,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }
}
