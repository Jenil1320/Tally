package com.tally.ui.screens.transactions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.domain.insight.total
import com.tally.ui.components.TGroup
import com.tally.ui.components.THeaderButton
import com.tally.ui.components.TIcon
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TNum
import com.tally.ui.components.TScreenTitle
import com.tally.ui.components.TSettingsButton
import com.tally.ui.components.TText
import com.tally.ui.components.TTextField
import com.tally.ui.components.TTransactionRow
import com.tally.ui.model.label
import com.tally.ui.theme.TallyTheme

/** What the Activity screen can ask for, so [TransactionsContent] can be drawn without a ViewModel. */
internal data class ActivityActions(
    val onTransactionClick: (String) -> Unit = {},
    val onAddClick: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onQueryChange: (String) -> Unit = {},
)

/** Activity: every payment, newest first, grouped by day, with search and "Add" at the top. */
@Composable
fun TransactionsScreen(
    onTransactionClick: (String) -> Unit,
    onAddClick: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    TransactionsContent(
        state = state,
        actions = ActivityActions(onTransactionClick, onAddClick, onOpenSettings, viewModel::onQueryChange),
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
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(TallyTheme.colors.ground)
                .imePadding()
                .padding(horizontal = spacing.screen)
                .padding(top = spacing.screen),
    ) {
        TScreenTitle(title = "Activity") {
            THeaderButton(text = "Add", icon = TIcons.Add, onClickLabel = "Add a payment", onClick = actions.onAddClick)
            TSettingsButton(onClick = actions.onOpenSettings)
        }
        SearchField(
            query = state.query,
            onQueryChange = actions.onQueryChange,
            modifier = Modifier.padding(vertical = spacing.block),
        )
        if (state.loaded && state.days.isEmpty()) {
            TText(
                text = if (state.query.isBlank()) "No payments yet" else "No payments match “${state.query.trim()}”",
                color = TallyTheme.colors.mid,
                modifier = Modifier.padding(horizontal = spacing.inner),
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = spacing.screen),
            verticalArrangement = Arrangement.spacedBy(spacing.block),
        ) {
            items(items = state.days, key = { it.key }) { day ->
                TGroup(
                    title = day.label,
                    modifier = Modifier.animateItem(),
                    trailing = { TNum(amount = day.total, color = TallyTheme.colors.mid) },
                ) {
                    day.items.forEach { item ->
                        TTransactionRow(item = item, onClick = { actions.onTransactionClick(item.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The field owns its text, because the state comes back a moment later and
    // would drop letters from a fast typist.
    var text by rememberSaveable { mutableStateOf(query) }
    val focus = LocalFocusManager.current

    fun change(value: String) {
        text = value
        onQueryChange(value)
    }

    fun clear() {
        change("")
        focus.clearFocus()
    }
    // After the system restores the screen, the search must match the text again.
    LaunchedEffect(Unit) { onQueryChange(text) }
    BackHandler(enabled = text.isNotEmpty()) { clear() }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(TallyTheme.shapes.button)
                .background(TallyTheme.colors.card)
                .heightIn(min = TallyTheme.spacing.controlHeight)
                .padding(start = TallyTheme.spacing.inner, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TIcon(icon = TIcons.Search, tint = TallyTheme.colors.mid)
        TTextField(
            value = text,
            onValueChange = ::change,
            label = "Search payments",
            placeholder = "Search shops and categories",
            style = TallyTheme.typography.text,
            modifier = Modifier.weight(1f),
        )
        if (text.isNotEmpty()) {
            TIconButton(icon = TIcons.Close, contentDescription = "Clear the search", onClick = ::clear)
        }
    }
}
