package com.tally.ui.screens.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.domain.insight.total
import com.tally.ui.components.TButton
import com.tally.ui.components.TButtonKind
import com.tally.ui.components.TCard
import com.tally.ui.components.TCategoryTile
import com.tally.ui.components.TGroup
import com.tally.ui.components.TIcons
import com.tally.ui.components.TNum
import com.tally.ui.components.TRow
import com.tally.ui.components.TScreen
import com.tally.ui.components.TScreenTitle
import com.tally.ui.components.TSheet
import com.tally.ui.components.TText
import com.tally.ui.components.TTile
import com.tally.ui.components.TTypeLine
import com.tally.ui.model.icon
import com.tally.ui.model.label
import com.tally.ui.model.monthName
import com.tally.ui.model.paymentCount
import com.tally.ui.model.tone
import com.tally.ui.screens.settings.rememberNotificationAccess
import com.tally.ui.screens.settings.rememberRecordingSwitch
import com.tally.ui.theme.TallyTheme
import com.tally.ui.theme.Tone

/** What the Accounts screen can ask for, so [AccountsContent] can be drawn without a ViewModel. */
internal data class AccountsActions(
    val onStartRecording: () -> Unit = {},
    val onSaveAccount: (id: String?, name: String) -> Unit = { _, _ -> },
    val onDeleteAccount: (String) -> Unit = {},
    val onOpenAutoDebit: (String?) -> Unit = {},
)

/**
 * Accounts: the banks and cards the user typed in, the payments that leave them by
 * themselves, and what was paid each way. There is no bank data in the app, so no
 * figure here looks like a balance.
 */
@Composable
fun AccountsScreen(
    onOpenAutoDebit: (String?) -> Unit,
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
        actions =
            AccountsActions(
                onStartRecording = { setRecording(true) },
                onSaveAccount = viewModel::saveAccount,
                onDeleteAccount = viewModel::deleteAccount,
                onOpenAutoDebit = onOpenAutoDebit,
            ),
        modifier = modifier,
    )
}

@Composable
internal fun AccountsContent(
    state: AccountsUiState,
    accessGranted: Boolean,
    actions: AccountsActions,
    modifier: Modifier = Modifier,
) {
    TScreen(modifier = modifier) {
        TScreenTitle(title = "Accounts")
        if (!state.loaded) return@TScreen
        YourAccounts(accounts = state.accounts, actions = actions)
        AutoDebits(autoDebits = state.autoDebits, onOpen = actions.onOpenAutoDebit)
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
                TButton(text = "Turn on recording", onClick = actions.onStartRecording, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun YourAccounts(
    accounts: List<AccountRow>,
    actions: AccountsActions,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val colors = TallyTheme.colors
    TGroup(title = "Your accounts") {
        accounts.forEach { account ->
            TRow(
                title = account.name,
                note = account.note,
                tile = { TTile(icon = TIcons.Accounts, tone = colors.category(9)) },
                chevron = true,
                onClick = { editingId = account.id },
                onClickLabel = "Change this account",
            )
        }
        AddRow(
            title = "Add an account",
            note = "The banks and cards you use".takeIf { accounts.isEmpty() },
            onClick = { adding = true },
        )
    }
    val editing = accounts.find { it.id == editingId }
    if (adding || editing != null) {
        TSheet(
            title = if (editing == null) "Add an account" else "Account",
            onDismiss = {
                adding = false
                editingId = null
            },
        ) { close ->
            AccountEditor(
                name = editing?.name.orEmpty(),
                onSave = {
                    actions.onSaveAccount(editing?.id, it)
                    close()
                },
                onDelete =
                    editing?.let {
                        {
                            actions.onDeleteAccount(it.id)
                            close()
                        }
                    },
            )
        }
    }
}

/** The name of one account. [onDelete] is null for a new one. */
@Composable
internal fun AccountEditor(
    name: String,
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var typed by rememberSaveable { mutableStateOf(name) }
    var askToDelete by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (onDelete == null) focus.requestFocus() }
    TCard {
        TTypeLine(
            label = "Name",
            value = typed,
            placeholder = "Bank or card",
            onValueChange = { typed = it },
            fieldModifier = Modifier.focusRequester(focus),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap)) {
        if (onDelete != null) {
            TButton(text = "Delete", onClick = { askToDelete = true }, kind = TButtonKind.Bad, modifier = Modifier.weight(1f))
        }
        TButton(
            text = "Save",
            onClick = { onSave(typed.trim()) },
            enabled = typed.isNotBlank() && typed.trim() != name,
            modifier = Modifier.weight(1f),
        )
    }
    if (askToDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { askToDelete = false },
            title = { Text("Delete $name?") },
            text = { Text("Its payments and auto debits stay in Spendwise, with no account.") },
            confirmButton = {
                TextButton(onClick = {
                    askToDelete = false
                    onDelete()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { askToDelete = false }) { Text("Keep") } },
        )
    }
}

@Composable
private fun AutoDebits(
    autoDebits: List<AutoDebitRow>,
    onOpen: (String?) -> Unit,
) {
    TGroup(title = "Auto debits") {
        autoDebits.forEach { debit ->
            TRow(
                title = debit.name,
                note = debit.note,
                tile = { AutoDebitTile(debit) },
                onClick = { onOpen(debit.id) },
                onClickLabel = "Open this auto debit",
            ) { TNum(amount = debit.amount) }
        }
        AddRow(
            title = "Add an auto debit",
            note = "Rent, bills and subscriptions".takeIf { autoDebits.isEmpty() },
            onClick = { onOpen(null) },
        )
    }
}

/** A card bill has no category, because it is not spending. It shows a bank, not the "?" that asks for one. */
@Composable
private fun AutoDebitTile(debit: AutoDebitRow) {
    if (debit.paysCard) {
        TTile(icon = TIcons.Accounts, tone = TallyTheme.colors.category(4))
    } else {
        TCategoryTile(debit.colorIndex)
    }
}

@Composable
private fun AddRow(
    title: String,
    note: String?,
    onClick: () -> Unit,
) {
    val colors = TallyTheme.colors
    TRow(
        title = title,
        titleColor = colors.onTint,
        note = note,
        tile = { TTile(icon = TIcons.Add, tone = Tone(ink = colors.onTint, tile = colors.tint)) },
        onClick = onClick,
    )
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
