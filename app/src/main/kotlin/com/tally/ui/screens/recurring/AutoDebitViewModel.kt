package com.tally.ui.screens.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.domain.autodebit.RecordAutoDebits
import com.tally.domain.category.MerchantRuleStore
import com.tally.domain.category.suggestCategory
import com.tally.domain.insight.lengthOfMonth
import com.tally.domain.model.AutoDebit
import com.tally.domain.model.Category
import com.tally.domain.repo.AutoDebitRepository
import com.tally.domain.repo.CategoryRepository
import com.tally.ui.model.AmountKey
import com.tally.ui.model.AmountTyping
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/**
 * State for the recurring payment form. [saved] is the payment as it was loaded, or null for a new one.
 *
 * @property typing the half of the amount, pounds or pence, that the keypad changes.
 * @property month the month of a yearly payment. It is kept, but not saved, while [yearly] is off.
 * @property categoryChosen true once the user picks a category. Until then it follows the name.
 */
data class AutoDebitUiState(
    val amountPence: Long = 0,
    val typing: AmountTyping = AmountTyping(),
    val name: String = "",
    val yearly: Boolean = false,
    val day: Int? = null,
    val month: Int? = null,
    val categoryId: String? = null,
    val categoryChosen: Boolean = false,
    val paysCard: Boolean = false,
    val categories: List<Category> = emptyList(),
    val saved: AutoDebit? = null,
    val saving: Boolean = false,
) {
    val isEditing: Boolean get() = saved != null
    val category: Category? get() = categories.find { it.id == categoryId }

    val hasChanges: Boolean
        get() =
            saved != null &&
                (
                    amountPence != saved.amount.value || name.trim() != saved.name || !hasScheduleOf(saved) ||
                        paysCard != saved.paysCard || categoryToSave != saved.categoryId
                )

    val monthToSave: Int? get() = month.takeIf { yearly }

    fun hasScheduleOf(debit: AutoDebit): Boolean = day == debit.day && monthToSave == debit.month

    /** A card bill is not spending, so it has no category. */
    val categoryToSave: String? get() = categoryId.takeUnless { paysCard }

    val canSave: Boolean get() = amountPence > 0 && name.isNotBlank() && day != null && (!yearly || month != null) && !saving
}

/** The most days that [month] can have. */
internal fun daysIn(month: Int): Int = LocalDate(LEAP_YEAR, month, 1).lengthOfMonth()

private const val LEAP_YEAR = 2024

/** Drives the form that adds, changes or deletes one recurring payment. */
@HiltViewModel
class AutoDebitViewModel
    @Inject
    constructor(
        private val autoDebitRepository: AutoDebitRepository,
        categoryRepository: CategoryRepository,
        private val merchantRuleStore: MerchantRuleStore,
        private val recordAutoDebits: RecordAutoDebits,
        private val clock: Clock,
    ) : ViewModel() {
        private val state = MutableStateFlow(AutoDebitUiState())
        val uiState = state.asStateFlow()

        private var learnedRules: Map<String, String> = emptyMap()
        private var started = false

        init {
            viewModelScope.launch { categoryRepository.observeAll().collect { rows -> state.update { it.copy(categories = rows) } } }
            viewModelScope.launch { merchantRuleStore.rules.collect { learnedRules = it } }
        }

        /** Loads the recurring payment [editingId], or leaves the form empty. Only the first call counts. */
        fun start(
            editingId: String?,
            onMissing: () -> Unit = {},
        ) {
            if (started) return
            started = true
            if (editingId == null) return
            viewModelScope.launch {
                val debit = autoDebitRepository.observeAutoDebits().first().find { it.id == editingId } ?: return@launch onMissing()
                state.update {
                    it.copy(
                        amountPence = debit.amount.value,
                        name = debit.name,
                        day = debit.day,
                        month = debit.month,
                        yearly = debit.month != null,
                        categoryId = debit.categoryId,
                        categoryChosen = true,
                        paysCard = debit.paysCard,
                        saved = debit,
                    )
                }
            }
        }

        fun onAmountKey(key: AmountKey) =
            state.update {
                val (amount, typing) = it.typing.press(key, it.amountPence)
                it.copy(amountPence = amount, typing = typing)
            }

        fun onName(name: String) =
            state.update {
                val category = if (it.categoryChosen) it.categoryId else suggestCategory(name, it.categories, learnedRules)
                it.copy(name = name, categoryId = category)
            }

        fun onDay(day: Int) = state.update { it.copy(day = day) }

        fun onMonth(month: Int) =
            state.update {
                // 31 is not a day of April.
                it.copy(month = month, day = it.day?.coerceAtMost(daysIn(month)))
            }

        fun onYearly(yearly: Boolean) = state.update { it.copy(yearly = yearly) }

        fun onCategory(id: String) = state.update { it.copy(categoryId = id, categoryChosen = true) }

        fun onPaysCard(paysCard: Boolean) = state.update { it.copy(paysCard = paysCard) }

        fun save(onSaved: () -> Unit) {
            val form = state.value
            val day = form.day
            if (!form.canSave || day == null) return
            state.update { it.copy(saving = true) }
            val today = clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            viewModelScope.launch {
                autoDebitRepository.saveAutoDebit(
                    AutoDebit(
                        id = form.saved?.id.orEmpty(),
                        name = form.name.trim(),
                        amount = Pence(form.amountPence),
                        day = day,
                        month = form.monthToSave,
                        accountId = form.saved?.accountId,
                        categoryId = form.categoryToSave,
                        paysCard = form.paysCard,
                        // A new day or frequency counts from today, so it never adds payments in the past.
                        startsOn = form.saved?.takeIf(form::hasScheduleOf)?.startsOn ?: today,
                    ),
                )
                // It can be due today.
                recordAutoDebits()
                onSaved()
            }
        }

        fun delete(onDone: () -> Unit) {
            val id = state.value.saved?.id ?: return
            if (state.value.saving) return
            state.update { it.copy(saving = true) }
            viewModelScope.launch {
                autoDebitRepository.deleteAutoDebit(id)
                onDone()
            }
        }
    }
