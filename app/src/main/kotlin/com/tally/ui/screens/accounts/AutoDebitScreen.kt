package com.tally.ui.screens.accounts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.core.money.Pence
import com.tally.domain.model.Account
import com.tally.ui.components.CapFontScale
import com.tally.ui.components.TButton
import com.tally.ui.components.TButtonKind
import com.tally.ui.components.TCard
import com.tally.ui.components.TDetailLine
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TKeypad
import com.tally.ui.components.TNum
import com.tally.ui.components.TNumSize
import com.tally.ui.components.TPick
import com.tally.ui.components.TScreenTitle
import com.tally.ui.components.TSheet
import com.tally.ui.components.TSwitchRow
import com.tally.ui.components.TText
import com.tally.ui.components.TTypeLine
import com.tally.ui.screens.add.CategoryList
import com.tally.ui.screens.add.SaveDialog
import com.tally.ui.theme.TallyTheme

/** Everything the form can ask of its ViewModel, so [AutoDebitContent] can be drawn without one. */
internal data class AutoDebitActions(
    val onClose: () -> Unit = {},
    val onAmount: ((Long) -> Long) -> Unit = {},
    val onName: (String) -> Unit = {},
    val onDay: (Int) -> Unit = {},
    val onAccount: (String) -> Unit = {},
    val onNewAccount: (String) -> Unit = {},
    val onCategory: (String) -> Unit = {},
    val onPaysCard: (Boolean) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
)

/** One auto debit, on its own screen. With no [editingId] it adds one. */
@Composable
fun AutoDebitScreen(
    editingId: String?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AutoDebitViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.start(editingId, onMissing = onClose) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var askToSave by rememberSaveable { mutableStateOf(false) }
    var askToDelete by rememberSaveable { mutableStateOf(false) }

    fun close() {
        if (state.hasChanges && !state.saving) askToSave = true else onClose()
    }
    BackHandler(enabled = state.hasChanges) { close() }
    AutoDebitContent(
        state = state,
        // A saved one shows only once it is loaded, so the empty form never flashes first.
        loading = editingId != null && !state.isEditing,
        actions =
            AutoDebitActions(
                onClose = ::close,
                onAmount = viewModel::onAmount,
                onName = viewModel::onName,
                onDay = viewModel::onDay,
                onAccount = viewModel::onAccount,
                onNewAccount = viewModel::onNewAccount,
                onCategory = viewModel::onCategory,
                onPaysCard = viewModel::onPaysCard,
                onSave = { viewModel.save(onSaved = onClose) },
                onDelete = { askToDelete = true },
            ),
        modifier = modifier,
    )
    if (askToSave) {
        SaveDialog(
            canSave = state.canSave,
            onSave = { viewModel.save(onSaved = onClose) },
            onDiscard = onClose,
            onDismiss = { askToSave = false },
        )
    }
    if (askToDelete) {
        AlertDialog(
            onDismissRequest = { askToDelete = false },
            title = { Text("Delete this auto debit?") },
            text = { Text("Spendwise stops recording it. The payments it recorded stay. Your bank is not told.") },
            confirmButton = { TextButton(onClick = { viewModel.delete(onDone = onClose) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { askToDelete = false }) { Text("Keep") } },
        )
    }
}

/** What is open over the form. Only one thing at a time. */
private enum class Picker { Day, Account, Category }

@Composable
internal fun AutoDebitContent(
    state: AutoDebitUiState,
    actions: AutoDebitActions,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    val spacing = TallyTheme.spacing
    var keypad by remember(state.isEditing) { mutableStateOf(!state.isEditing) }
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    val focus = LocalFocusManager.current

    fun open(what: Picker) {
        focus.clearFocus()
        picker = what
    }
    BackHandler(enabled = keypad && state.isEditing) { keypad = false }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(TallyTheme.colors.ground)
                .navigationBarsPadding()
                .imePadding()
                .padding(spacing.screen),
        verticalArrangement = Arrangement.spacedBy(spacing.block),
    ) {
        TScreenTitle(title = if (state.isEditing || loading) "Auto debit" else "Add an auto debit") {
            TIconButton(icon = TIcons.Close, contentDescription = "Close", onClick = actions.onClose)
        }
        if (loading) return@Column
        Column(
            modifier = Modifier.weight(1f).clip(TallyTheme.shapes.card).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.block),
        ) {
            AmountCard(amount = Pence(state.amountPence)) {
                focus.clearFocus()
                keypad = true
            }
            TCard {
                TTypeLine(
                    label = "Name",
                    value = state.name,
                    placeholder = "Such as Rent",
                    onValueChange = actions.onName,
                    // The keypad and the on-screen keyboard never show together.
                    fieldModifier = Modifier.onFocusChanged { if (it.isFocused) keypad = false },
                )
                TDetailLine(
                    label = "Day of the month",
                    value = state.day?.let(::dayLabel),
                    prompt = "Choose",
                    onClick = { open(Picker.Day) },
                )
                TDetailLine(label = "Account", value = state.account?.name, prompt = "Choose", onClick = { open(Picker.Account) })
                if (!state.paysCard) {
                    TDetailLine(label = "Category", value = state.category?.name, prompt = "Choose", onClick = { open(Picker.Category) })
                }
            }
            TCard {
                TSwitchRow(title = "Pays a credit card bill", checked = state.paysCard, onCheckedChange = actions.onPaysCard)
                if (state.paysCard) {
                    TText(
                        text = "This is not counted as spending. What you buy with the card is the spending.",
                        color = TallyTheme.colors.mid,
                        modifier = Modifier.padding(horizontal = spacing.inner).padding(bottom = 10.dp),
                    )
                }
            }
            if (state.isEditing && !state.hasChanges && !keypad) {
                TButton(text = "Delete", onClick = actions.onDelete, kind = TButtonKind.Bad, modifier = Modifier.fillMaxWidth())
            }
        }
        if (keypad) {
            TKeypad(
                onDigit = { digit -> actions.onAmount { it * 10 + digit } },
                onDoubleZero = { actions.onAmount { it * 100 } },
                onBackspace = { actions.onAmount { it / 10 } },
            )
        }
        if (!state.isEditing || state.hasChanges) {
            TButton(text = "Save", onClick = actions.onSave, enabled = state.canSave, modifier = Modifier.fillMaxWidth())
        }
    }
    picker?.let { AutoDebitPicker(picker = it, state = state, actions = actions, onDismiss = { picker = null }) }
}

@Composable
private fun AmountCard(
    amount: Pence,
    onType: () -> Unit,
) {
    TCard {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Change the amount", onClick = onType)
                    .padding(horizontal = TallyTheme.spacing.inner, vertical = 10.dp),
        ) { TNum(amount = amount, size = TNumSize.Large) }
    }
}

@Composable
private fun AutoDebitPicker(
    picker: Picker,
    state: AutoDebitUiState,
    actions: AutoDebitActions,
    onDismiss: () -> Unit,
) {
    when (picker) {
        Picker.Day ->
            TSheet(title = "Day of the month", onDismiss = onDismiss) { close ->
                DayGrid(selected = state.day) {
                    actions.onDay(it)
                    close()
                }
            }
        Picker.Account ->
            TSheet(title = "Account", onDismiss = onDismiss) { close ->
                AccountList(
                    accounts = state.accounts,
                    selectedId = state.accountId,
                    onPick = {
                        actions.onAccount(it)
                        close()
                    },
                    onAdd = {
                        actions.onNewAccount(it)
                        close()
                    },
                )
            }
        Picker.Category ->
            TSheet(title = "Category", onDismiss = onDismiss) { close ->
                CategoryList(categories = state.categories, selectedId = state.categoryId) {
                    actions.onCategory(it)
                    close()
                }
            }
    }
}

/** Every month has this many days. */
private const val SHORTEST_MONTH = 28
private const val DAYS_IN_LINE = 7

/** 1 to 31. Weekdays are left out, because the same day of each month falls on different ones. */
@Composable
internal fun DayGrid(
    selected: Int?,
    onPick: (Int) -> Unit,
) {
    val colors = TallyTheme.colors
    TCard {
        Column(modifier = Modifier.padding(horizontal = 8.dp).selectableGroup()) {
            (1..31).chunked(DAYS_IN_LINE).forEach { line ->
                Row {
                    line.forEach { day ->
                        val chosen = day == selected
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(TallyTheme.shapes.choiceOption)
                                    .background(if (chosen) colors.gauge else colors.card)
                                    .selectable(selected = chosen, role = Role.RadioButton, onClick = { onPick(day) })
                                    .heightIn(min = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CapFontScale(max = 1.6f) {
                                TText(
                                    text = day.toString(),
                                    style = TallyTheme.typography.row,
                                    color = if (chosen) colors.onGauge else colors.ink,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (line.size < DAYS_IN_LINE) Spacer(modifier = Modifier.weight((DAYS_IN_LINE - line.size).toFloat()))
                }
            }
        }
    }
}

/** Says what a shorter month does, but only for a day that some months do not have. */
private fun dayLabel(day: Int) = if (day > SHORTEST_MONTH) "$day, or the last day" else "$day"

/** The accounts to choose from, and a line to type a new one. */
@Composable
internal fun AccountList(
    accounts: List<Account>,
    selectedId: String?,
    onPick: (String) -> Unit,
    onAdd: (String) -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    if (accounts.isNotEmpty()) {
        TCard {
            accounts.forEach { account ->
                TPick(text = account.name, selected = account.id == selectedId, onClick = { onPick(account.id) })
            }
        }
    }
    TCard { TTypeLine(label = "New account", value = typed, placeholder = "Bank or card", onValueChange = { typed = it }) }
    TButton(
        text = "Add account",
        onClick = { onAdd(typed.trim()) },
        enabled = typed.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
    )
}
