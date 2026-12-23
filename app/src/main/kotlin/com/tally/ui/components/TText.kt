package com.tally.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import com.tally.ui.theme.TallyTheme

/**
 * The base text atom. It defaults to running text in the main tone. Use the
 * `TallyTheme.typography` styles for other roles.
 *
 * An amount that stands on its own goes through [TNum], not through here. An
 * amount inside a sentence is text (see `ui/model/Wording.kt`).
 */
@Composable
fun TText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = TallyTheme.typography.text,
    color: Color = TallyTheme.colors.ink,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
    )
}

/**
 * Text on one line that gets smaller when it is wider than its space, so a large
 * amount or a large system font never cuts it off.
 */
@Composable
fun TFitText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = TallyTheme.colors.ink,
) {
    BoxWithConstraints(modifier = modifier) {
        Text(text = text, style = fittedStyle(text, style, constraints.maxWidth), color = color, maxLines = 1, softWrap = false)
    }
}

/** [style], made smaller when [text] on one line is wider than [maxWidth] pixels. */
@Composable
internal fun fittedStyle(
    text: String,
    style: TextStyle,
    maxWidth: Int,
): TextStyle {
    val width = rememberTextMeasurer().measure(text, style, softWrap = false, maxLines = 1).size.width
    if (width <= maxWidth) return style
    // A hair under the exact ratio, so rounding never clips the last digit.
    // Scaled in pixels, because Android enlarges small and large text by different amounts.
    val scale = maxWidth.toFloat() / width * FIT_MARGIN
    return with(LocalDensity.current) { style.copy(fontSize = (style.fontSize.toPx() * scale).toSp()) }
}

private const val FIT_MARGIN = 0.98f

/**
 * Limits how much the system font size enlarges [content]. For short labels in a
 * fixed space only (tabs, choices), where larger text would be cut off.
 */
@Composable
fun CapFontScale(
    max: Float,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(max)),
        content = content,
    )
}
