package com.tally.ui.screens.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tally.ui.components.CapFontScale
import com.tally.ui.components.TGroup
import com.tally.ui.components.TText
import com.tally.ui.model.paymentCount
import com.tally.ui.theme.TallyColors
import com.tally.ui.theme.TallyTheme

private val DAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
private val CELL = RoundedCornerShape(8.dp)

/** Which days and times the Google Pay payments fall on. Darker (lighter in the dark theme) is more. */
@Composable
internal fun TimesOfDay(times: List<List<Int>>) {
    val most = times.maxOf { it.max() }
    val top = times.indexOfFirst { most in it }
    var picked by remember(times) { mutableStateOf(top to times[top].indexOf(most)) }
    val (day, part) = picked
    TGroup(title = "When you use Google Pay") {
        Column(
            modifier = Modifier.padding(horizontal = TallyTheme.spacing.inner, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.block),
        ) {
            Column {
                TText(text = paymentCount(times[day][part]), style = TallyTheme.typography.title)
                TText(text = "${DAYS[day]} ${DayPart.entries[part].label.lowercase()}", color = TallyTheme.colors.mid)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HeatLine(label = "") { index -> HeatHeader(DayPart.entries[index].label) }
                times.forEachIndexed { row, counts ->
                    HeatLine(label = DAYS[row].take(3)) { index ->
                        HeatCell(
                            color = TallyTheme.colors.heatFor(counts[index], most),
                            selected = picked == row to index,
                            description = "${DAYS[row]} ${DayPart.entries[index].label.lowercase()}, ${paymentCount(counts[index])}",
                            onClick = { picked = row to index },
                        )
                    }
                }
            }
            HeatLegend()
        }
    }
}

/** The step of the ramp for [count]. No payment has the colour of an empty track. */
internal fun TallyColors.heatFor(
    count: Int,
    most: Int,
): Color = if (count == 0) line else heat[(count * heat.size - 1) / most]

@Composable
private fun HeatLine(
    label: String,
    cell: @Composable (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        CapFontScale(max = 1.3f) {
            TText(
                text = label,
                style = TallyTheme.typography.support,
                color = TallyTheme.colors.mid,
                maxLines = 1,
                modifier = Modifier.weight(0.7f).clearAndSetSemantics {},
            )
        }
        DayPart.entries.indices.forEach { index -> Box(modifier = Modifier.weight(1f)) { cell(index) } }
    }
}

@Composable
private fun HeatHeader(text: String) {
    CapFontScale(max = 1f) {
        TText(
            text = text,
            style = TallyTheme.typography.support,
            color = TallyTheme.colors.mid,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        )
    }
}

@Composable
private fun HeatCell(
    color: Color,
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(TallyTheme.spacing.minTouchTarget)
                .clip(CELL)
                .background(color)
                .then(if (selected) Modifier.border(2.dp, TallyTheme.colors.ink, CELL) else Modifier)
                .selectable(selected = selected, onClick = onClick)
                .semantics { contentDescription = description },
    )
}

@Composable
private fun HeatLegend() {
    val colors = TallyTheme.colors
    Row(
        modifier = Modifier.clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TText(text = "None", style = TallyTheme.typography.support, color = colors.mid, modifier = Modifier.padding(end = 4.dp))
        (listOf(colors.line) + colors.heat).forEach { Box(modifier = Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(it)) }
        TText(text = "Most", style = TallyTheme.typography.support, color = colors.mid, modifier = Modifier.padding(start = 4.dp))
    }
}
