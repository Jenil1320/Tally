package com.tally.ui.screens.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.domain.insight.total
import com.tally.ui.components.DonutSlice
import com.tally.ui.components.TCard
import com.tally.ui.components.TCategoryTile
import com.tally.ui.components.TChoiceBar
import com.tally.ui.components.TDonut
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TNum
import com.tally.ui.components.TNumSize
import com.tally.ui.components.TRow
import com.tally.ui.components.TScreen
import com.tally.ui.components.TScreenTitle
import com.tally.ui.components.TText
import com.tally.ui.components.TTile
import com.tally.ui.model.icon
import com.tally.ui.model.label
import com.tally.ui.model.tone
import com.tally.ui.theme.TallyTheme
import com.tally.ui.theme.Tone
import kotlinx.coroutines.flow.map

/** Report: one month as a ring and a list, by category or by account. */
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
        onShowBy = viewModel::showBy,
        modifier = modifier,
    )
}

@Composable
internal fun ReportContent(
    state: ReportUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onShowBy: (ReportBy) -> Unit,
    modifier: Modifier = Modifier,
) {
    TScreen(modifier = modifier) {
        if (!state.loaded) return@TScreen
        TScreenTitle(
            title = state.month,
            centred = true,
            leading = { TIconButton(icon = TIcons.Back, contentDescription = "Go to ${state.previousMonth}", onClick = onPrevious) },
        ) {
            TIconButton(
                icon = TIcons.Forward,
                contentDescription = "Go to ${state.nextMonth}",
                onClick = onNext,
                enabled = state.canGoForward,
            )
        }
        TChoiceBar(
            options = ReportBy.entries.map { it.label },
            selectedIndex = state.by.ordinal,
            onSelect = { onShowBy(ReportBy.entries[it]) },
        )
        Ring(state = state)
        if (state.rows.isNotEmpty()) {
            TCard { state.rows.forEach { ReportLine(it) } }
        }
    }
}

@Composable
private fun Ring(state: ReportUiState) {
    val colors = TallyTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.block),
    ) {
        TDonut(slices = state.rows.map { DonutSlice(it.mark.tone().ink, it.fraction) }) {
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TText(text = "Spent", style = TallyTheme.typography.support, color = colors.mid)
                TNum(amount = state.total, size = TNumSize.Title)
            }
        }
        state.sentence?.let { TText(text = it, color = colors.mid, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun ReportLine(row: ReportRow) {
    val over = row.overNote != null
    TRow(
        title = row.name,
        note = row.overNote ?: row.note,
        noteColor = if (over) TallyTheme.colors.bad else TallyTheme.colors.mid,
        secondNote = row.note.takeIf { over },
        tile = {
            when (val mark = row.mark) {
                is ReportMark.OfCategory -> TCategoryTile(mark.colorIndex)
                is ReportMark.OfSource -> TTile(icon = mark.source.icon, tone = mark.tone())
            }
        },
    ) { TNum(amount = row.total) }
}

@Composable
private fun ReportMark.tone(): Tone {
    val colors = TallyTheme.colors
    return when (this) {
        is ReportMark.OfCategory -> colorIndex?.let(colors::category) ?: Tone(ink = colors.mid, tile = colors.line)
        is ReportMark.OfSource -> source.tone(colors)
    }
}
