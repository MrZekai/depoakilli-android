package com.bangiapps.aicleaner.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bangiapps.aicleaner.BuildConfig
import com.bangiapps.aicleaner.R
import com.bangiapps.aicleaner.model.DeviceInfoSnapshot
import com.bangiapps.aicleaner.rewards.RewardRules
import com.bangiapps.aicleaner.ui.common.AppSheet
import com.bangiapps.aicleaner.ui.common.CardDivider
import com.bangiapps.aicleaner.ui.common.CardRow
import com.bangiapps.aicleaner.ui.common.LinkButton
import com.bangiapps.aicleaner.ui.common.PageFrame
import com.bangiapps.aicleaner.ui.common.PageTitle
import com.bangiapps.aicleaner.ui.common.PillButton
import com.bangiapps.aicleaner.ui.common.PillStyle
import com.bangiapps.aicleaner.ui.common.SheetBody
import com.bangiapps.aicleaner.ui.common.SheetTitle
import com.bangiapps.aicleaner.ui.common.SurfaceCard
import com.bangiapps.aicleaner.ui.common.bidiWrap
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.AppWeights
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft

/**
 * Settings (T5.10) on Accent: black groups of 52 dp rows with a Accent status
 * and an arrow — the ad-free hour; access and language; kept files and
 * folders not suggested; rate, share, feedback and privacy & terms.
 */
@Composable
internal fun SettingsDetailScreen(
    listState: LazyListState = rememberLazyListState(),
    /** Minutes left without ads (0: none). */
    adFreeMinutes: Int = 0,
    onAdFree: () -> Unit = {},
    /** The one-time purchase is owned. */
    adsRemoved: Boolean = false,
    onRemoveAds: () -> Unit = {},
    /** Shown where the law asks for a way back to the ad consent form. */
    onAdPrivacy: (() -> Unit)? = null,
    onOpenLanguageSettings: () -> Unit,
    onRateApp: () -> Unit,
    onSendFeedback: () -> Unit,
    onShareApp: () -> Unit,
    onOpenPrivacyAccess: () -> Unit,
    onOpenLegalPage: (LegalPage) -> Unit,
    modifier: Modifier = Modifier,
    keptItemCount: Int = 0,
    onClearKeptItems: () -> Unit = {},
    excludedFolders: List<com.bangiapps.aicleaner.data.ExcludedFolder> = emptyList(),
    onIncludeFolder: (com.bangiapps.aicleaner.data.ExcludedFolder) -> Unit = {},
    hasAllFilesAccess: Boolean = false,
    hasUsageAccess: Boolean = false,
    /** Faz 3A-1: Storage Watch row (opens Z3 when on, Z2 when off). */
    watchOn: Boolean = false,
    onOpenWatch: () -> Unit = {},
    /** Faz 3C: "What I learned" (shown only while the Personal Plan is on). */
    onOpenLearned: (() -> Unit)? = null,
) {
    var showFeedbackDialog by rememberSaveable { mutableStateOf(false) }
    var confirmClearKept by rememberSaveable { mutableStateOf(false) }
    var showExcluded by rememberSaveable { mutableStateOf(false) }
    var showLegal by rememberSaveable { mutableStateOf(false) }
    val on = stringResource(R.string.settings_status_on)
    val off = stringResource(R.string.settings_status_off)
    val locale = LocalConfiguration.current.locales[0]
    val languageName = locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }

    if (confirmClearKept) {
        AppSheet(onDismiss = { confirmClearKept = false }) {
            SheetTitle(stringResource(R.string.settings_kept_files, keptItemCount))
            SheetBody(stringResource(R.string.settings_kept_reset_confirm))
            PillButton(
                text = stringResource(R.string.settings_kept_reset),
                onClick = {
                    confirmClearKept = false
                    onClearKeptItems()
                },
                style = PillStyle.PRIMARY,
            )
            LinkButton(
                stringResource(R.string.cancel),
                onClick = { confirmClearKept = false },
                color = OnCard,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (showExcluded) {
        AppSheet(onDismiss = { showExcluded = false }) {
            SheetTitle(stringResource(R.string.settings_excluded_title))
            // V11: folders the user does not want suggestions from, removable one by one.
            excludedFolders.forEach { folder ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(folder.name, color = OnCard, fontWeight = AppWeights.Strong)
                        Text(
                            com.bangiapps.aicleaner.ui.common.bidiWrap(folder.relativePath),
                            color = OnCardSoft,
                            fontSize = 13.sp,
                        )
                    }
                    LinkButton(
                        stringResource(R.string.settings_excluded_remove),
                        onClick = { onIncludeFolder(folder) },
                        color = Accent,
                    )
                }
            }
            if (excludedFolders.isEmpty()) SheetBody(stringResource(R.string.settings_status_off), soft = true)
        }
    }
    if (showLegal) {
        AppSheet(onDismiss = { showLegal = false }) {
            SheetTitle(stringResource(R.string.settings_privacy_terms))
            LegalPage.entries.forEach { page ->
                CardRow(
                    title = stringResource(page.titleRes),
                    onClick = {
                        showLegal = false
                        onOpenLegalPage(page)
                    },
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }
            CardRow(
                title = stringResource(R.string.security_center_title),
                onClick = {
                    showLegal = false
                    onOpenPrivacyAccess()
                },
            )
        }
    }
    if (showFeedbackDialog) {
        FeedbackDialog(
            onOpenEmailApp = {
                showFeedbackDialog = false
                onSendFeedback()
            },
            onDismiss = { showFeedbackDialog = false },
        )
    }

    PageFrame(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "settings-pro") {
                SettingsGroup {
                    CardRow(
                        title = stringResource(if (adsRemoved) R.string.buy_owned else R.string.buy_title),
                        icon = Icons.Outlined.Block,
                        onClick = if (adsRemoved) null else onRemoveAds,
                    )
                    CardDivider()
                    if (!adsRemoved) CardRow(
                        title = if (adFreeMinutes > 0) {
                            pluralStringResource(R.plurals.ad_free_left, adFreeMinutes, adFreeMinutes)
                        } else {
                            stringResource(R.string.reward_ad_free_title, RewardRules.AD_FREE_MINUTES)
                        },
                        status = null,
                        icon = Icons.Outlined.PlayArrow,
                        onClick = if (adFreeMinutes > 0) null else onAdFree,
                        showArrow = adFreeMinutes == 0,
                    )
                    if (!adsRemoved) CardDivider()
                    CardRow(
                        title = stringResource(R.string.watch_settings_row),
                        status = if (watchOn) on else off,
                        icon = Icons.Outlined.NotificationsActive,
                        onClick = onOpenWatch,
                    )
                    onOpenLearned?.takeIf { com.bangiapps.aicleaner.rewards.FeatureSwitches.PERSONAL_PLAN_AVAILABLE }?.let { open ->
                        CardDivider()
                        CardRow(
                            title = stringResource(R.string.learned_link),
                            status = null,
                            icon = Icons.Outlined.AutoAwesome,
                            onClick = open,
                        )
                    }
                }
            }
            item(key = "settings-access") {
                SettingsGroup {
                    CardRow(
                        title = stringResource(R.string.security_storage_access),
                        status = if (hasAllFilesAccess) on else off,
                        icon = Icons.Outlined.Storage,
                        onClick = onOpenPrivacyAccess,
                    )
                    CardDivider()
                    CardRow(
                        title = stringResource(R.string.security_usage_access),
                        status = if (hasUsageAccess) on else off,
                        icon = Icons.Outlined.QueryStats,
                        onClick = onOpenPrivacyAccess,
                    )
                    CardDivider()
                    CardRow(
                        title = stringResource(R.string.language_settings),
                        status = languageName,
                        icon = Icons.Outlined.Language,
                        onClick = onOpenLanguageSettings,
                    )
                }
            }
            item(key = "settings-choices") {
                SettingsGroup {
                    // V10: files kept in the swipe review; resetting asks first.
                    CardRow(
                        title = stringResource(R.string.settings_kept_row),
                        status = keptItemCount.toString(),
                        icon = Icons.Outlined.BookmarkBorder,
                        onClick = if (keptItemCount > 0) ({ confirmClearKept = true }) else null,
                        showArrow = keptItemCount > 0,
                    )
                    CardDivider()
                    CardRow(
                        title = stringResource(R.string.settings_excluded_row),
                        status = excludedFolders.size.toString(),
                        icon = Icons.Outlined.FolderOff,
                        onClick = if (excludedFolders.isNotEmpty()) ({ showExcluded = true }) else null,
                        showArrow = excludedFolders.isNotEmpty(),
                    )
                }
            }
            item(key = "settings-about") {
                SettingsGroup {
                    CardRow(stringResource(R.string.rate_us), icon = Icons.Outlined.StarOutline, onClick = onRateApp)
                    CardDivider()
                    CardRow(stringResource(R.string.share_app), icon = Icons.Outlined.Share, onClick = onShareApp)
                    CardDivider()
                    CardRow(
                        stringResource(R.string.send_feedback),
                        icon = Icons.Outlined.MailOutline,
                        onClick = { showFeedbackDialog = true },
                    )
                    CardDivider()
                    onAdPrivacy?.let { open ->
                        CardRow(stringResource(R.string.ad_privacy_preferences), icon = Icons.Outlined.Policy, onClick = open)
                        CardDivider()
                    }
                    CardRow(
                        stringResource(R.string.settings_privacy_terms),
                        icon = Icons.Outlined.Policy,
                        onClick = { showLegal = true },
                    )
                }
            }
        }
    }
}

/** One black group of settings rows. */
@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    SurfaceCard(contentPadding = PaddingValues(vertical = 4.dp), content = content)
}

/**
 * Feedback contact sheet.
 *
 * Opening the mail app directly dropped users without a configured account
 * into the mail app's account setup, with no way to see where to write
 * (QA v43 #10). The address is now shown and selectable, can be copied, and the
 * mail app is offered through Android's app chooser.
 */
@Composable
internal fun FeedbackDialog(
    onOpenEmailApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val supportEmail = BuildConfig.SUPPORT_EMAIL.trim()
    var copied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.MailOutline, contentDescription = null, tint = Accent) },
        title = { Text(stringResource(R.string.send_feedback), fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.feedback_dialog_body))
                if (supportEmail.isNotBlank()) {
                    SelectionContainer {
                        Text(
                            supportEmail,
                            fontWeight = FontWeight.Bold,
                            color = Accent,
                        )
                    }
                    if (copied) {
                        Text(
                            stringResource(R.string.feedback_address_copied),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenEmailApp) {
                Text(stringResource(R.string.feedback_open_email))
            }
        },
        dismissButton = {
            if (supportEmail.isNotBlank()) {
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        if (clipboard != null) {
                            clipboard.setPrimaryClip(ClipData.newPlainText(supportEmail, supportEmail))
                            copied = true
                        }
                    },
                ) {
                    Text(stringResource(R.string.feedback_copy_address))
                }
            }
        },
    )
}

@Composable
internal fun LegalDetailScreen(page: LegalPage, info: DeviceInfoSnapshot, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    // Paragraph by paragraph: one Text with several licences would be slow to lay out.
    val licenses = remember(page) {
        if (page != LegalPage.LICENSES) {
            emptyList()
        } else {
            runCatching { assets.open("licenses.txt").bufferedReader().use { it.readText() } }.getOrDefault("").trim().split(Regex("\n\\s*\n"))
        }
    }
    val policyBody = when (page) {
        LegalPage.PRIVACY -> stringResource(R.string.privacy_policy_body_v300)
        LegalPage.TERMS -> stringResource(R.string.terms_of_service_body_v300)
        LegalPage.ABOUT -> stringResource(R.string.about_app_body_v050, info.appVersion)
        LegalPage.LICENSES -> ""
    }
    val supportEmail = BuildConfig.SUPPORT_EMAIL.trim()
    val body = if (page in setOf(LegalPage.PRIVACY, LegalPage.TERMS) && supportEmail.isNotBlank()) {
        policyBody + "\n\n" + stringResource(R.string.legal_contact, supportEmail)
    } else {
        policyBody
    }
    PageFrame(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { PageTitle(stringResource(page.titleRes), size = 32) }
            items(licenses) { paragraph ->
                Text(paragraph, color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
            }
            if (body.isNotEmpty()) item {
                SurfaceCard(contentPadding = PaddingValues(18.dp)) {
                    Text(body, color = OnCard, fontSize = 15.sp, lineHeight = 22.sp)
                }
            }
        }
    }
}
