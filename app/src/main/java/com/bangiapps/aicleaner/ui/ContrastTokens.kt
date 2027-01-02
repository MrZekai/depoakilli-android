package com.bangiapps.aicleaner.ui

import androidx.compose.ui.graphics.Color
import com.bangiapps.aicleaner.ui.theme.Accent
import com.bangiapps.aicleaner.ui.theme.CardBg
import com.bangiapps.aicleaner.ui.theme.CardChip
import com.bangiapps.aicleaner.ui.theme.CardRule
import com.bangiapps.aicleaner.ui.theme.Danger
import com.bangiapps.aicleaner.ui.theme.Ink
import com.bangiapps.aicleaner.ui.theme.InkSoft
import com.bangiapps.aicleaner.ui.theme.Mint
import com.bangiapps.aicleaner.ui.theme.Notice
import com.bangiapps.aicleaner.ui.theme.OnAccent
import com.bangiapps.aicleaner.ui.theme.OnCard
import com.bangiapps.aicleaner.ui.theme.OnCardSoft
import com.bangiapps.aicleaner.ui.theme.OnDanger
import com.bangiapps.aicleaner.ui.theme.PageBg
import com.bangiapps.aicleaner.ui.theme.Turquoise

/**
 * Text/background pairs of the design. Every pair below is checked for WCAG AA
 * (≥ 4.5:1) by ContrastTest.
 */
internal object ContrastTokens {
    /** Text on turquoise and mint is navy: white fails on both. */
    val OnBrightAction = Ink

    /** The bright grounds that carry dark text. */
    val BrightActionBackgrounds = listOf(Turquoise, Mint, CardRule)

    /** (text, background) pairs of the design. */
    val DesignPairs: List<Pair<Color, Color>> = listOf(
        Ink to PageBg,
        InkSoft to PageBg,
        OnAccent to Accent,
        Accent to PageBg,
        OnCard to CardBg,
        OnCardSoft to CardBg,
        Accent to CardBg,
        Accent to CardChip,
        Notice to CardBg,
        OnDanger to Danger,
    )

    /** A disabled action (B3): soft text on a pale chip, on any page. */
    val DisabledPair: Pair<Color, Color> = OnCardSoft to CardChip

    /** Pairs the design never uses (B3): white text on the page or on the bright grounds. */
    val ForbiddenPairs: List<Pair<Color, Color>> = listOf(OnAccent to PageBg, OnAccent to Turquoise, OnAccent to Mint)

    /** WCAG 2.x relative-luminance contrast ratio. */
    fun contrastRatio(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val (light, dark) = if (la >= lb) la to lb else lb to la
        return (light + 0.05) / (dark + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun channel(c: Float): Double {
            val v = c.toDouble()
            return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
}
