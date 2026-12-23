package com.tally.ui.screens.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Money
import com.tally.core.money.Pence
import com.tally.core.money.format
import com.tally.core.time.Clock
import com.tally.domain.category.MerchantRuleStore
import com.tally.domain.category.normaliseMerchant
import com.tally.domain.category.suggestCategory
import com.tally.domain.insight.isEatingOut
import com.tally.domain.model.Category
import com.tally.domain.model.NewTransaction
import com.tally.domain.model.TransactionSource
import com.tally.domain.repo.CategoryRepository
import com.tally.domain.repo.TransactionRepository
import com.tally.ui.model.AmountKey
import com.tally.ui.model.AmountTyping
import com.tally.ui.model.dayLabel
import com.tally.ui.model.timeLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import java.math.BigDecimal
import javax.inject.Inject

/** How much of an eating-out bill was the user's own. */
enum class ShareChoice(val label: String) {
    All("All"),
    Half("Half"),
    Third("Third"),
    Custom("Other"),
}

/** A payment that was just deleted: [message] names it, and [id] is what brings it back. */
data class DeletedPayment(
    val id: String,
    val message: String,
)

/** Which figure the keypad is typing into. */
enum class AmountField { Total, Share }

/**
 * State for the payment screen.
 *
 * [typing] is the half of the amount, pounds or pence, that the keypad changes. [occurredAtMillis] is the editable
 * transaction date (defaults to now for a new entry, or the original on edit),
 * shown as [occurredAtLabel]. [canSave] gates Save; [editingId] non-null means
 * edit mode (which adds Delete and "Add again").
 *
 * For an Eating out entry the screen also asks for the user's share
 * ([asksForShare]). [myShare] is the resolved figure that is saved. It is null
 * for every other category, and when the whole bill was the user's own.
 * [source] is kept from the loaded transaction, so editing an auto-captured
 * payment does not turn it into a manual one.
 *
 * [original] is what was charged, for a payment in another currency, and
 * [gbpRate] is the rate that gave the GBP amount. A payment that still waits for
 * a rate ([awaitingRate]) can be saved without a GBP amount.
 *
 * [saved] is the entry as it was loaded, so the screen offers to save only when
 * something changed ([hasChanges]).
 */
data class AddUiState(
    val amountPence: Long = 0L,
    val merchant: String = "",
    val note: String = "",
    val selectedCategoryId: String? = null,
    val categories: List<Category> = emptyList(),
    val categoryManuallySet: Boolean = false,
    val occurredAtMillis: Long = 0L,
    val occurredAtLabel: String = "Today",
    val editingId: String? = null,
    val saving: Boolean = false,
    val source: TransactionSource = TransactionSource.MANUAL,
    val shareChoice: ShareChoice = ShareChoice.All,
    val customSharePence: Long? = null,
    val activeField: AmountField = AmountField.Total,
    val typing: AmountTyping = AmountTyping(),
    val original: Money? = null,
    val gbpRate: BigDecimal? = null,
    val awaitingRate: Boolean = false,
    val saved: NewTransaction? = null,
) {
    val amount: Pence get() = Pence(amountPence)
    val isEditing: Boolean get() = editingId != null

    val category: Category? get() = categories.firstOrNull { it.id == selectedCategoryId }

    /** True when the chosen category is Eating out, so the share question shows. */
    val asksForShare: Boolean get() = category?.isEatingOut == true

    /** The user's share to save, or null when the whole amount is theirs (or it was not asked). */
    val myShare: Pence?
        get() {
            if (!asksForShare || amountPence <= 0) return null
            return when (shareChoice) {
                ShareChoice.All -> null
                ShareChoice.Half -> amount.splitEvenly(2).first()
                ShareChoice.Third -> amount.splitEvenly(3).first()
                ShareChoice.Custom -> customSharePence?.let { Pence(it.coerceAtMost(amountPence)) }
            }
        }

    private val customShareMissing: Boolean
        get() = asksForShare && shareChoice == ShareChoice.Custom && customSharePence == null

    /** The line under the amount for a foreign payment, or null for a GBP one. */
    val originalLabel: String?
        get() {
            val charged = original?.format() ?: return null
            return when {
                gbpRate != null -> "$charged at ${gbpRate.toPlainString()}"
                awaitingRate -> "$charged, GBP to follow"
                else -> charged
            }
        }

    /** The entry as it would be saved now. */
    fun toDraft(): NewTransaction =
        NewTransaction(
            amount = amount,
            merchant = merchant.trim(),
            occurredAt = Instant.fromEpochMilliseconds(occurredAtMillis),
            note = note.trim().ifBlank { null },
            categoryId = selectedCategoryId,
            source = source,
            myShare = myShare,
        )

    val hasChanges: Boolean get() = saved != null && saved != toDraft()

    val canSave: Boolean get() = (amountPence > 0 || awaitingRate) && merchant.isNotBlank() && !saving && !customShareMissing
}

/**
 * Drives the payment screen: keypad amount, auto-suggested category (learned then
 * bundled, taught on save), an editable date, and edit/delete/duplicate.
 */
@HiltViewModel
class AddViewModel
    @Inject
    constructor(
        private val transactionRepository: TransactionRepository,
        categoryRepository: CategoryRepository,
        private val merchantRuleStore: MerchantRuleStore,
        private val clock: Clock,
    ) : ViewModel() {
        private val timeZone = TimeZone.currentSystemDefault()
        private val _uiState = MutableStateFlow(AddUiState())
        val uiState = _uiState.asStateFlow()

        private var learnedRules: Map<String, String> = emptyMap()

        init {
            val now = clock.nowMillis()
            _uiState.update { it.copy(occurredAtMillis = now, occurredAtLabel = labelFor(now, withTime = false)) }
            viewModelScope.launch {
                categoryRepository.observeAll().collect { categories ->
                    _uiState.update { state ->
                        state.copy(
                            categories = categories,
                            // A saved payment with no category stays that way until the user picks one.
                            selectedCategoryId = state.selectedCategoryId ?: categories.firstOrNull()?.id.takeUnless { state.isEditing },
                        )
                    }
                }
            }
            viewModelScope.launch {
                merchantRuleStore.rules.collect { learnedRules = it }
            }
        }

        private var started = false

        /**
         * Loads the payment [editingId], or leaves the form empty for a new one when it is
         * null. Only the first call counts, so turning the phone keeps what the user typed.
         * Calls [onMissing] when that payment was deleted, for example from an old notification.
         */
        fun start(
            editingId: String?,
            onMissing: () -> Unit = {},
        ) {
            if (started) return
            started = true
            if (editingId == null) return
            viewModelScope.launch {
                val transaction = transactionRepository.findById(editingId) ?: return@launch onMissing()
                val millis = transaction.occurredAt.toEpochMilliseconds()
                val (choice, custom) = shareStateFor(transaction.amount, transaction.myShare)
                _uiState.update { state ->
                    state.copy(
                        amountPence = transaction.amount.value,
                        merchant = transaction.merchant,
                        note = transaction.note.orEmpty(),
                        selectedCategoryId = transaction.categoryId,
                        categoryManuallySet = true,
                        occurredAtMillis = millis,
                        // A recurring payment has a day only, so it shows no time.
                        occurredAtLabel = labelFor(millis, withTime = transaction.source != TransactionSource.AUTO_DEBIT),
                        editingId = editingId,
                        saving = false,
                        source = transaction.source,
                        original = transaction.original,
                        gbpRate = transaction.gbpRate,
                        awaitingRate = transaction.awaitingRate,
                        shareChoice = choice,
                        customSharePence = custom,
                        activeField = AmountField.Total,
                        saved =
                            NewTransaction(
                                amount = transaction.amount,
                                merchant = transaction.merchant,
                                occurredAt = Instant.fromEpochMilliseconds(millis),
                                note = transaction.note,
                                categoryId = transaction.categoryId,
                                source = transaction.source,
                                myShare = transaction.myShare.takeIf { transaction.isShared },
                            ),
                    )
                }
            }
        }

        /** Applies one key to the figure the keypad is typing into: the total or the custom share. */
        fun onAmountKey(key: AmountKey) =
            _uiState.update { state ->
                if (state.asksForShare && state.activeField == AmountField.Share) {
                    val (share, typing) = state.typing.press(key, state.customSharePence ?: 0L)
                    // Only a digit makes a share. "." on an empty one leaves it empty.
                    val typed = share.takeIf { key is AmountKey.Digit || state.customSharePence != null }
                    state.copy(customSharePence = typed, typing = typing)
                } else {
                    val (amount, typing) = state.typing.press(key, state.amountPence)
                    state.copy(amountPence = amount, typing = typing)
                }
            }

        /** Picks how the bill was split. Custom hands the keypad to the share figure. */
        fun onShareChoice(choice: ShareChoice) {
            _uiState.update {
                it.copy(
                    shareChoice = choice,
                    activeField = if (choice == ShareChoice.Custom) AmountField.Share else AmountField.Total,
                    typing = AmountTyping(),
                )
            }
        }

        /** Points the keypad at the total or at the share. Choosing the share implies Custom. */
        fun onFieldSelected(field: AmountField) {
            _uiState.update {
                if (field == AmountField.Share && it.asksForShare) {
                    it.copy(shareChoice = ShareChoice.Custom, activeField = AmountField.Share, typing = AmountTyping())
                } else {
                    it.copy(activeField = AmountField.Total, typing = AmountTyping())
                }
            }
        }

        fun onMerchantChange(value: String) {
            _uiState.update { state ->
                val suggestion =
                    if (state.categoryManuallySet) {
                        state.selectedCategoryId
                    } else {
                        suggestCategory(value, state.categories, learnedRules)
                            ?: state.categories.firstOrNull()?.id
                    }
                state.copy(merchant = value, selectedCategoryId = suggestion)
            }
        }

        fun onNoteChange(value: String) {
            _uiState.update { it.copy(note = value) }
        }

        fun onCategorySelected(categoryId: String) {
            _uiState.update { it.copy(selectedCategoryId = categoryId, categoryManuallySet = true) }
        }

        /**
         * Apply a date from the Material date picker (which reports the picked day
         * as UTC midnight). Keeps the current time-of-day so ordering within a day
         * is preserved.
         */
        fun onDateSelected(utcMidnightMillis: Long) {
            val pickedDate = Instant.fromEpochMilliseconds(utcMidnightMillis).toLocalDateTime(TimeZone.UTC).date
            val currentTime = Instant.fromEpochMilliseconds(_uiState.value.occurredAtMillis).toLocalDateTime(timeZone).time
            val combined = LocalDateTime(pickedDate, currentTime).toInstant(timeZone).toEpochMilliseconds()
            _uiState.update {
                it.copy(
                    occurredAtMillis = combined,
                    occurredAtLabel = labelFor(combined, withTime = it.isEditing && it.source != TransactionSource.AUTO_DEBIT),
                )
            }
        }

        fun save(onSaved: () -> Unit) {
            val state = _uiState.value
            if (!state.canSave) return
            _uiState.update { it.copy(saving = true) }
            viewModelScope.launch {
                val draft = state.toDraft()
                val editingId = state.editingId
                if (editingId != null) {
                    transactionRepository.update(editingId, draft)
                } else {
                    transactionRepository.add(draft)
                }
                draft.categoryId?.let { merchantRuleStore.learn(normaliseMerchant(draft.merchant), it) }
                onSaved()
            }
        }

        /** Deletes the payment. [onDone] gets what the undo message needs. */
        fun delete(onDone: (DeletedPayment) -> Unit) {
            val state = _uiState.value
            val editingId = state.editingId ?: return
            if (state.saving) return
            _uiState.update { it.copy(saving = true) }
            viewModelScope.launch {
                transactionRepository.softDelete(editingId)
                val saved = state.saved
                val charged = if (state.awaitingRate) state.original?.format() else null
                onDone(DeletedPayment(editingId, "${saved?.merchant}, ${charged ?: saved?.amount?.format()} deleted"))
            }
        }

        /** Create a fresh copy of the current entry, dated now. */
        fun duplicate(onDone: () -> Unit) {
            val state = _uiState.value
            val merchant = state.merchant.trim()
            if (state.amountPence <= 0 || merchant.isBlank() || state.saving) return
            _uiState.update { it.copy(saving = true) }
            viewModelScope.launch {
                transactionRepository.add(
                    NewTransaction(
                        amount = state.amount,
                        merchant = merchant,
                        occurredAt = clock.now(),
                        note = state.note.trim().ifBlank { null },
                        categoryId = state.selectedCategoryId,
                        source = TransactionSource.MANUAL,
                        myShare = state.myShare,
                        original = state.original,
                    ),
                )
                onDone()
            }
        }

        /** Maps a saved share back onto the sheet's choices, so editing shows what was set. */
        private fun shareStateFor(
            amount: Pence,
            myShare: Pence?,
        ): Pair<ShareChoice, Long?> =
            when {
                myShare == null || amount.value <= 0 || myShare >= amount -> ShareChoice.All to null
                myShare == amount.splitEvenly(2).first() -> ShareChoice.Half to null
                myShare == amount.splitEvenly(3).first() -> ShareChoice.Third to null
                else -> ShareChoice.Custom to myShare.value
            }

        /** "Today" for a new payment, "Today, 21:08" for a saved one. */
        private fun labelFor(
            millis: Long,
            withTime: Boolean,
        ): String {
            val instant = Instant.fromEpochMilliseconds(millis)
            val today = clock.now().toLocalDateTime(timeZone).date
            val day = dayLabel(instant.toLocalDateTime(timeZone).date, today)
            return if (withTime) "$day, ${instant.timeLabel(timeZone)}" else day
        }
    }
