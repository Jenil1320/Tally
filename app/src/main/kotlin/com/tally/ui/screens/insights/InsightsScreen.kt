package com.tally.ui.screens.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.domain.insight.Period
import com.tally.domain.insight.PeriodUnit
import com.tally.ui.components.TChoiceBar
import com.tally.ui.components.THero
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TScreen
import com.tally.ui.components.TScreenTitle
import com.tally.ui.components.TText
import com.tally.ui.theme.TallyTheme

private val CALENDAR_UNITS = PeriodUnit.entries - PeriodUnit.Custom

/** What the Insights screen can ask for, so [InsightsContent] can be drawn without a ViewModel. */
internal data class InsightsActions(
    val onPrevious: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onUnit: (PeriodUnit) -> Unit = {},
    val onPeriod: (Period) -> Unit = {},
    val onFilter: (SpendFilter) -> Unit = {},
    val onShowBy: (SpendBy) -> Unit = {},
    val onTransactionClick: (String) -> Unit = {},
    val onCustom: () -> Unit = {},
)

/** Insights: one period, with charts that answer to touch. */
@Composable
fun InsightsScreen(
    onTransactionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InsightsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    var choosingDates by rememberSaveable { mutableStateOf(false) }
    InsightsContent(
        state = state,
        actions =
            InsightsActions(
                onPrevious = viewModel::previous,
                onNext = viewModel::next,
                onUnit = viewModel::showUnit,
                onPeriod = viewModel::showPeriod,
                onFilter = viewModel::showOnly,
                onShowBy = viewModel::showBy,
                onTransactionClick = onTransactionClick,
                onCustom = { choosingDates = true },
            ),
        modifier = modifier,
    )
    val period = state.period
    val today = state.today
    if (choosingDates && period != null && today != null) {
        DatesDialog(period = period, today = today, onPick = viewModel::showPeriod, onDismiss = { choosingDates = false })
    }
}

@Composable
internal fun InsightsContent(
    state: InsightsUiState,
    actions: InsightsActions,
    modifier: Modifier = Modifier,
) {
    TScreen(modifier = modifier) {
        TScreenTitle(title = "Insights") {
            CustomDatesButton(chosen = state.period?.unit == PeriodUnit.Custom, onClick = actions.onCustom)
        }
        if (!state.loaded) return@TScreen
        TChoiceBar(
            options = CALENDAR_UNITS.map { it.name },
            // None of them while the tab shows dates that the user chose.
            selectedIndex = CALENDAR_UNITS.indexOf(state.period?.unit),
            onSelect = { actions.onUnit(CALENDAR_UNITS[it]) },
        )
        PeriodBar(state = state, actions = actions)
        FilterBar(options = state.filters, onSelect = actions.onFilter)
        if (state.empty) {
            TText(
                text = state.sentence.orEmpty(),
                color = TallyTheme.colors.mid,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            return@TScreen
        }
        THero(label = "Spent", amount = state.total, sentence = state.sentence)
        state.chart?.let { SpendingOverTime(chart = it, actions = actions) }
        Facts(facts = state.facts)
        WhereItWent(state = state, actions = actions)
        if (state.changes.isNotEmpty()) WhatChanged(changes = state.changes)
        LargestPayments(largest = state.largest, onClick = actions.onTransactionClick)
        if (state.times.isNotEmpty()) TimesOfDay(times = state.times)
    }
}

/** The name of the period, with an arrow on each side of it. */
@Composable
private fun PeriodBar(
    state: InsightsUiState,
    actions: InsightsActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap),
    ) {
        TIconButton(
            icon = TIcons.Back,
            contentDescription = "Go to ${state.previousTitle}",
            onClick = actions.onPrevious,
            enabled = state.canGoBack,
        )
        TText(
            text = state.title,
            style = TallyTheme.typography.group,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        TIconButton(
            icon = TIcons.Forward,
            contentDescription = "Go to ${state.nextTitle}",
            onClick = actions.onNext,
            enabled = state.canGoForward,
        )
    }
}
