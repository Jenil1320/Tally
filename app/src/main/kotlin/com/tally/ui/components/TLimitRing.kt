package com.tally.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyMotion
import com.tally.ui.theme.TallyTheme

/**
 * How much of a limit is used: an arc that grows with [fraction], around the
 * category's icon. When the limit is passed, the whole ring is red. Decorative:
 * the text beside it says the same.
 */
@Composable
fun TLimitRing(
    fraction: Float,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val colors = TallyTheme.colors
    val over = fraction > 1f
    val shown by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = TallyMotion.standard(),
        label = "limit",
    )
    Box(modifier = modifier.size(72.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 6.dp.toPx()
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(colors.line, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
            if (shown > 0f) {
                val color = if (over) colors.bad else colors.gauge
                drawArc(color, -90f, 360f * shown, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (over) colors.bad else colors.ink,
            modifier = Modifier.size(26.dp),
        )
    }
}
