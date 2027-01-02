package com.bangiapps.aicleaner.ui.photo

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.photo.PhotoReviewRules
import com.bangiapps.aicleaner.photo.ReviewPhoto
import com.bangiapps.aicleaner.photo.SimilarRepository
import com.bangiapps.aicleaner.ui.common.CardDivider
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SurfaceCard
import com.bangiapps.aicleaner.ui.guide.RobotSays
import com.bangiapps.aicleaner.ui.media.rememberThumbnail
import com.bangiapps.aicleaner.ui.motion.SwipeAway
import com.bangiapps.aicleaner.ui.motion.SwipeStamp
import com.bangiapps.aicleaner.ui.motion.press
import com.bangiapps.aicleaner.ui.robot.RobotPose
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.OnAccent
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.Turquoise
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/**
 * Faz 3B-2: one photo at a time (keep / Trash). No bulk delete here; each
 * decision counts toward the daily decisions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PhotoReviewScreen(
    photos: List<ReviewPhoto>,
    repo: SimilarRepository,
    actions: SimilarActions,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var index by rememberSaveable { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    // The list shrinks as photos are decided; the first one left is always current.
    val total = remember { photos.size.coerceAtLeast(1) }
    val current = photos.firstOrNull()
    val left = actions.decisionsLeft
    val failedText = stringResource(R.string.review_move_failed)
    val changedText = stringResource(R.string.photo_changed_rescan)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Large letters or a short window: the page scrolls and the photo keeps a fair height.
        val tight = LocalDensity.current.fontScale > 1.15f || maxHeight < 560.dp
        Column(
            Modifier
                .fillMaxSize()
                .then(if (tight) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 20.dp),
        ) {
            // The two figures go under each other before a word would break.
            FlowRow(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.review_position, (index + 1).coerceAtMost(total), total),
                    color = Ink,
                    fontSize = 17.sp,
                    fontWeight = AppWeights.Title,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Text(pluralStringResource(R.plurals.review_decisions_left, left, left), color = Ink, fontSize = 13.sp, fontWeight = AppWeights.Strong)
            }
            if (current == null) {
                Text(stringResource(R.string.review_all_done), color = Ink, fontSize = 26.sp, lineHeight = 31.sp, fontWeight = AppWeights.Giant, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(16.dp))
                PillButton(text = stringResource(R.string.review_done), onClick = onDone, style = PillStyle.PAGE_ACTION)
                return@Column
            }
            val room = if (tight) Modifier.height(340.dp) else Modifier.weight(1f)
            // Everything about one photo starts again with the next one.
            key(current.item.path) {
                // A button flies the card off like a swipe does; the decision counts when it is gone.
                var leaving by remember { mutableStateOf<Boolean?>(null) }
                var returned by remember { mutableIntStateOf(0) }
                // The decision did not count: the card comes back.
                fun comeBack() {
                    leaving = null
                    returned++
                }
                fun answer(trash: Boolean) {
                    if (left == 0) {
                        actions.onMoreDecisions()
                        comeBack()
                        return
                    }
                    if (!trash) {
                        actions.onDecision(learnKey(current), false)
                        repo.keepReviewed(current)
                        index++
                        return
                    }
                    busy = true
                    scope.launch {
                        val result = repo.trashReviewed(current)
                        val moved = result.movedBytes
                        busy = false
                        if (moved > 0L) {
                            actions.onDecision(learnKey(current), true)
                            index++
                        } else if (result.changed > 0) {
                            // Audit 2.0 v64, item 3: the file is not what the scan saw; it stays.
                            Toast.makeText(context, changedText, Toast.LENGTH_LONG).show()
                            index++
                        } else {
                            Toast.makeText(context, failedText, Toast.LENGTH_SHORT).show()
                            comeBack()
                        }
                    }
                }
                SwipeAway(leaving = leaving, onAnswer = ::answer, returned = returned, modifier = room.fillMaxWidth()) { amount ->
                    PhotoCard(current, amount, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                RobotSays(
                    title = reviewTitle(current),
                    text = stringResource(if (current.badKind != null) R.string.review_keep_if_meant else R.string.review_keep_if_needed),
                    pose = if (leaving != null) RobotPose.NODDING else RobotPose.ASKING,
                    robot = 72.dp,
                    gesture = current.item.path,
                )
                Spacer(Modifier.height(10.dp))
                val trashButton: @Composable (Modifier) -> Unit = { place ->
                    ChoiceButton(
                        text = stringResource(R.string.review_trash),
                        icon = Icons.Outlined.Delete,
                        strong = true,
                        enabled = !busy && leaving == null,
                        busy = busy,
                        onClick = { leaving = true },
                        modifier = place,
                    )
                }
                val keepButton: @Composable (Modifier) -> Unit = { place ->
                    ChoiceButton(
                        text = stringResource(R.string.review_keep),
                        icon = Icons.Outlined.Check,
                        strong = false,
                        enabled = !busy && leaving == null,
                        onClick = { leaving = false },
                        modifier = place,
                    )
                }
                // With large letters each button gets a whole line, so no word breaks.
                if (tight) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        trashButton(Modifier.fillMaxWidth())
                        keepButton(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        trashButton(Modifier.weight(1f))
                        keepButton(Modifier.weight(1f))
                    }
                }
            }
            Text(
                stringResource(R.string.review_no_bulk),
                color = Ink,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            )
        }
    }
}

/** The photo that is dragged left (Trash) or right (Keep), with what the scan knows about it. */
@Composable
private fun PhotoCard(photo: ReviewPhoto, amount: () -> Float, modifier: Modifier) {
    SurfaceCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ReviewImage(photo, Modifier.fillMaxSize())
            SwipeStamp(stringResource(R.string.review_trash), AbsoluteAlignment.TopRight, CardChip) { -amount() }
            SwipeStamp(stringResource(R.string.review_keep), AbsoluteAlignment.TopLeft, Turquoise) { amount() }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            listOf(
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(photo.item.takenMillis)),
                ByteFormatter.format(photo.item.sizeBytes),
                photo.item.folder.trim('/').substringAfterLast('/'),
            ).joinToString(" · "),
            color = OnCardSoft,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        if (photo.important) {
            Text(stringResource(R.string.review_important), color = Accent, fontSize = 14.sp, fontWeight = AppWeights.Title, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** One of the two large answers; the label wraps instead of being cut. */
@Composable
private fun ChoiceButton(
    text: String,
    icon: ImageVector,
    strong: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
) {
    val content = if (strong) OnAccent else Accent
    val touch = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = touch,
        modifier = modifier.press(touch).heightIn(min = 68.dp),
        shape = RoundedCornerShape(34.dp),
        color = if (strong) Accent else CardChip,
        contentColor = content,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
        ) {
            if (busy) {
                CircularProgressIndicator(color = content, strokeWidth = 3.dp, modifier = Modifier.size(26.dp))
            } else {
                Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(8.dp))
                Text(text, color = content, fontWeight = AppWeights.Giant, fontSize = 18.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
            }
        }
    }
}

/** The Personal Plan learns per kind (cleanup group name). */
private fun learnKey(photo: ReviewPhoto): String =
    if (photo.badKind != null) com.bangiapps.aicleaner.model.CleanupGroup.BAD_SHOT.name else com.bangiapps.aicleaner.model.CleanupGroup.PHOTO_TYPE.name

@Composable
private fun reviewTitle(photo: ReviewPhoto): String = stringResource(
    when {
        photo.badKind == PhotoReviewRules.BadKind.BLURRY -> R.string.review_blurry
        photo.badKind == PhotoReviewRules.BadKind.DARK -> R.string.review_dark
        photo.type == PhotoReviewRules.PhotoType.MEME -> R.string.review_meme
        else -> R.string.review_document
    },
)

@Composable
private fun ReviewImage(photo: ReviewPhoto, modifier: Modifier) {
    val uri = remember(photo.item.path) { Uri.fromFile(File(photo.item.path)).toString() }
    val bitmap by rememberThumbnail(uri, "image/jpeg")
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(CardChip)) {
        bitmap?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
    }
}

/** Faz 3B-2 photo types ("work hidden in your gallery"): the rows and "Show one by one". */
@Composable
internal fun PhotoTypesScreen(
    documents: List<ReviewPhoto>,
    memes: List<ReviewPhoto>,
    screenshots: Pair<Int, Long>?,
    onOpenScreenshots: (() -> Unit)?,
    onShow: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.types_title), color = Ink, fontSize = 38.sp, lineHeight = 42.sp, fontWeight = AppWeights.Giant, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.types_body), color = Ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = AppWeights.Strong, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
        SurfaceCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            // Only kinds that have photos (an empty "0 photos · 0 B" row says nothing).
            var rows = 0
            if (documents.isNotEmpty()) {
                rows++
                TypeRow(
                    stringResource(R.string.types_documents),
                    pluralStringResource(R.plurals.types_photo_count, documents.size, documents.size) +
                        if (documents.any(ReviewPhoto::important)) " · " + stringResource(R.string.types_important_note) else "",
                    documents.sumOf { it.item.sizeBytes },
                    documents.firstOrNull(),
                    onClick = null,
                )
            }
            if (screenshots != null && screenshots.first > 0) {
                if (rows++ > 0) CardDivider()
                TypeRow(
                    stringResource(R.string.types_screenshots),
                    pluralStringResource(R.plurals.types_photo_count, screenshots.first, screenshots.first),
                    screenshots.second,
                    null,
                    onClick = onOpenScreenshots,
                )
            }
            if (memes.isNotEmpty()) {
                if (rows > 0) CardDivider()
                TypeRow(
                    stringResource(R.string.types_memes),
                    pluralStringResource(R.plurals.types_photo_count, memes.size, memes.size),
                    memes.sumOf { it.item.sizeBytes },
                    memes.firstOrNull(),
                    onClick = null,
                )
            }
        }
        Text(stringResource(R.string.types_note_ai), color = Ink, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 14.dp))
        Spacer(Modifier.height(20.dp))
        PillButton(
            text = stringResource(R.string.types_show),
            onClick = onShow,
            style = PillStyle.PAGE_ACTION,
            enabled = documents.isNotEmpty() || memes.isNotEmpty(),
        )
    }
}

@Composable
private fun TypeRow(title: String, subtitle: String, bytes: Long, sample: ReviewPhoto?, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(CardChip)) {
            if (sample != null) {
                val uri = remember(sample.item.path) { Uri.fromFile(File(sample.item.path)).toString() }
                val bitmap by rememberThumbnail(uri, "image/jpeg")
                bitmap?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = OnCard, fontSize = 16.sp, fontWeight = AppWeights.Title)
            Text(subtitle, color = OnCardSoft, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Text(ByteFormatter.format(bytes), color = Accent, fontSize = 15.sp, fontWeight = AppWeights.Giant)
    }
}

/** Entry cards on the similar-photo list (Faz 3B-2). */
@Composable
internal fun ReviewEntryCard(title: String, subtitle: String, bytes: Long, onClick: () -> Unit) {
    SurfaceCard(modifier = Modifier.clickable(role = Role.Button, onClick = onClick), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = OnCard, fontSize = 16.sp, fontWeight = AppWeights.Title)
                Text(subtitle, color = OnCardSoft, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Text(ByteFormatter.format(bytes), color = Accent, fontSize = 15.sp, fontWeight = AppWeights.Giant)
        }
    }
}

