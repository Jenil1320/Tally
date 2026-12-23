package com.tally.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.tally.ui.components.TButtonKind
import com.tally.ui.components.TCard
import com.tally.ui.components.TGroup
import com.tally.ui.components.THero
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TScreen
import com.tally.ui.components.TScreenTitle
import com.tally.ui.components.TText
import com.tally.ui.components.TTextAction
import com.tally.ui.components.TTile
import com.tally.ui.components.TTileSize
import com.tally.ui.components.TTransactionRow
import com.tally.ui.model.label
import com.tally.ui.model.monthName
import com.tally.ui.screens.settings.rememberNotificationAccess
import com.tally.ui.screens.settings.rememberRecordingSwitch
import com.tally.ui.theme.TallyTheme
import com.tally.ui.theme.Tone

/** What the Home screen can ask for, so [HomeContent] can be drawn without a ViewModel. */
internal data class HomeActions(
    val onTransactionClick: (String) -> Unit = {},
    val onOpenActivity: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onStartRecording: () -> Unit = {},
)

/** Home: what this month has cost so far, the limits, and the latest payments. */
@Composable
fun HomeScreen(
    onTransactionClick: (String) -> Unit,
    onOpenActivity: () -> Unit,
    onOpenSettings: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    val accessGranted = rememberNotificationAccess()
    val setRecording = rememberRecordingSwitch(accessGranted, viewModel::setRecording)
    HomeContent(
        state = state,
        accessGranted = accessGranted,
        actions = HomeActions(onTransactionClick, onOpenActivity, onOpenSettings, onAdd) { setRecording(true) },
        modifier = modifier,
    )
}

@Composable
internal fun HomeContent(
    state: HomeUiState,
    accessGranted: Boolean,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    TScreen(modifier = modifier) {
        TScreenTitle(title = state.monthName) {
            TIconButton(icon = TIcons.Settings, contentDescription = "Settings", onClick = actions.onOpenSettings)
        }
        when {
            !state.loaded -> Unit
            state.empty -> FirstUse(recording = state.recording && accessGranted, actions = actions)
            else -> {
                THero(label = "Spent this month", amount = state.monthTotal, sentence = state.sentence)
                if (!(state.recording && accessGranted)) NotRecording(onStart = actions.onStartRecording)
                Limits(limits = state.limits, onEdit = actions.onOpenSettings)
                TGroup(
                    title = "Latest",
                    trailing = { TTextAction(text = "See all", onClickLabel = "See all payments", onClick = actions.onOpenActivity) },
                ) {
                    state.latest.forEach { item ->
                        TTransactionRow(item = item, onClick = { actions.onTransactionClick(item.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun NotRecording(onStart: () -> Unit) {
    TCard {
        Column(
            modifier = Modifier.padding(horizontal = TallyTheme.spacing.inner, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.block),
        ) {
            TText(text = "Spendwise does not record your Google Pay payments now.")
            TButton(text = "Turn on recording", onClick = onStart, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** What to do when the app holds no payment yet. */
@Composable
private fun FirstUse(
    recording: Boolean,
    actions: HomeActions,
) {
    val colors = TallyTheme.colors
    TCard {
        Column(
            modifier = Modifier.padding(horizontal = TallyTheme.spacing.inner, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            TTile(icon = TIcons.Bell, tone = Tone(ink = colors.onTint, tile = colors.tint), size = TTileSize.Picture)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TText(
                    text = if (recording) "Ready for your first payment" else "Let Spendwise record your payments",
                    style = TallyTheme.typography.title,
                    modifier = Modifier.semantics { heading() },
                )
                TText(
                    text =
                        if (recording) {
                            "Pay with Google Pay and the payment appears here with its category."
                        } else {
                            "Each Google Pay payment then appears here with its category. " +
                                "Spendwise reads only Google Pay notifications."
                        },
                    color = colors.mid,
                )
            }
            if (!recording) {
                TButton(text = "Allow access", onClick = actions.onStartRecording, modifier = Modifier.fillMaxWidth())
            }
            TButton(
                text = "Add a payment myself",
                onClick = actions.onAdd,
                kind = TButtonKind.Soft,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
