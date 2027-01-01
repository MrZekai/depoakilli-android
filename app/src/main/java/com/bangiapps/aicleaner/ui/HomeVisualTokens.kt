package com.bangiapps.aicleaner.ui

import androidx.compose.ui.unit.dp
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.CardRule
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.PageBg

/**
 * Page-level tokens of the "Make Room" design (Faz 5): Accent pages, black
 * surfaces, one accent. No gradients and no navy tones anywhere.
 */
internal object HomeVisualTokens {
    val Page = PageBg
    val OnPage = Ink
    val OnPageSoft = InkSoft

    val Surface = CardBg
    val SurfaceElevated = CardChip
    val Divider = CardRule

    val TextPrimary = OnCard
    val TextSecondary = OnCardSoft

    val PageHorizontalPadding = 16.dp
    val SectionSpacing = 14.dp
    val CardRadius = 24.dp
    val CompactRadius = 20.dp
}
