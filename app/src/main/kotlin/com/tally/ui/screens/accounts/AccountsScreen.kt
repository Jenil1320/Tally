package com.tally.ui.screens.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.domain.insight.total
import com.tally.ui.components.TButton
import com.tally.ui.components.TCard
import com.tally.ui.components.TGroup
import com.tally.ui.components.TGroupTitle
import com.tally.ui.components.TNum
import com.tally.ui.components.TRow
import com.tally.ui.components.TScreen
import com.tally.ui.components.TScreenTitle
import com.tally.ui.components.TText
import com.tally.ui.components.TTile
import com.tally.ui.model.icon
import com.tally.ui.model.label
import com.tally.ui.model.monthName
import com.tally.ui.model.paymentCount
import com.tally.ui.model.tone
import com.tally.ui.screens.settings.rememberNotificationAccess
import com.tally.ui.screens.settings.rememberRecordingSwitch
import com.tally.ui.theme.TallyTheme

/**
 * Accounts: where payments come from. There is no bank data in the app yet, so the
 * tab shows what was paid each way it knows, and no figure that looks like a balance.
 */
@Composable
fun AccountsScreen(
    modifier: Modifier = Modifier,
    viewModel: AccountsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    val accessGranted = rememberNotificationAccess()
    val setRecording = rememberRecordingSwitch(accessGranted, viewModel::setRecording)
    AccountsContent(
        state = state,
        accessGranted = accessGranted,
        onStartRecording = { setRecording(true) },
        modifier = modifier,
    )
}

@Composable
internal fun AccountsContent(
    state: AccountsUiState,
    accessGranted: Boolean,
    onStartRecording: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TScreen(modifier = modifier) {
        TScreenTitle(title = "Accounts")
        if (!state.loaded) return@TScreen
        TGroup(title = "Paid in ${state.monthName}") {
            state.sources.forEach { spend ->
                TRow(
                    title = spend.source.label,
                    note = if (spend.count == 0) "No payments" else paymentCount(spend.count),
                    tile = { TTile(icon = spend.source.icon, tone = spend.source.tone(TallyTheme.colors)) },
                ) { TNum(amount = spend.total) }
            }
        }
        if (!(state.recording && accessGranted)) {
            Notice(text = "Spendwise does not record your Google Pay payments now.") {
                TButton(text = "Turn on recording", onClick = onStartRecording, modifier = Modifier.fillMaxWidth())
            }
        }
        Column {
            TGroupTitle(title = "Banks")
            Notice(text = "Spendwise cannot connect to a bank yet. Your balances will show here when it can.")
        }
    }
}

@Composable
private fun Notice(
    text: String,
    action: @Composable () -> Unit = {},
) {
    TCard {
        Column(
            modifier = Modifier.padding(horizontal = TallyTheme.spacing.inner, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.block),
        ) {
            TText(text = text)
            action()
        }
    }
}
