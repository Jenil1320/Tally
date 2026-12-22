package com.tally.ui.screens.accounts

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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.ui.components.TFigure
import com.tally.ui.components.TRow
import com.tally.ui.components.TScreenHeader
import com.tally.ui.components.TText
import com.tally.ui.screens.settings.rememberNotificationAccess
import com.tally.ui.theme.TallyTheme

/**
 * Accounts: where payments come from. There is no bank data in the app yet, so
 * the tab reports on Google Pay and shows no balance.
 */
@Composable
fun AccountsScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    AccountsContent(
        state = state,
        accessGranted = rememberNotificationAccess(),
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    )
}

@Composable
internal fun AccountsContent(
    state: AccountsUiState,
    accessGranted: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TallyTheme.colors
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.bg0)
                .verticalScroll(rememberScrollState())
                .padding(vertical = TallyTheme.spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.group),
    ) {
        TScreenHeader(title = "Accounts")
        if (!state.loaded) return@Column
        TFigure(amount = state.googlePayTotal, sentence = state.sentence)
        Column {
            val blocked = state.captureEnabled && !accessGranted
            TRow(
                title = "Google Pay",
                subtitle =
                    when {
                        blocked -> "Spendwise needs notification access to record payments"
                        state.captureEnabled -> "Records payments straight away"
                        else -> "Does not record payments"
                    },
                subtitleColor = if (blocked) colors.warning else colors.textLo,
                onClick = onOpenSettings,
                onClickLabel = "Open settings",
            ) {
                TText(
                    text = if (state.captureEnabled && accessGranted) "On" else "Off",
                    style = TallyTheme.typography.bodyStrong,
                    color = colors.textMid,
                )
            }
            TRow(title = "Banks", subtitle = "Balances and bank payments are not in Spendwise yet") {
                TText(text = "None", style = TallyTheme.typography.bodyStrong, color = colors.textMid)
            }
        }
    }
}
