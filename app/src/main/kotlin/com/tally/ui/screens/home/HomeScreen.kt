package com.tally.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.ui.components.TFigure
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TScreenHeader
import com.tally.ui.components.TSectionHeader
import com.tally.ui.components.TTextAction
import com.tally.ui.components.TTransactionRow
import com.tally.ui.theme.TallyTheme

/**
 * Home: what this month has cost so far, one sentence that puts it in context,
 * and the latest payments. Settings opens from here. Adding lives on Activity.
 */
@Composable
fun HomeScreen(
    onTransactionClick: (String) -> Unit,
    onOpenActivity: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    HomeContent(
        state = state,
        onTransactionClick = onTransactionClick,
        onOpenActivity = onOpenActivity,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    )
}

@Composable
internal fun HomeContent(
    state: HomeUiState,
    onTransactionClick: (String) -> Unit,
    onOpenActivity: () -> Unit,
    onOpenSettings: () -> Unit,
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
        TScreenHeader(title = state.monthName) {
            TIconButton(icon = TIcons.Settings, contentDescription = "Settings", onClick = onOpenSettings)
        }
        if (state.loaded) {
            TFigure(amount = state.monthTotal, sentence = state.sentence)
            if (state.recent.isNotEmpty()) {
                Column {
                    TSectionHeader(title = "Latest", modifier = Modifier.padding(bottom = 2.dp)) {
                        TTextAction(text = "See all", onClick = onOpenActivity)
                    }
                    state.recent.forEach { item ->
                        TTransactionRow(item = item, onClick = { onTransactionClick(item.id) })
                    }
                }
            }
        }
    }
}
