package com.bangiapps.aicleaner.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.sp

/**
 * The single theme of the app: ice pages, white surfaces, cobalt actions. There
 * is no separate light/dark variant. Text on pages uses [Ink], text on cards
 * [OnCard].
 */
private val AppColors = lightColorScheme(
    primary = Accent,
    onPrimary = OnAccent,
    primaryContainer = CardChip,
    onPrimaryContainer = OnCard,
    secondary = Accent,
    onSecondary = OnAccent,
    secondaryContainer = CardChip,
    onSecondaryContainer = OnCard,
    tertiary = Turquoise,
    onTertiary = Ink,
    background = PageBg,
    onBackground = Ink,
    surface = CardBg,
    onSurface = OnCard,
    surfaceVariant = CardChip,
    onSurfaceVariant = OnCardSoft,
    surfaceContainerLowest = CardBg,
    surfaceContainerLow = CardBg,
    surfaceContainer = CardBg,
    surfaceContainerHigh = CardBg,
    surfaceContainerHighest = CardBg,
    surfaceBright = CardChip,
    surfaceDim = CardBg,
    inverseSurface = OnCard,
    inverseOnSurface = CardBg,
    inversePrimary = Mint,
    error = Danger,
    onError = OnDanger,
    errorContainer = Danger,
    onErrorContainer = OnDanger,
    outline = CardRule,
    outlineVariant = CardRule,
    scrim = Ink,
)

@Composable
fun CleanerTheme(content: @Composable () -> Unit) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    // Material's labelSmall is 11 sp; appTypography keeps every text at 12 sp or larger.
    val typography: Typography = remember(language) {
        val base = appTypography(appFontFamily(language))
        base.copy(labelSmall = base.labelSmall.copy(fontSize = 12.sp, lineHeight = 16.sp))
    }
    MaterialTheme(
        colorScheme = AppColors,
        typography = typography,
        content = content,
    )
}
