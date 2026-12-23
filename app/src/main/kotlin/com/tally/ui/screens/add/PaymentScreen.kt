package com.tally.ui.screens.add

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.core.money.Pence
import com.tally.domain.model.Category
import com.tally.ui.components.TButton
import com.tally.ui.components.TButtonKind
import com.tally.ui.components.TCard
import com.tally.ui.components.TCategoryTile
import com.tally.ui.components.TChevron
import com.tally.ui.components.TChoiceBar
import com.tally.ui.components.TFitText
import com.tally.ui.components.TGroupTitle
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TKeypad
import com.tally.ui.components.TNum
import com.tally.ui.components.TNumSize
import com.tally.ui.components.TPick
import com.tally.ui.components.TRow
import com.tally.ui.components.TScreenTitle
import com.tally.ui.components.TSheet
import com.tally.ui.components.TText
import com.tally.ui.components.TTextField
import com.tally.ui.components.TTileSize
import com.tally.ui.model.inWords
import com.tally.ui.model.label
import com.tally.ui.theme.TallyTheme
import kotlinx.coroutines.flow.map

/** Everything the screen can ask of its ViewModel, so [PaymentContent] can be drawn without one. */
internal data class PaymentActions(
    val onClose: () -> Unit = {},
    val onMerchantChange: (String) -> Unit = {},
    val onNoteChange: (String) -> Unit = {},
    val onCategorySelected: (String) -> Unit = {},
    val onShareChoice: (ShareChoice) -> Unit = {},
    val onFieldSelected: (AmountField) -> Unit = {},
    val onDigit: (Int) -> Unit = {},
    val onDoubleZero: () -> Unit = {},
    val onBackspace: () -> Unit = {},
    val onDateSelected: (Long) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDuplicate: () -> Unit = {},
    val onDelete: () -> Unit = {},
)

/**
 * One payment, on its own screen. With no [editingId] it adds a payment: the keypad
 * is ready and the category follows the shop. With one it shows that payment, and
 * tapping any line changes it. Eating out also asks for the user's share.
 */
@Composable
fun PaymentScreen(
    editingId: String?,
    onClose: () -> Unit,
    onDeleted: (DeletedPayment) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.start(editingId, onMissing = onClose) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var askToSave by rememberSaveable { mutableStateOf(false) }

    fun close() {
        if (state.hasChanges && !state.saving) askToSave = true else onClose()
    }
    BackHandler(enabled = state.hasChanges) { close() }
    PaymentContent(
        state = state,
        // A saved payment shows only once it is loaded, so the empty form never flashes first.
        loading = state.editingId != editingId,
        actions =
            PaymentActions(
                onClose = ::close,
                onMerchantChange = viewModel::onMerchantChange,
                onNoteChange = viewModel::onNoteChange,
                onCategorySelected = viewModel::onCategorySelected,
                onShareChoice = viewModel::onShareChoice,
                onFieldSelected = viewModel::onFieldSelected,
                onDigit = viewModel::onDigit,
                onDoubleZero = viewModel::onDoubleZero,
                onBackspace = viewModel::onBackspace,
                onDateSelected = viewModel::onDateSelected,
                onSave = { viewModel.save(onSaved = onClose) },
                onDuplicate = { viewModel.duplicate(onDone = onClose) },
                onDelete = {
                    viewModel.delete {
                        onDeleted(it)
                        onClose()
                    }
                },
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
}

/** What is open over the screen. Only one thing at a time. */
private enum class Picker { Category, Date, Note }

@Composable
internal fun PaymentContent(
    state: AddUiState,
    actions: PaymentActions,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    keypadOpen: Boolean = !state.isEditing,
) {
    val spacing = TallyTheme.spacing
    var keypad by remember(state.isEditing) { mutableStateOf(keypadOpen) }
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    val focus = LocalFocusManager.current
    // The keypad and the on-screen keyboard never show together.
    val hideKeypadOnFocus = Modifier.onFocusChanged { if (it.isFocused) keypad = false }

    fun type(field: AmountField) {
        focus.clearFocus()
        actions.onFieldSelected(field)
        keypad = true
    }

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
        TScreenTitle(title = if (state.isEditing || loading) "Payment" else "Add a payment") {
            TIconButton(icon = TIcons.Close, contentDescription = "Close", onClick = actions.onClose)
        }
        if (loading) return@Column
        Column(
            modifier = Modifier.weight(1f).clip(TallyTheme.shapes.card).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.block),
        ) {
            AmountCard(state = state, onType = { type(AmountField.Total) }, onMerchantChange = actions.onMerchantChange, hideKeypadOnFocus)
            Details(state = state, onOpen = ::open, onMerchantChange = actions.onMerchantChange, fieldModifier = hideKeypadOnFocus)
            if (state.asksForShare) {
                Share(
                    state = state,
                    onChoice = {
                        actions.onShareChoice(it)
                        if (it == ShareChoice.Custom) type(AmountField.Share)
                    },
                )
            }
            if (state.isEditing && !state.hasChanges && !keypad) SavedPaymentButtons(actions)
        }
        if (keypad) {
            TKeypad(onDigit = actions.onDigit, onDoubleZero = actions.onDoubleZero, onBackspace = actions.onBackspace)
        }
        if (!state.isEditing || state.hasChanges) {
            TButton(text = "Save", onClick = actions.onSave, enabled = state.canSave, modifier = Modifier.fillMaxWidth())
        }
    }
    picker?.let { PaymentPicker(picker = it, state = state, actions = actions, onDismiss = { picker = null }) }
}

/**
 * The amount, which the keypad types into. While the user types their own share, the
 * card shows that instead, so it always shows what the keypad changes.
 */
@Composable
private fun AmountCard(
    state: AddUiState,
    onType: () -> Unit,
    onMerchantChange: (String) -> Unit,
    fieldModifier: Modifier,
) {
    val typingShare = state.asksForShare && state.activeField == AmountField.Share
    TCard {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Change the amount", onClick = onType)
                    .padding(horizontal = TallyTheme.spacing.inner, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                when {
                    typingShare -> TNum(amount = Pence(state.customSharePence ?: 0L), size = TNumSize.Large)
                    state.awaitingRate && state.amountPence == 0L ->
                        TFitText(text = state.original?.format().orEmpty(), style = TallyTheme.typography.amountLarge)
                    else -> TNum(amount = state.amount, size = TNumSize.Large)
                }
                when {
                    typingShare -> TText(text = "Your share of ${state.amount.inWords()}", color = TallyTheme.colors.mid)
                    state.isEditing ->
                        TTextField(
                            value = state.merchant,
                            onValueChange = onMerchantChange,
                            label = "Shop",
                            placeholder = "Shop or person",
                            modifier = Modifier.asTallAsItsText().then(fieldModifier).fillMaxWidth(),
                        )
                }
            }
            if (state.isEditing) TCategoryTile(colorIndex = state.category?.colorIndex, size = TTileSize.Amount)
        }
    }
}

/** Lays a text field out at the height of its text. Its 44 dp hit area stays, and reaches into the space around it. */
@Composable
private fun Modifier.asTallAsItsText(): Modifier {
    val lineHeight = TallyTheme.typography.row.lineHeight
    return layout { measurable, constraints ->
        val field = measurable.measure(constraints)
        val spare = ((field.height - lineHeight.roundToPx()) / 2).coerceAtLeast(0)
        layout(field.width, field.height - 2 * spare) { field.place(0, -spare) }
    }
}

/** The facts about the payment, one to a line. A line with a chevron can be changed. */
@Composable
private fun Details(
    state: AddUiState,
    onOpen: (Picker) -> Unit,
    onMerchantChange: (String) -> Unit,
    fieldModifier: Modifier,
) {
    TCard {
        if (!state.isEditing) ShopLine(state = state, onMerchantChange = onMerchantChange, fieldModifier = fieldModifier)
        DetailLine(label = "Category", value = state.category?.name, prompt = "Choose", onClick = { onOpen(Picker.Category) })
        state.originalLabel?.let { DetailLine(label = "Charged", value = it, onClick = null) }
        if (state.isEditing) DetailLine(label = "Paid from", value = state.source.label, onClick = null)
        DetailLine(label = "Date", value = state.occurredAtLabel, onClick = { onOpen(Picker.Date) })
        if (state.isEditing) DetailLine(label = "Note", value = state.note.ifBlank { null }, onClick = { onOpen(Picker.Note) })
    }
}

/** One fact. With no [value], [prompt] offers to give one. */
@Composable
private fun DetailLine(
    label: String,
    value: String?,
    onClick: (() -> Unit)?,
    prompt: String = "Add",
) {
    val colors = TallyTheme.colors
    TRow(
        title = label,
        titleColor = colors.mid,
        // Null keeps the chevron's space, so every value ends on the same line.
        chevron = if (onClick != null) true else null,
        onClick = onClick,
        onClickLabel = "Change",
    ) {
        TText(
            text = value ?: prompt,
            style = TallyTheme.typography.row,
            color = if (value != null) colors.ink else colors.onTint,
            textAlign = TextAlign.End,
            maxLines = 2,
        )
    }
}

/** The shop of a new payment. The user types here, so the line is a field. A tap anywhere on it starts typing. */
@Composable
private fun ShopLine(
    state: AddUiState,
    onMerchantChange: (String) -> Unit,
    fieldModifier: Modifier,
) {
    val focus = remember { FocusRequester() }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(interactionSource = null, indication = null) { focus.requestFocus() }
                .heightIn(min = TallyTheme.spacing.rowHeight)
                .padding(horizontal = TallyTheme.spacing.inner),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap),
    ) {
        TText(text = "Shop", style = TallyTheme.typography.row, color = TallyTheme.colors.mid)
        TTextField(
            value = state.merchant,
            onValueChange = onMerchantChange,
            label = "Shop",
            placeholder = "Shop or person",
            alignEnd = true,
            modifier = fieldModifier.weight(1f).focusRequester(focus),
        )
        TChevron()
    }
}

/** "What was your share?" for an Eating out payment. */
@Composable
private fun Share(
    state: AddUiState,
    onChoice: (ShareChoice) -> Unit,
) {
    Column {
        TGroupTitle(title = "Your share") {
            TNum(amount = state.myShare ?: state.amount, color = TallyTheme.colors.mid)
        }
        TChoiceBar(
            options = ShareChoice.entries.map { it.label },
            selectedIndex = state.shareChoice.ordinal,
            onSelect = { onChoice(ShareChoice.entries[it]) },
        )
    }
}

@Composable
private fun SavedPaymentButtons(actions: PaymentActions) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap)) {
        TButton(text = "Add again", onClick = actions.onDuplicate, kind = TButtonKind.Soft, modifier = Modifier.weight(1f))
        TButton(text = "Delete", onClick = actions.onDelete, kind = TButtonKind.Bad, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PaymentPicker(
    picker: Picker,
    state: AddUiState,
    actions: PaymentActions,
    onDismiss: () -> Unit,
) {
    when (picker) {
        Picker.Category ->
            TSheet(title = "Category", onDismiss = onDismiss) { close ->
                CategoryList(categories = state.categories, selectedId = state.selectedCategoryId) {
                    actions.onCategorySelected(it)
                    close()
                }
            }
        Picker.Date -> DateDialog(initialMillis = state.occurredAtMillis, onPick = actions.onDateSelected, onDismiss = onDismiss)
        Picker.Note ->
            TSheet(title = "Note", onDismiss = onDismiss) { close ->
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                TCard {
                    TTextField(
                        value = state.note,
                        onValueChange = actions.onNoteChange,
                        label = "Note",
                        placeholder = "What was it for?",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = TallyTheme.spacing.inner).focusRequester(focus),
                    )
                }
                TButton(text = "Done", onClick = close, modifier = Modifier.fillMaxWidth())
            }
    }
}

/** Every category with its tile, the chosen one ticked. */
@Composable
internal fun CategoryList(
    categories: List<Category>,
    selectedId: String?,
    onPick: (String) -> Unit,
) {
    TCard {
        categories.forEach { category ->
            TPick(
                text = category.name,
                selected = category.id == selectedId,
                onClick = { onPick(category.id) },
                tile = { TCategoryTile(category.colorIndex) },
            )
        }
    }
}
