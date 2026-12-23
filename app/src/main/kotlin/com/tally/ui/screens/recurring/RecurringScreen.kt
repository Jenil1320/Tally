package com.tally.ui.screens.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.ui.components.TButton
import com.tally.ui.components.TCard
import com.tally.ui.components.TCategoryTile
import com.tally.ui.components.TGroup
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TNum
import com.tally.ui.components.TNumSize
import com.tally.ui.components.TRow
import com.tally.ui.components.TScreen
import com.tally.ui.components.TScreenTitle
import com.tally.ui.components.TText
import com.tally.ui.components.TTile
import com.tally.ui.components.TTileSize
import com.tally.ui.theme.TallyTheme
import com.tally.ui.theme.Tone

/** Recurring: what leaves by itself, how much of it is due soon, and when each payment comes. */
@Composable
fun RecurringScreen(
    onOpen: (String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecurringViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    RecurringContent(state = state, onOpen = onOpen, modifier = modifier)
}

/** @param onOpen opens the payment with this id, or an empty form for null. */
@Composable
internal fun RecurringContent(
    state: RecurringUiState,
    onOpen: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    TScreen(modifier = modifier) {
        TScreenTitle(title = "Recurring") {
            TIconButton(icon = TIcons.Add, contentDescription = "Add a recurring payment", onClick = { onOpen(null) })
        }
        when {
            !state.loaded -> Unit
            state.groups.isEmpty() -> FirstUse(onAdd = { onOpen(null) })
            else -> {
                TCard {
                    Column(modifier = Modifier.padding(horizontal = TallyTheme.spacing.inner, vertical = 10.dp)) {
                        TNum(amount = state.dueSoon, size = TNumSize.Large)
                        TText(text = "Due in the next 30 days", color = TallyTheme.colors.mid)
                    }
                }
                state.groups.forEach { Group(group = it, onOpen = onOpen) }
            }
        }
    }
}

@Composable
private fun Group(
    group: RecurringGroup,
    onOpen: (String) -> Unit,
) {
    TGroup(title = group.title) {
        group.rows.forEach { row ->
            TRow(
                title = row.name,
                note = row.next,
                tile = { RecurringTile(row) },
                onClick = { onOpen(row.id) },
                onClickLabel = "Open this recurring payment",
            ) { TNum(amount = row.amount) }
        }
    }
}

/** A card bill has no category, because it is not spending. It shows a bank, not the "?" that asks for one. */
@Composable
private fun RecurringTile(row: RecurringRow) {
    if (row.paysCard) {
        TTile(icon = TIcons.Accounts, tone = TallyTheme.colors.category(4))
    } else {
        TCategoryTile(row.colorIndex)
    }
}

@Composable
private fun FirstUse(onAdd: () -> Unit) {
    val colors = TallyTheme.colors
    TCard {
        Column(
            modifier = Modifier.padding(horizontal = TallyTheme.spacing.inner, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            TTile(icon = TIcons.Repeat, tone = Tone(ink = colors.onTint, tile = colors.tint), size = TTileSize.Picture)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TText(
                    text = "Add rent, bills and subscriptions",
                    style = TallyTheme.typography.title,
                    modifier = Modifier.semantics { heading() },
                )
                TText(text = "Type each one once. Spendwise then records the payment on its day.", color = colors.mid)
            }
            TButton(text = "Add a recurring payment", onClick = onAdd, modifier = Modifier.fillMaxWidth())
        }
    }
}
