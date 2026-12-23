package com.tally.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme

/** One part of a [TDonut]. */
data class DonutSlice(
    val color: Color,
    val fraction: Float,
)

private const val GAP_DEGREES = 2.3f

/** The smallest arc that is still easy to see. */
private const val MIN_DEGREES = 3f

/**
 * A ring that shows how a total divides, with [centre] in the middle. Decorative:
 * the list under it has every figure, so TalkBack reads that instead.
 */
@Composable
fun TDonut(
    slices: List<DonutSlice>,
    modifier: Modifier = Modifier,
    centre: @Composable () -> Unit,
) {
    val track = TallyTheme.colors.line
    val sweeps = remember(slices) { donutSweeps(slices.map { it.fraction }) }
    Box(modifier = modifier.size(208.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = 24.dp.toPx()
            val topLeft = Offset(width / 2, width / 2)
            val arc = Size(size.width - width, size.height - width)
            if (slices.isEmpty()) drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(width))
            var start = -90f + if (slices.size > 1) GAP_DEGREES / 2 else 0f
            slices.zip(sweeps).forEach { (slice, sweep) ->
                drawArc(slice.color, start, sweep, false, topLeft, arc, style = Stroke(width))
                start += sweep + GAP_DEGREES
            }
        }
        Box(modifier = Modifier.width(136.dp), contentAlignment = Alignment.Center) { centre() }
    }
}

/**
 * The degrees each slice covers. There is a gap after every slice, and a very small
 * slice gets [MIN_DEGREES], taken from the others in proportion to their size.
 */
internal fun donutSweeps(fractions: List<Float>): List<Float> {
    if (fractions.size <= 1) return fractions.map { 360f }
    val free = 360f - fractions.size * (GAP_DEGREES + MIN_DEGREES)
    val sum = fractions.sum().takeIf { it > 0f } ?: return fractions.map { MIN_DEGREES + free / fractions.size }
    return fractions.map { MIN_DEGREES + free * it / sum }
}
