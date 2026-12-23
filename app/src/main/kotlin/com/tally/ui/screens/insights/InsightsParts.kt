package com.tally.ui.screens.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tally.core.money.Pence
import com.tally.ui.components.ChartLine
import com.tally.ui.components.TCard
import com.tally.ui.components.TCategoryTile
import com.tally.ui.components.TChangeBar
import com.tally.ui.components.TChoiceBar
import com.tally.ui.components.TColumnChart
import com.tally.ui.components.TGroup
import com.tally.ui.components.TGroupTitle
import com.tally.ui.components.TIcon
import com.tally.ui.components.TIcons
import com.tally.ui.components.TLegendKey
import com.tally.ui.components.TLineChart
import com.tally.ui.components.TNum
import com.tally.ui.components.TNumSize
import com.tally.ui.components.TRow
import com.tally.ui.components.TShareBar
import com.tally.ui.components.TSheet
import com.tally.ui.components.TText
import com.tally.ui.components.TTextAction
import com.tally.ui.components.TTile
import com.tally.ui.components.TTransactionRow
import com.tally.ui.model.icon
import com.tally.ui.model.inWords
import com.tally.ui.model.paymentCount
import com.tally.ui.model.tone
import com.tally.ui.theme.TallyTheme
import kotlin.math.absoluteValue

/**
 * Narrows the whole tab to some of the payments. A category joins the ones already
 * chosen, and shows a tick. The row scrolls sideways when there are many.
 */
@Composable
internal fun FilterBar(
    options: List<FilterOption>,
    onSelect: (SpendFilter) -> Unit,
) {
    if (options.size < 2) return
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            Pill(
                text = option.label,
                chosen = option.chosen,
                icon = TIcons.Check.takeIf { option.joins && option.chosen },
                modifier =
                    if (option.joins) {
                        Modifier.toggleable(value = option.chosen, role = Role.Checkbox) { onSelect(option.tap) }
                    } else {
                        Modifier.selectable(selected = option.chosen, role = Role.RadioButton) { onSelect(option.tap) }
                    },
            )
        }
    }
}

/** Opens the calendar. It is filled while the tab shows dates that the user chose. */
@Composable
internal fun CustomDatesButton(
    chosen: Boolean,
    onClick: () -> Unit,
) = Pill(
    text = "Custom",
    chosen = chosen,
    icon = TIcons.Calendar,
    modifier =
        Modifier
            .clickable(role = Role.Button, onClickLabel = "Choose the first and last day", onClick = onClick)
            .semantics { selected = chosen },
)

/** [modifier] says what a tap does. It comes after the clip, so the ripple keeps the round shape. */
@Composable
private fun Pill(
    text: String,
    chosen: Boolean,
    icon: ImageVector?,
    modifier: Modifier,
) {
    val colors = TallyTheme.colors
    val ink = if (chosen) colors.onGauge else colors.ink
    Row(
        modifier =
            Modifier
                .clip(CircleShape)
                .background(if (chosen) colors.gauge else colors.card)
                .then(modifier)
                .heightIn(min = TallyTheme.spacing.minTouchTarget)
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) TIcon(icon = icon, tint = ink, size = 18.dp)
        TText(text = text, style = TallyTheme.typography.row, color = ink, maxLines = 1)
    }
}

private enum class ChartKind(val label: String) { Each("Amounts"), Running("Running total") }

/** The spending as columns, or as a total that grows beside the period before. */
@Composable
internal fun SpendingOverTime(
    chart: SpendChart,
    actions: InsightsActions,
) {
    var kind by remember { mutableStateOf(ChartKind.Each) }
    var selected by remember(chart) { mutableStateOf<Int?>(null) }
    var showNumbers by remember { mutableStateOf(false) }
    Column {
        TGroupTitle(title = "Spending over time") {
            TTextAction(text = "Numbers", onClickLabel = "Show the numbers as a list", onClick = { showNumbers = true })
        }
        TCard {
            Column(
                modifier = Modifier.padding(horizontal = TallyTheme.spacing.inner, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.block),
            ) {
                TChoiceBar(
                    options = ChartKind.entries.map { it.label },
                    selectedIndex = kind.ordinal,
                    onSelect = { kind = ChartKind.entries[it] },
                )
                when (kind) {
                    ChartKind.Each -> AmountsChart(chart, selected) { selected = it }
                    ChartKind.Running -> RunningChart(chart, selected) { selected = it }
                }
            }
            val part = selected?.takeIf { kind == ChartKind.Each }?.let { chart.parts[it] }
            part?.payments?.forEach { TTransactionRow(item = it, onClick = { actions.onTransactionClick(it.id) }) }
            part?.opens?.takeIf { part.count > 0 }?.let {
                TRow(
                    title = "Open ${part.label}",
                    chevron = true,
                    onClick = { actions.onPeriod(it) },
                )
            }
        }
    }
    if (showNumbers) {
        TSheet(title = "Spending over time", onDismiss = { showNumbers = false }) { NumbersList(chart) }
    }
}

@Composable
private fun AmountsChart(
    chart: SpendChart,
    selected: Int?,
    onSelect: (Int) -> Unit,
) {
    val highest = chart.parts.maxBy { it.total.value }
    // With nothing picked, the words name the highest column, because that is what the eye goes to.
    val shown = selected?.let { chart.parts[it] } ?: highest
    Readout(
        amount = shown.total,
        text = if (selected == null) "Highest: ${shown.label}" else "${shown.label}, ${paymentCount(shown.count)}",
    )
    TColumnChart(
        values = chart.parts.map { it.total },
        axis = chart.parts.map { it.axis },
        selected = selected,
        onSelect = onSelect,
        color = TallyTheme.colors.chart,
        description = "Column chart. The highest is ${highest.total.inWords()}, ${highest.label}. Use Numbers for the full list.",
    )
}

@Composable
internal fun RunningChart(
    chart: SpendChart,
    selected: Int?,
    onSelect: (Int) -> Unit,
) {
    val now = chart.parts.filterNot { it.ahead }.map { it.total }.runningTotals()
    val earlier = chart.earlier.runningTotals()
    // Months differ in length, so the axis is as long as the longer of the two.
    val axis = List(maxOf(chart.parts.size, earlier.size)) { chart.parts.getOrNull(it)?.axis }
    val at = selected ?: now.lastIndex
    val hasEarlier = earlier.isNotEmpty() && earlier.last().value > 0
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        TText(text = "By ${chart.parts[at.coerceAtMost(chart.parts.lastIndex)].label}", style = TallyTheme.typography.row)
        LegendRow(color = TallyTheme.colors.chart, name = "This period", amount = now.getOrNull(at))
        if (hasEarlier) {
            LegendRow(
                color = TallyTheme.colors.chartEarlier,
                name = chart.earlierLabel,
                amount = earlier[at.coerceAtMost(earlier.lastIndex)],
            )
        }
    }
    TLineChart(
        lines =
            listOfNotNull(
                ChartLine(now, TallyTheme.colors.chart),
                ChartLine(earlier, TallyTheme.colors.chartEarlier).takeIf { hasEarlier },
            ),
        axis = axis,
        selected = at,
        onSelect = onSelect,
        description = "Line chart of the running total beside ${chart.earlierLabel}. Use Numbers for the full list.",
    )
}

private fun List<Pence>.runningTotals(): List<Pence> = runningFold(Pence.ZERO) { sum, next -> sum + next }.drop(1)

/** The amount under the finger, then what it is. */
@Composable
private fun Readout(
    amount: Pence,
    text: String,
) {
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        TNum(amount = amount, size = TNumSize.Title)
        TText(text = text, color = TallyTheme.colors.mid)
    }
}

@Composable
private fun LegendRow(
    color: Color,
    name: String,
    amount: Pence?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TLegendKey(color = color)
        TText(text = name, color = TallyTheme.colors.mid, modifier = Modifier.weight(1f))
        if (amount != null) TNum(amount = amount) else TText(text = "Still to come", color = TallyTheme.colors.mid)
    }
}

/** The same figures as the chart, for a reader who wants a list or cannot use the chart. */
@Composable
internal fun NumbersList(chart: SpendChart) {
    TCard {
        chart.parts.filterNot { it.ahead }.forEach { part ->
            TRow(title = part.label, note = paymentCount(part.count)) { TNum(amount = part.total) }
        }
    }
}

/** Four plain figures, two in a line. */
@Composable
internal fun Facts(facts: List<Fact>) {
    Column(verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap)) {
        facts.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap)) {
                pair.forEach { fact ->
                    Column(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(TallyTheme.shapes.card)
                                .background(TallyTheme.colors.card)
                                .padding(TallyTheme.spacing.inner)
                                .semantics(mergeDescendants = true) {},
                    ) {
                        TText(text = fact.value, style = TallyTheme.typography.title, maxLines = 1)
                        TText(text = fact.label, style = TallyTheme.typography.support, color = TallyTheme.colors.mid)
                    }
                }
            }
        }
    }
}

private const val ROWS_AT_FIRST = 6

/** The total divided by category, shop or account. A tap on a category narrows the whole tab to it. */
@Composable
internal fun WhereItWent(
    state: InsightsUiState,
    actions: InsightsActions,
) {
    var all by remember(state.by, state.title, state.filter) { mutableStateOf(false) }
    Column {
        TGroupTitle(title = "Where it went")
        TChoiceBar(
            options = SpendBy.entries.map { it.label },
            selectedIndex = state.by.ordinal,
            onSelect = { actions.onShowBy(SpendBy.entries[it]) },
            modifier = Modifier.padding(bottom = TallyTheme.spacing.gap),
        )
        TCard {
            val shown = if (all || state.rows.size <= ROWS_AT_FIRST + 1) state.rows else state.rows.take(ROWS_AT_FIRST)
            shown.forEach { row ->
                val narrows = row.filter != null && state.rows.size > 1
                SpendLine(row = row, onClick = if (narrows) ({ actions.onFilter(checkNotNull(row.filter)) }) else null)
            }
            if (shown.size < state.rows.size) TRow(title = "Show all ${state.rows.size}", chevron = true, onClick = { all = true })
        }
    }
}

@Composable
private fun SpendLine(
    row: SpendRow,
    onClick: (() -> Unit)?,
) {
    val colors = TallyTheme.colors
    val press =
        if (onClick != null) {
            Modifier.clickable(role = Role.Button, onClickLabel = "Show only ${row.name}", onClick = onClick)
        } else {
            Modifier.semantics(mergeDescendants = true) {}
        }
    Column(modifier = Modifier.fillMaxWidth().then(press)) {
        TRow(
            title = row.name,
            note = row.overNote ?: row.note,
            noteColor = if (row.overNote != null) colors.bad else colors.mid,
            tile = {
                when (val mark = row.mark) {
                    is SpendMark.OfCategory -> TCategoryTile(mark.colorIndex)
                    is SpendMark.OfSource -> TTile(icon = mark.source.icon, tone = mark.source.tone(colors))
                }
            },
            chevron = onClick != null,
        ) { TNum(amount = row.total) }
        TShareBar(
            fraction = row.fraction,
            color = colors.chart,
            modifier = Modifier.padding(horizontal = TallyTheme.spacing.inner).padding(bottom = 10.dp),
        )
    }
}

/** The categories that moved the most, as bars left (less) and right (more) of a middle line. */
@Composable
internal fun WhatChanged(changes: List<ChangeRow>) {
    val largest = changes.maxOf { it.change.value.absoluteValue }.toFloat()
    TGroup(title = "What changed") {
        changes.forEach { row ->
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                TRow(title = row.name, tile = { TCategoryTile(row.colorIndex) }) {
                    TText(
                        text = if (row.change.isNegative) "${(-row.change).inWords()} less" else "${row.change.inWords()} more",
                        style = TallyTheme.typography.row,
                        maxLines = 1,
                    )
                }
                TChangeBar(
                    fraction = row.change.value / largest,
                    modifier = Modifier.padding(horizontal = TallyTheme.spacing.inner).padding(bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
internal fun LargestPayments(
    largest: List<LargestRow>,
    onClick: (String) -> Unit,
) {
    TGroup(title = "Largest payments") {
        largest.forEach { row ->
            TRow(
                title = row.payment.merchant,
                note = row.date,
                tile = { TCategoryTile(row.payment.colorIndex) },
                onClick = { onClick(row.payment.id) },
                onClickLabel = "Open this payment",
            ) { TNum(amount = row.payment.amount) }
        }
    }
}
