package com.tally.ui.screens.recurring

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import com.tally.ui.components.CapFontScale
import com.tally.ui.components.TAmountInput
import com.tally.ui.components.TButton
import com.tally.ui.components.TButtonKind
import com.tally.ui.components.TCard
import com.tally.ui.components.TChoiceBar
import com.tally.ui.components.TDetailLine
import com.tally.ui.components.TFormScreen
import com.tally.ui.components.TKeypad
import com.tally.ui.components.TSheet
import com.tally.ui.components.TSwitchRow
import com.tally.ui.components.TText
import com.tally.ui.components.TTypeLine
import com.tally.ui.model.AmountKey
import com.tally.ui.screens.add.CategoryList
import com.tally.ui.screens.add.SaveDialog
import com.tally.ui.theme.TallyTheme
import kotlinx.datetime.Month

/** Everything the form can ask of its ViewModel, so [AutoDebitContent] can be drawn without one. */
internal data class AutoDebitActions(
    val onClose: () -> Unit = {},
    val onAmountKey: (AmountKey) -> Unit = {},
    val onName: (String) -> Unit = {},
    val onDay: (Int) -> Unit = {},
    val onMonth: (Int) -> Unit = {},
    val onYearly: (Boolean) -> Unit = {},
    val onCategory: (String) -> Unit = {},
    val onPaysCard: (Boolean) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
)

/** One recurring payment, on its own screen. With no [editingId] it adds one. */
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
                onAmountKey = viewModel::onAmountKey,
                onName = viewModel::onName,
                onDay = viewModel::onDay,
                onMonth = viewModel::onMonth,
                onYearly = viewModel::onYearly,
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
            title = { Text("Delete this recurring payment?") },
            text = { Text("Spendwise stops recording it. The payments it recorded stay. Your bank is not told.") },
            confirmButton = { TextButton(onClick = { viewModel.delete(onDone = onClose) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { askToDelete = false }) { Text("Keep") } },
        )
    }
}

/** What is open over the form. Only one thing at a time. */
private enum class Picker { Day, Date, Category }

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
    TFormScreen(
        title = if (state.isEditing || loading) "Recurring payment" else "Add a recurring payment",
        onClose = actions.onClose,
        modifier = modifier,
        loading = loading,
        keypad =
            if (keypad) {
                { TKeypad(onKey = actions.onAmountKey) }
            } else {
                null
            },
        onSave = actions.onSave.takeIf { !state.isEditing || state.hasChanges },
        canSave = state.canSave,
    ) {
        TCard {
            TAmountInput(
                amount = Pence(state.amountPence),
                active = state.typing.part.takeIf { keypad },
                onSelect = {
                    focus.clearFocus()
                    keypad = true
                    actions.onAmountKey(AmountKey.Select(it))
                },
                modifier = Modifier.padding(horizontal = spacing.inner, vertical = 10.dp),
            )
        }
        TChoiceBar(
            options = listOf("Every month", "Every year"),
            selectedIndex = if (state.yearly) 1 else 0,
            onSelect = { actions.onYearly(it == 1) },
        )
        TCard {
            TTypeLine(
                label = "Name",
                value = state.name,
                placeholder = "Such as Rent",
                onValueChange = actions.onName,
                // The keypad and the on-screen keyboard never show together.
                fieldModifier = Modifier.onFocusChanged { if (it.isFocused) keypad = false },
            )
            if (state.yearly) {
                TDetailLine(label = "Date", value = state.dateLabel(), prompt = "Choose", onClick = { open(Picker.Date) })
            } else {
                TDetailLine(
                    label = "Day of the month",
                    value = state.day?.let(::dayLabel),
                    prompt = "Choose",
                    onClick = { open(Picker.Day) },
                )
            }
            if (!state.paysCard) {
                TDetailLine(label = "Category", value = state.category?.name, prompt = "Choose", onClick = { open(Picker.Category) })
            }
        }
        // Only one that was saved as a card bill still offers this (ADR-0015).
        if (state.saved?.paysCard == true) {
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
        }
        if (state.isEditing && !state.hasChanges && !keypad) {
            TButton(text = "Delete", onClick = actions.onDelete, kind = TButtonKind.Bad, modifier = Modifier.fillMaxWidth())
        }
    }
    picker?.let { AutoDebitPicker(picker = it, state = state, actions = actions, onDismiss = { picker = null }) }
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
                DayGrid(selected = state.day, days = 31) {
                    actions.onDay(it)
                    close()
                }
            }
        Picker.Date ->
            TSheet(title = "Date each year", onDismiss = onDismiss) { close ->
                YearDate(month = state.month, day = state.day, onMonth = actions.onMonth, onDay = actions.onDay, onDone = close)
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

/** Weekdays are left out, because the same date falls on different ones. */
@Composable
internal fun DayGrid(
    selected: Int?,
    days: Int,
    onPick: (Int) -> Unit,
) {
    TCard { ChoiceGrid(count = days, columns = DAYS_IN_LINE, selected = selected, label = { it.toString() }, onPick = onPick) }
}

/** The numbers 1 to [count] in equal columns, to choose one. */
@Composable
private fun ChoiceGrid(
    count: Int,
    columns: Int,
    selected: Int?,
    label: (Int) -> String,
    onPick: (Int) -> Unit,
) {
    val colors = TallyTheme.colors
    Column(modifier = Modifier.padding(horizontal = 8.dp).selectableGroup()) {
        (1..count).chunked(columns).forEach { line ->
            Row {
                line.forEach { number ->
                    val chosen = number == selected
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(TallyTheme.shapes.choiceOption)
                                .background(if (chosen) colors.gauge else colors.card)
                                .selectable(selected = chosen, role = Role.RadioButton, onClick = { onPick(number) })
                                .heightIn(min = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CapFontScale(max = 1.6f) {
                            TText(
                                text = label(number),
                                style = TallyTheme.typography.row,
                                color = if (chosen) colors.onGauge else colors.ink,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (line.size < columns) Spacer(modifier = Modifier.weight((columns - line.size).toFloat()))
            }
        }
    }
}

/** Says what a shorter month does, but only for a day that some months do not have. */
private fun dayLabel(day: Int) = if (day > SHORTEST_MONTH) "$day, or the last day" else "$day"

/** "20 December", or null until both the month and the day are chosen. */
private fun AutoDebitUiState.dateLabel(): String? = month?.let { month -> day?.let { "$it ${monthName(month)}" } }

private fun monthName(month: Int): String = Month(month).name.lowercase().replaceFirstChar { it.uppercase() }

private const val MONTHS_IN_LINE = 4

/** The month, then the day in it. */
@Composable
internal fun YearDate(
    month: Int?,
    day: Int?,
    onMonth: (Int) -> Unit,
    onDay: (Int) -> Unit,
    onDone: () -> Unit,
) {
    TCard {
        ChoiceGrid(count = 12, columns = MONTHS_IN_LINE, selected = month, label = { monthName(it).take(3) }, onPick = onMonth)
    }
    DayGrid(selected = day, days = month?.let(::daysIn) ?: 31, onPick = onDay)
    TButton(text = "Done", onClick = onDone, enabled = month != null && day != null, modifier = Modifier.fillMaxWidth())
}
