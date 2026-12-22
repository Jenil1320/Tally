package com.tally.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Tally's type scale. One family, Geist, for words and money. Money uses tabular
 * figures (`tnum`), so amounts in a column line up and never move as they change
 * (see `TNum`). Nothing a person must read is smaller than 14 sp, except the
 * tab labels.
 *
 * Fonts are bundled as assets (fetched by `scripts/fetch-geist-fonts.*` and
 * git-ignored), so the family is built from the `AssetManager` at runtime via
 * [rememberTallyTypography] rather than from `res/font`.
 */
@Immutable
data class TallyTypography(
    // screen titles
    val headline: TextStyle,
    // default running text
    val body: TextStyle,
    // the first line of a row
    val bodyStrong: TextStyle,
    // buttons
    val button: TextStyle,
    // group titles, choices
    val label: TextStyle,
    // the second line of a row
    val caption: TextStyle,
    // tab labels
    val tab: TextStyle,
    // the one big figure on a screen
    val numericHero: TextStyle,
    // keypad digits
    val numericKey: TextStyle,
    // row amounts
    val numericMedium: TextStyle,
    // day totals
    val numericSmall: TextStyle,
)

private const val TABULAR = "tnum"

private fun buildTypography(geist: FontFamily): TallyTypography {
    fun style(
        size: Int,
        line: Int,
        weight: FontWeight = FontWeight.Medium,
        tracking: Double = 0.0,
        features: String? = null,
    ) = TextStyle(
        fontFamily = geist,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = tracking.em,
        fontFeatureSettings = features,
    )
    return TallyTypography(
        headline = style(22, 28, FontWeight.SemiBold, tracking = -0.015),
        body = style(16, 24, FontWeight.Normal),
        bodyStrong = style(16, 22),
        button = style(16, 22, FontWeight.SemiBold),
        label = style(14, 20),
        caption = style(14, 19, FontWeight.Normal),
        tab = style(12, 16),
        numericHero = style(64, 68, tracking = -0.035, features = TABULAR),
        numericKey = style(26, 32, features = TABULAR),
        numericMedium = style(16, 22, features = TABULAR),
        numericSmall = style(14, 20, features = TABULAR),
    )
}

/**
 * Builds the Geist typography from bundled assets. Remembered so the
 * `FontFamily` (and its backing typefaces) is created once per composition root,
 * not on every recomposition.
 */
@Composable
fun rememberTallyTypography(): TallyTypography {
    val assets = LocalContext.current.assets
    return remember(assets) {
        buildTypography(
            FontFamily(
                Font("fonts/Geist-Regular.ttf", assets, FontWeight.Normal),
                Font("fonts/Geist-Medium.ttf", assets, FontWeight.Medium),
                Font("fonts/Geist-SemiBold.ttf", assets, FontWeight.SemiBold),
            ),
        )
    }
}

/**
 * Fallback typography for previews and tests that render without the bundled
 * assets. `TallyTheme` overrides this with the real Geist family.
 */
val LocalTallyTypography = staticCompositionLocalOf { buildTypography(FontFamily.Default) }
