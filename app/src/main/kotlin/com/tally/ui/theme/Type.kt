package com.tally.ui.theme

import android.content.res.AssetManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * The type scale. One family, Figtree, for words and money. Every style uses
 * tabular figures, so amounts in a column line up. Nothing is smaller than 14 sp,
 * except the tab labels.
 */
@Immutable
data class TallyTypography(
    // screen titles
    val title: TextStyle,
    // the title of a group of rows
    val group: TextStyle,
    // the first line of a row, amounts in rows, buttons
    val row: TextStyle,
    // running text
    val text: TextStyle,
    // the second line of a row, day totals
    val support: TextStyle,
    // the one big figure on a screen
    val amountLarge: TextStyle,
    // keypad digits
    val amountKey: TextStyle,
    // tab labels
    val tab: TextStyle,
)

private fun buildTypography(family: FontFamily): TallyTypography {
    fun style(
        size: Int,
        line: Int,
        weight: FontWeight,
        tracking: Double = 0.0,
    ) = TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = tracking.em,
        fontFeatureSettings = "tnum",
        // One line of text is as tall as its line height, as in Figma. The default cuts the space above and below it.
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    return TallyTypography(
        title = style(26, 32, FontWeight.Bold, tracking = -0.01),
        group = style(17, 24, FontWeight.SemiBold),
        row = style(16, 22, FontWeight.SemiBold),
        text = style(16, 24, FontWeight.Normal),
        support = style(14, 20, FontWeight.Medium),
        amountLarge = style(44, 52, FontWeight.Bold, tracking = -0.02),
        amountKey = style(28, 34, FontWeight.SemiBold),
        tab = style(12, 16, FontWeight.SemiBold),
    )
}

private fun figtree(assets: AssetManager) =
    FontFamily(
        Font("fonts/Figtree-Regular.ttf", assets, FontWeight.Normal),
        Font("fonts/Figtree-Medium.ttf", assets, FontWeight.Medium),
        Font("fonts/Figtree-SemiBold.ttf", assets, FontWeight.SemiBold),
        Font("fonts/Figtree-Bold.ttf", assets, FontWeight.Bold),
    )

/** Builds the typography from the bundled fonts, once for each composition root. */
@Composable
fun rememberTallyTypography(): TallyTypography {
    val assets = LocalContext.current.assets
    return remember(assets) { buildTypography(figtree(assets)) }
}

/** The fallback outside `TallyTheme`, which replaces it with the real family. */
val LocalTallyTypography = staticCompositionLocalOf { buildTypography(FontFamily.Default) }
