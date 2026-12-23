package com.tally.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.tally.core.money.MoneyFormat
import com.tally.core.money.Pence
import com.tally.ui.theme.TallyTheme

/** A line on a chart. It can be shorter than the axis, when the period still runs. */
data class ChartLine(
    val points: List<Pence>,
    val color: Color,
)

/**
 * Columns over time. A tap or a sideways drag picks a column, and the others fade.
 * [description] is what TalkBack reads, so it must say what the chart shows.
 */
@Composable
fun TColumnChart(
    values: List<Pence>,
    axis: List<String?>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    color: Color,
    description: String,
    modifier: Modifier = Modifier,
) {
    ChartFrame(axis, values.maxOfOrNull { it.value } ?: 0, onSelect, description, modifier) { plot, top ->
        val slot = plot.width / values.size
        // A gap of 2 dp at least, and never a column thicker than 24 dp.
        val width = (slot * 0.72f).coerceAtMost(slot - 2.dp.toPx()).coerceIn(1f, 24.dp.toPx())
        values.forEachIndexed { index, value ->
            if (value.value <= 0) return@forEachIndexed
            val height = (plot.height * value.value / top).coerceAtLeast(2.dp.toPx())
            val left = plot.left + slot * index + (slot - width) / 2
            val corner = CornerRadius(minOf(4.dp.toPx(), width / 2, height))
            val column =
                Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = Rect(left, plot.bottom - height, left + width, plot.bottom),
                            topLeft = corner,
                            topRight = corner,
                        ),
                    )
                }
            drawPath(column, color, alpha = if (selected == null || selected == index) 1f else FADED)
        }
    }
}

/** Lines over time. A tap or a sideways drag moves the marker to the nearest point. The first line is on top. */
@Composable
fun TLineChart(
    lines: List<ChartLine>,
    axis: List<String?>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    val surface = TallyTheme.colors.card
    val marker = TallyTheme.colors.mid
    ChartFrame(axis, lines.maxOf { line -> line.points.maxOfOrNull { it.value } ?: 0 }, onSelect, description, modifier) { plot, top ->
        val slot = plot.width / axis.size

        fun at(
            line: ChartLine,
            index: Int,
        ) = Offset(plot.left + slot * (index + 0.5f), plot.bottom - plot.height * line.points[index].value / top)
        if (selected != null) {
            val x = plot.left + slot * (selected + 0.5f)
            drawLine(marker, Offset(x, plot.top), Offset(x, plot.bottom), 1.dp.toPx())
        }
        lines.asReversed().forEach { line ->
            if (line.points.isEmpty()) return@forEach
            val path =
                Path().apply {
                    line.points.indices.forEach { index ->
                        val point = at(line, index)
                        if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
                    }
                }
            drawPath(path, line.color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val dot = at(line, (selected ?: line.points.lastIndex).coerceAtMost(line.points.lastIndex))
            drawCircle(surface, 6.dp.toPx(), dot)
            drawCircle(line.color, 4.dp.toPx(), dot)
        }
    }
}

private const val FADED = 0.35f
private val PLOT_HEIGHT = 168.dp

/**
 * What every chart shares: the grid, the amounts on the left, the labels below and the
 * touch. [draw] gets the plot area and the amount at its top.
 */
@Composable
private fun ChartFrame(
    axis: List<String?>,
    max: Long,
    onSelect: (Int) -> Unit,
    description: String,
    modifier: Modifier,
    draw: DrawScope.(plot: Rect, top: Long) -> Unit,
) {
    val colors = TallyTheme.colors
    val measurer = rememberTextMeasurer()
    val style = TallyTheme.typography.support.copy(color = colors.mid)
    val ticks = axisTicks(max)
    val labels = ticks.map { measurer.measure(MoneyFormat.format(Pence(it)).removeSuffix(".00"), style, maxLines = 1) }
    val density = LocalDensity.current
    val gutter = with(density) { labels.maxOf { it.size.width } + 8.dp.toPx() }
    val lineHeight = labels.first().size.height
    val select by rememberUpdatedState(onSelect)

    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height(PLOT_HEIGHT + with(density) { (lineHeight * 2).toDp() })
                .semantics { contentDescription = description }
                .pointerInput(axis.size, gutter) {
                    detectTapGestures { select(columnAt(it.x, gutter, axis.size)) }
                }.pointerInput(axis.size, gutter) {
                    detectHorizontalDragGestures(
                        onDragStart = { select(columnAt(it.x, gutter, axis.size)) },
                    ) { change, _ -> select(columnAt(change.position.x, gutter, axis.size)) }
                },
    ) {
        // Half a line above for the top amount, one and a half below for the labels.
        val plot = Rect(gutter, lineHeight / 2f, size.width, size.height - lineHeight * 1.5f)
        val top = ticks.last()
        ticks.zip(labels).forEach { (tick, label) ->
            val y = plot.bottom - plot.height * tick / top
            drawLine(colors.line, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx())
            drawText(label, topLeft = Offset(gutter - 8.dp.toPx() - label.size.width, y - label.size.height / 2f))
        }
        draw(plot, top)
        drawAxis(axis, plot, measurer, style)
    }
}

/** The column under a touch at [x]. The whole height of the chart counts, not only the mark. */
private fun PointerInputScope.columnAt(
    x: Float,
    gutter: Float,
    count: Int,
): Int = ((x - gutter) / (size.width - gutter) * count).toInt().coerceIn(0, count - 1)

private fun DrawScope.drawAxis(
    axis: List<String?>,
    plot: Rect,
    measurer: TextMeasurer,
    style: TextStyle,
) {
    val slot = plot.width / axis.size
    var free = plot.left - 1
    axis.forEachIndexed { index, text ->
        if (text == null) return@forEachIndexed
        val label = measurer.measure(text, style, maxLines = 1)
        val centred = plot.left + slot * (index + 0.5f) - label.size.width / 2f
        val left = centred.coerceIn(plot.left, maxOf(plot.left, size.width - label.size.width))
        // With very large text, a label that would touch the one before it is left out.
        if (left < free) return@forEachIndexed
        drawText(label, topLeft = Offset(left, size.height - label.size.height))
        free = left + label.size.width + 4.dp.toPx()
    }
}

/** Clean amounts for the axis, in pence: zero, then two to four equal steps that reach [max]. */
internal fun axisTicks(max: Long): List<Long> {
    val target = maxOf(max, 100)
    var unit = 100L
    while (true) {
        for (step in listOf(unit, unit * 2, unit * 5)) {
            val count = (target + step - 1) / step
            if (count <= 4) return (0..maxOf(count, 1)).map { it * step }
        }
        unit *= 10
    }
}

/** A bar that shows a share of a whole, on a pale track. The text beside it says the same. */
@Composable
fun TShareBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val track = TallyTheme.colors.line
    Canvas(modifier = modifier.fillMaxWidth().height(6.dp)) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = round)
        val width = (size.width * fraction.coerceIn(0f, 1f)).coerceAtLeast(size.height)
        drawRoundRect(color, size = Size(width, size.height), cornerRadius = round)
    }
}

/** A bar that goes right for more and left for less, from a line in the middle. [fraction] is from -1 to 1. */
@Composable
fun TChangeBar(
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    val colors = TallyTheme.colors
    Canvas(modifier = modifier.fillMaxWidth().height(14.dp)) {
        val middle = size.width / 2
        val length = (middle * fraction).let { if (it >= 0) it.coerceAtLeast(2.dp.toPx()) else it.coerceAtMost(-2.dp.toPx()) }
        val bar = Rect(minOf(middle, middle + length), 3.dp.toPx(), maxOf(middle, middle + length), size.height - 3.dp.toPx())
        val round = CornerRadius(minOf(4.dp.toPx(), bar.width))
        val path =
            Path().apply {
                addRoundRect(
                    if (fraction >= 0) {
                        RoundRect(bar, topRight = round, bottomRight = round)
                    } else {
                        RoundRect(bar, topLeft = round, bottomLeft = round)
                    },
                )
            }
        drawPath(path, if (fraction >= 0) colors.chartUp else colors.chart)
        drawLine(colors.mid, Offset(middle, 0f), Offset(middle, size.height), 1.dp.toPx())
    }
}

/** The colour of a chart's line beside its name, in a legend. */
@Composable
fun TLegendKey(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(width = 16.dp, height = 4.dp).clip(CircleShape).background(color))
}
