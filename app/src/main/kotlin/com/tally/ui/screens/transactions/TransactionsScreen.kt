package com.tally.ui.screens.transactions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.ui.components.TFab
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TNum
import com.tally.ui.components.TNumSize
import com.tally.ui.components.TScreenHeader
import com.tally.ui.components.TSectionHeader
import com.tally.ui.components.TText
import com.tally.ui.components.TTextField
import com.tally.ui.components.TTransactionRow
import com.tally.ui.theme.TallyTheme

/** What the Activity screen can ask for, so [TransactionsContent] can be drawn without a ViewModel. */
internal data class ActivityActions(
    val onTransactionClick: (String) -> Unit = {},
    val onAddClick: () -> Unit = {},
    val onQueryChange: (String?) -> Unit = {},
)

/**
 * Activity: every payment, newest first, grouped by day. This is the one screen
 * with an add button: it sits at the bottom right, above the list.
 */
@Composable
fun TransactionsScreen(
    onTransactionClick: (String) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    BackHandler(enabled = state.query != null) { viewModel.onQueryChange(null) }
    TransactionsContent(
        state = state,
        actions = ActivityActions(onTransactionClick, onAddClick, viewModel::onQueryChange),
        modifier = modifier,
    )
}

@Composable
internal fun TransactionsContent(
    state: TransactionsUiState,
    actions: ActivityActions,
    modifier: Modifier = Modifier,
) {
    val spacing = TallyTheme.spacing
    Box(modifier = modifier.fillMaxSize().background(TallyTheme.colors.bg0)) {
        Column(modifier = Modifier.fillMaxSize().padding(top = spacing.screenPadding)) {
            if (state.query == null) {
                TScreenHeader(title = "Activity") {
                    TIconButton(icon = TIcons.Search, contentDescription = "Search payments", onClick = { actions.onQueryChange("") })
                }
            } else {
                SearchField(query = state.query, onQueryChange = actions.onQueryChange)
            }
            if (state.loaded && state.days.isEmpty()) {
                TText(
                    text =
                        if (state.query.isNullOrBlank()) {
                            "No payments yet. Tap the plus to add one."
                        } else {
                            "No payments match “${state.query}”."
                        },
                    color = TallyTheme.colors.textMid,
                    modifier = Modifier.padding(horizontal = spacing.screenPadding, vertical = spacing.lg),
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // Room at the end so the last row clears the add button.
                contentPadding = PaddingValues(top = 22.dp, bottom = 104.dp),
            ) {
                items(items = state.days, key = { it.key }) { day ->
                    Column(modifier = Modifier.animateItem().padding(bottom = 22.dp)) {
                        TSectionHeader(title = day.label) {
                            TNum(amount = day.total, size = TNumSize.Small, color = TallyTheme.colors.textMid)
                        }
                        day.items.forEach { item ->
                            TTransactionRow(item = item, onClick = { actions.onTransactionClick(item.id) })
                        }
                    }
                }
            }
        }
        TFab(
            onClick = actions.onAddClick,
            contentDescription = "Add a payment",
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = spacing.screenPadding, bottom = spacing.lg),
        )
    }
}

/** Takes the place of the title while the user searches. */
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String?) -> Unit,
) {
    // The field owns its text, because the state comes back a moment later and
    // would drop letters from a fast typist.
    var text by remember { mutableStateOf(query) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = TallyTheme.spacing.screenPadding, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TTextField(
            value = text,
            onValueChange = {
                text = it
                onQueryChange(it)
            },
            label = "Search payments",
            placeholder = "Shop, category or note",
            style = TallyTheme.typography.headline,
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        TIconButton(icon = TIcons.Close, contentDescription = "Close search", onClick = { onQueryChange(null) })
    }
}
