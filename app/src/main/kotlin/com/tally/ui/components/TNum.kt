package com.tally.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.tally.core.money.MoneyFormat
import com.tally.core.money.Pence
import com.tally.ui.theme.LocalReduceMotion
import com.tally.ui.theme.TallyMotion
import com.tally.ui.theme.TallyTheme

/** Size variants for [TNum], mapped to the type scale. */
enum class TNumSize { Large, Title, Row, Support }

/**
 * The money atom: the only way to put a GBP amount that stands on its own on
 * screen. Negative amounts always carry a leading `-`.
 *
 * [TNumSize.Large] and [TNumSize.Title] shrink to fit their width. Set [animate]
 * to count from the old value to the new one when the amount changes
 * ([TallyMotion.COUNT_UP_MS]). The first value shown never animates.
 */
@Composable
fun TNum(
    amount: Pence,
    modifier: Modifier = Modifier,
    size: TNumSize = TNumSize.Row,
    color: Color = TallyTheme.colors.ink,
    animate: Boolean = false,
) {
    val text = MoneyFormat.format(rememberCountUp(amount, enabled = animate && !LocalReduceMotion.current))
    val typography = TallyTheme.typography
    when (size) {
        TNumSize.Large -> TFitText(text = text, style = typography.amountLarge, color = color, modifier = modifier)
        TNumSize.Title -> TFitText(text = text, style = typography.title, color = color, modifier = modifier)
        TNumSize.Row -> TText(text = text, style = typography.row, color = color, maxLines = 1, modifier = modifier)
        TNumSize.Support -> TText(text = text, style = typography.support, color = color, maxLines = 1, modifier = modifier)
    }
}

/**
 * Follows [target], moving from the value on screen to the new one in a straight
 * line over [TallyMotion.COUNT_UP_MS]. Exact at the end (integer pence).
 */
@Composable
private fun rememberCountUp(
    target: Pence,
    enabled: Boolean,
): Pence {
    var from by remember { mutableLongStateOf(target.value) }
    var to by remember { mutableLongStateOf(target.value) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target.value, enabled) {
        when {
            !enabled -> {
                from = target.value
                to = target.value
                progress.snapTo(1f)
            }
            target.value != to -> {
                from = from + ((to - from) * progress.value).toLong()
                to = target.value
                progress.snapTo(0f)
                progress.animateTo(1f, TallyMotion.countUp())
            }
        }
    }
    return if (enabled) Pence(from + ((to - from) * progress.value).toLong()) else target
}
