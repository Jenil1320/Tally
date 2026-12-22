package com.tally.ui.screens.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.ui.components.TDotField
import com.tally.ui.components.TFigure
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TNum
import com.tally.ui.components.TRow
import com.tally.ui.components.TScreenHeader
import com.tally.ui.components.TText
import com.tally.ui.components.categoryColor
import com.tally.ui.model.paymentCount
import com.tally.ui.theme.TallyTheme

/**
 * Report: one month, with one dot for each payment. Tapping a category keeps only
 * its dots lit and turns the main figure into that category's total.
 */
@Composable
fun ReportScreen(
    modifier: Modifier = Modifier,
    viewModel: ReportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    ReportContent(
        state = state,
        onPrevious = viewModel::previousMonth,
        onNext = viewModel::nextMonth,
        onPick = viewModel::togglePick,
        modifier = modifier,
    )
}

@Composable
internal fun ReportContent(
    state: ReportUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPick: (CategoryPick) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(TallyTheme.colors.bg0)
                .verticalScroll(rememberScrollState())
                .padding(vertical = TallyTheme.spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.group),
    ) {
        if (!state.loaded) return@Column
        TScreenHeader(title = state.title) {
            TIconButton(icon = TIcons.Back, contentDescription = "${state.previousMonth} report", onClick = onPrevious)
            TIconButton(
                icon = TIcons.Forward,
                contentDescription = "${state.nextMonth} report",
                onClick = onNext,
                enabled = state.canGoForward,
            )
        }
        TFigure(amount = state.total, sentence = state.sentence)
        if (state.groups.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(horizontal = TallyTheme.spacing.screenPadding),
                verticalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                state.groups.forEach { PaymentGroup(it) }
            }
            Column {
                state.categories.forEach { CategoryRow(it, onClick = { onPick(it.pick) }) }
            }
        }
    }
}

@Composable
private fun PaymentGroup(group: ReportGroup) {
    val colors = TallyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TText(text = group.name, style = TallyTheme.typography.bodyStrong, modifier = Modifier.alignByBaseline())
            TText(
                text = paymentCount(group.count),
                style = TallyTheme.typography.caption,
                color = colors.textLo,
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
            TNum(amount = group.total, modifier = Modifier.alignByBaseline())
        }
        TDotField(
            dots = group.dots.map { if (it.lit) categoryColor(it.colorIndex) else colors.bg3 },
            description = "${group.name}, ${paymentCount(group.count)}",
        )
    }
}

@Composable
private fun CategoryRow(
    category: ReportCategory,
    onClick: () -> Unit,
) {
    val colors = TallyTheme.colors
    TRow(
        title = category.name,
        subtitle = category.limitNote,
        subtitleColor = if (category.overLimit) colors.warning else colors.textLo,
        dot = categoryColor(category.colorIndex),
        selected = category.selected,
        onClick = onClick,
        onClickLabel = if (category.selected) "Show all categories" else "Show only ${category.name}",
        modifier = Modifier.semantics { selected = category.selected },
    ) {
        TNum(amount = category.total)
    }
}
