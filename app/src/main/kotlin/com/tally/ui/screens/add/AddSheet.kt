package com.tally.ui.screens.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.ui.components.TButton
import com.tally.ui.components.TCatDot
import com.tally.ui.components.TKeypad
import com.tally.ui.components.TNum
import com.tally.ui.components.TNumSize
import com.tally.ui.components.TText
import com.tally.ui.components.TTextField
import com.tally.ui.components.categoryColor
import com.tally.ui.model.label
import com.tally.ui.theme.TallyMotion
import com.tally.ui.theme.TallyTheme

/** Everything the sheet can ask of its ViewModel, so [AddSheetContent] can be drawn without one. */
internal data class AddActions(
    val onMerchantChange: (String) -> Unit = {},
    val onNoteChange: (String) -> Unit = {},
    val onCategorySelected: (String) -> Unit = {},
    val onShareChoice: (ShareChoice) -> Unit = {},
    val onFieldSelected: (AmountField) -> Unit = {},
    val onDigit: (Int) -> Unit = {},
    val onDoubleZero: () -> Unit = {},
    val onBackspace: () -> Unit = {},
    val onDateClick: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onDuplicate: () -> Unit = {},
    val onDelete: () -> Unit = {},
)

/**
 * The payment sheet. With no [editingId] it adds a payment: the keypad is ready
 * and the category follows the merchant. With one it shows that payment, and
 * tapping any line changes it. Choosing Eating out also asks for the user's share.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSheet(
    editingId: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.start(editingId, onMissing = onDismiss) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }

    // Show a saved payment only once it is loaded, and keep it on screen while the
    // sheet slides away, so the empty form never flashes in its place.
    var shown by remember { mutableStateOf<AddUiState?>(null) }
    LaunchedEffect(state) { if (state.editingId == editingId) shown = state }
    val current = if (state.editingId == editingId) state else shown
    if (current == null) {
        Spacer(modifier = Modifier.fillMaxWidth().height(LOADING_HEIGHT))
        return
    }

    AddSheetContent(
        state = current,
        actions =
            AddActions(
                onMerchantChange = viewModel::onMerchantChange,
                onNoteChange = viewModel::onNoteChange,
                onCategorySelected = viewModel::onCategorySelected,
                onShareChoice = viewModel::onShareChoice,
                onFieldSelected = viewModel::onFieldSelected,
                onDigit = viewModel::onDigit,
                onDoubleZero = viewModel::onDoubleZero,
                onBackspace = viewModel::onBackspace,
                onDateClick = { showDatePicker = true },
                onSave = { viewModel.save(onSaved = onDismiss) },
                onDuplicate = { viewModel.duplicate(onDone = onDismiss) },
                onDelete = { viewModel.delete(onDone = onDismiss) },
            ),
        modifier = modifier,
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = state.occurredAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let(viewModel::onDateSelected)
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

/** Which control is open under the rows. Only one at a time, so the sheet stays short. */
private enum class OpenControl { None, Keypad, Categories }

@Composable
internal fun AddSheetContent(
    state: AddUiState,
    actions: AddActions,
    modifier: Modifier = Modifier,
) {
    var open by remember(state.isEditing) {
        mutableStateOf(if (state.isEditing) OpenControl.None else OpenControl.Keypad)
    }
    val focus = LocalFocusManager.current

    // The keypad and the on-screen keyboard never show together.
    fun show(control: OpenControl) {
        focus.clearFocus()
        open = control
    }

    fun type(field: AmountField) {
        actions.onFieldSelected(field)
        show(OpenControl.Keypad)
    }
    val closeOnFocus = Modifier.onFocusChanged { if (it.isFocused) open = OpenControl.None }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = TallyTheme.spacing.lg),
    ) {
        SheetTitle(state = state, onMerchantChange = actions.onMerchantChange, fieldModifier = closeOnFocus)
        AmountBlock(state = state, onClick = { type(AmountField.Total) })

        if (!state.isEditing) {
            FieldRow(label = "Where") {
                TTextField(
                    value = state.merchant,
                    onValueChange = actions.onMerchantChange,
                    label = "Where",
                    placeholder = "Shop or person",
                    alignEnd = true,
                    modifier = closeOnFocus.fillMaxWidth(),
                )
            }
        }
        CategoryRow(state = state, onClick = { show(if (open == OpenControl.Categories) OpenControl.None else OpenControl.Categories) })
        Reveal(visible = open == OpenControl.Categories) {
            CategoryChoices(
                state = state,
                onSelect = {
                    actions.onCategorySelected(it)
                    show(if (state.isEditing) OpenControl.None else OpenControl.Keypad)
                },
            )
        }
        Reveal(visible = state.asksForShare) {
            ShareRows(
                state = state,
                onChoice = {
                    actions.onShareChoice(it)
                    if (it == ShareChoice.Custom) show(OpenControl.Keypad)
                },
                onType = { type(AmountField.Share) },
            )
        }
        FieldRow(label = "When", onClick = actions.onDateClick, onClickLabel = "Change the date") { FieldValue(state.occurredAtLabel) }
        if (state.isEditing) FieldRow(label = "Recorded by") { FieldValue(state.source.label) }
        FieldRow(label = "Note") {
            TTextField(
                value = state.note,
                onValueChange = actions.onNoteChange,
                label = "Note",
                placeholder = "Add a note",
                alignEnd = true,
                modifier = closeOnFocus.fillMaxWidth(),
            )
        }

        Reveal(visible = open == OpenControl.Keypad) {
            TKeypad(
                onDigit = actions.onDigit,
                onDoubleZero = actions.onDoubleZero,
                onBackspace = actions.onBackspace,
                modifier = Modifier.padding(horizontal = TallyTheme.spacing.screenPadding).padding(top = TallyTheme.spacing.md),
            )
        }
        SheetActions(state = state, actions = actions)
    }
}

/** A new payment has a plain title. A saved one is titled with its merchant, which can be changed in place. */
@Composable
private fun SheetTitle(
    state: AddUiState,
    onMerchantChange: (String) -> Unit,
    fieldModifier: Modifier,
) {
    val margin = Modifier.padding(horizontal = TallyTheme.spacing.screenPadding)
    if (state.isEditing) {
        TTextField(
            value = state.merchant,
            onValueChange = onMerchantChange,
            label = "Where",
            placeholder = "Shop or person",
            style = TallyTheme.typography.headline,
            modifier = margin.then(fieldModifier).fillMaxWidth(),
        )
    } else {
        TText(text = "New payment", style = TallyTheme.typography.headline, modifier = margin.semantics { heading() })
    }
}

/** The amount paid. Tapping it opens the keypad and points it at the total. */
@Composable
private fun AmountBlock(
    state: AddUiState,
    onClick: () -> Unit,
) {
    val colors = TallyTheme.colors
    val typingShare = state.asksForShare && state.activeField == AmountField.Share
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "Change the amount",
                    onClick = onClick,
                )
                .padding(horizontal = TallyTheme.spacing.screenPadding)
                .padding(top = TallyTheme.spacing.sm, bottom = TallyTheme.spacing.lg),
    ) {
        TNum(
            amount = state.amount,
            size = TNumSize.Hero,
            color = if (state.amountPence == 0L || typingShare) colors.textLo else colors.textHi,
        )
        state.originalLabel?.let { label ->
            TText(
                text = label,
                style = TallyTheme.typography.numericSmall,
                color = colors.textLo,
                modifier = Modifier.padding(top = TallyTheme.spacing.xs),
            )
        }
    }
}

@Composable
private fun CategoryRow(
    state: AddUiState,
    onClick: () -> Unit,
) {
    val category = state.categories.firstOrNull { it.id == state.selectedCategoryId }
    FieldRow(label = "Category", onClick = onClick, onClickLabel = "Change the category") {
        TCatDot(color = categoryColor(category?.colorIndex))
        FieldValue(category?.name ?: "Uncategorised")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChoices(
    state: AddUiState,
    onSelect: (String) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = CHOICE_MARGIN).padding(bottom = TallyTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.xs),
    ) {
        state.categories.forEach { category ->
            Choice(
                label = category.name,
                selected = category.id == state.selectedCategoryId,
                onClick = { onSelect(category.id) },
                dot = categoryColor(category.colorIndex),
            )
        }
    }
}

/** "What was your share?" for an Eating out payment: the share, then four quick ways to set it. */
@Composable
private fun ShareRows(
    state: AddUiState,
    onChoice: (ShareChoice) -> Unit,
    onType: () -> Unit,
) {
    val waiting = state.shareChoice == ShareChoice.Custom && state.customSharePence == null
    Column {
        FieldRow(label = "Your share", onClick = onType, onClickLabel = "Type your share") {
            if (waiting) {
                TText(text = "Type it below", style = TallyTheme.typography.bodyStrong, color = TallyTheme.colors.textLo)
            } else {
                TNum(amount = state.myShare ?: state.amount)
            }
        }
        Row(modifier = Modifier.padding(horizontal = CHOICE_MARGIN).padding(bottom = TallyTheme.spacing.sm)) {
            ShareChoice.entries.forEach { choice ->
                Choice(label = choice.label, selected = state.shareChoice == choice, onClick = { onChoice(choice) })
            }
        }
    }
}

/** Save, and for a saved payment the two quiet actions. Save shows only when there is something to save. */
@Composable
private fun SheetActions(
    state: AddUiState,
    actions: AddActions,
) {
    val colors = TallyTheme.colors
    Column(modifier = Modifier.padding(horizontal = TallyTheme.spacing.screenPadding)) {
        Reveal(visible = !state.isEditing || state.hasChanges) {
            TButton(
                text = if (state.isEditing) "Save changes" else "Save payment",
                onClick = actions.onSave,
                enabled = state.canSave,
                modifier = Modifier.fillMaxWidth().padding(top = TallyTheme.spacing.lg),
            )
        }
        if (state.isEditing) {
            Row(modifier = Modifier.fillMaxWidth().padding(top = TallyTheme.spacing.lg)) {
                SheetAction(label = "Duplicate", color = colors.textMid, onClick = actions.onDuplicate)
                SheetAction(label = "Delete payment", color = colors.danger, onClick = actions.onDelete)
            }
        }
    }
}

@Composable
private fun RowScope.SheetAction(
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .weight(1f)
                .clip(TallyTheme.shapes.pill)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 54.dp),
        contentAlignment = Alignment.Center,
    ) {
        TText(text = label, style = TallyTheme.typography.bodyStrong, color = color)
    }
}

/** One fact about the payment: a quiet name on the left, its value on the right. */
@Composable
private fun FieldRow(
    label: String,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    value: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClickLabel = onClickLabel,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                )
                .heightIn(min = FIELD_HEIGHT)
                .padding(horizontal = TallyTheme.spacing.screenPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        TText(text = label, color = TallyTheme.colors.textMid)
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            content = value,
        )
    }
}

@Composable
private fun FieldValue(text: String) {
    TText(text = text, style = TallyTheme.typography.numericMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** One option of a set. The chosen one is filled; the others have no box. */
@Composable
private fun Choice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    dot: Color? = null,
) {
    val colors = TallyTheme.colors
    Row(
        modifier =
            Modifier
                .height(TallyTheme.spacing.minTouchTarget)
                .clip(TallyTheme.shapes.pill)
                .background(if (selected) colors.bg2 else Color.Transparent)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = CHOICE_PADDING),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.sm),
    ) {
        if (dot != null) TCatDot(color = dot)
        TText(
            text = label,
            style = TallyTheme.typography.label,
            color = if (selected) colors.textHi else colors.textMid,
            maxLines = 1,
        )
    }
}

/** Opens and closes a part of the sheet, so the rows below move instead of jumping. */
@Composable
private fun Reveal(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(TallyMotion.standard()) + fadeIn(TallyMotion.standard()),
        exit = shrinkVertically(TallyMotion.standard()) + fadeOut(TallyMotion.standard()),
    ) { content() }
}

/** Holds the sheet open for the moment a saved payment takes to load. */
private val LOADING_HEIGHT = 480.dp
private val FIELD_HEIGHT = 54.dp
private val CHOICE_PADDING = 14.dp

/** With [CHOICE_PADDING] it lines the first option's text up with the 20 dp side margin. */
private val CHOICE_MARGIN = 6.dp
