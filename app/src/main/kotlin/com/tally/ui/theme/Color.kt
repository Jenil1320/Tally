package com.tally.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** One category's pair of colours: [ink] for its icon and chart slice, [tile] for the square behind the icon. */
@Immutable
data class Tone(
    val ink: Color,
    val tile: Color,
)

/**
 * The colour roles, in a light and a dark set ([lightColors], [darkColors]).
 *
 * Components read them through `TallyTheme.colors`, not `MaterialTheme`. The
 * values are the ones in the approved design (ADR-0013). `ground` is also in
 * `res/values(-night)/colors.xml`, so the first frame matches the splash.
 */
@Immutable
data class TallyColors(
    val isDark: Boolean,
    // The page, and the cards that sit on it.
    val ground: Color,
    val card: Color,
    // Text: the main tone and the quiet one.
    val ink: Color,
    val mid: Color,
    // Tracks, and the tile of a payment with no category.
    val line: Color,
    // The one main action or figure of a screen.
    val brand: Color,
    val onBrand: Color,
    // A softer action, and the selected tab.
    val tint: Color,
    val onTint: Color,
    // Overspend and delete.
    val bad: Color,
    val badTint: Color,
    // Limit rings, switches and the selected choice.
    val gauge: Color,
    val onGauge: Color,
    // Charts: the figures of this period, the period before it, and a change upwards.
    val chart: Color,
    val chartEarlier: Color,
    val chartUp: Color,
    // One hue in four steps, from few to many.
    val heat: List<Color>,
    val categories: List<Tone>,
) {
    /** The tone for a category's stored colour index. It never changes for a category. */
    fun category(index: Int): Tone = categories[index.mod(categories.size)]
}

private fun tone(
    ink: Long,
    tile: Long,
) = Tone(Color(ink), Color(tile))

/*
 * Category tones by index: 0 groceries, 1 eating out, 2 transport, 3 shopping,
 * 4 bills, 5 health, 6 entertainment, 7 home, 8 other, 9 rent, 10 subscriptions.
 * Lightness differs as well as hue, and each one always appears with its icon and
 * name, so no meaning rests on colour alone.
 */

val lightColors =
    TallyColors(
        isDark = false,
        ground = Color(0xFFF3F4F1),
        card = Color(0xFFFFFFFF),
        ink = Color(0xFF171A18),
        mid = Color(0xFF5B615D),
        line = Color(0xFFDDE0DB),
        brand = Color(0xFF12473A),
        onBrand = Color(0xFFFFFFFF),
        tint = Color(0xFFDFEAE4),
        onTint = Color(0xFF12473A),
        bad = Color(0xFFB3261E),
        badTint = Color(0xFFFBE6E4),
        gauge = Color(0xFF12473A),
        onGauge = Color(0xFFFFFFFF),
        chart = Color(0xFF0F7F58),
        chartEarlier = Color(0xFF868D88),
        chartUp = Color(0xFFB04B08),
        heat = listOf(Color(0xFF8CC0A8), Color(0xFF5FA586), Color(0xFF2F8A66), Color(0xFF0F6B4A)),
        categories =
            listOf(
                tone(0xFF27714A, 0xFFE4F3EA),
                tone(0xFFB04B08, 0xFFFDF0E6),
                tone(0xFF7554C9, 0xFFF3EFFC),
                tone(0xFF0B7A83, 0xFFE0F2F3),
                tone(0xFF3E4C63, 0xFFE8EBF1),
                tone(0xFFC8385A, 0xFFFCE8ED),
                tone(0xFF8E1F55, 0xFFFAE2EE),
                tone(0xFF7D5A12, 0xFFF7EEDA),
                tone(0xFF5B615D, 0xFFE9EBE8),
                tone(0xFF1F5AA6, 0xFFE3ECF8),
                tone(0xFF5A6B12, 0xFFF0F4DC),
            ),
    )

val darkColors =
    TallyColors(
        isDark = true,
        ground = Color(0xFF121412),
        card = Color(0xFF1E211F),
        ink = Color(0xFFF2F4F2),
        mid = Color(0xFFA9B0AB),
        line = Color(0xFF363B38),
        brand = Color(0xFF23705A),
        onBrand = Color(0xFFFFFFFF),
        tint = Color(0xFF24443A),
        onTint = Color(0xFFD5E9DF),
        bad = Color(0xFFFFB4AB),
        badTint = Color(0xFF4A2320),
        gauge = Color(0xFFE7ECE9),
        onGauge = Color(0xFF1E211F),
        chart = Color(0xFF3FA67A),
        chartEarlier = Color(0xFF8A928D),
        chartUp = Color(0xFFFFB066),
        heat = listOf(Color(0xFF2A5A48), Color(0xFF357A60), Color(0xFF45A07C), Color(0xFF6CCBA2)),
        categories =
            listOf(
                tone(0xFF4FB889, 0xFF1F3B2E),
                tone(0xFFFFB066, 0xFF4A2E17),
                tone(0xFFD9CBFF, 0xFF372C52),
                tone(0xFF63C7CF, 0xFF173A3D),
                tone(0xFFB3C0D6, 0xFF2C3442),
                tone(0xFFFF8FA6, 0xFF4B222C),
                tone(0xFFF07FB3, 0xFF4A2137),
                tone(0xFFE2BE72, 0xFF3F3218),
                tone(0xFFB4BBB6, 0xFF313633),
                tone(0xFF7FB2F5, 0xFF22344F),
                tone(0xFFBCD06C, 0xFF333A18),
            ),
    )

val LocalTallyColors = staticCompositionLocalOf { lightColors }
