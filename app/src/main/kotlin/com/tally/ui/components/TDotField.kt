package com.tally.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp

private val DOT = 14.dp
private val GAP = 8.dp

/**
 * One dot for each payment, in rows from the left. The size of the field is the
 * number of payments, so the user sees "many" or "few" before reading a figure.
 * TalkBack reads [description] instead of the dots.
 */
@Composable
fun TDotField(
    dots: List<Color>,
    description: String,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
        val columns = ((maxWidth + GAP) / (DOT + GAP)).toInt().coerceAtLeast(1)
        val rows = (dots.size + columns - 1) / columns
        if (rows == 0) return@BoxWithConstraints
        Canvas(modifier = Modifier.fillMaxWidth().height(DOT * rows + GAP * (rows - 1))) {
            val radius = DOT.toPx() / 2
            // Spread the columns so the last dot meets the right margin.
            val stepX = if (columns > 1) (size.width - 2 * radius) / (columns - 1) else 0f
            val stepY = (DOT + GAP).toPx()
            dots.forEachIndexed { index, color ->
                drawCircle(color, radius, Offset(radius + stepX * (index % columns), radius + stepY * (index / columns)))
            }
        }
    }
}
