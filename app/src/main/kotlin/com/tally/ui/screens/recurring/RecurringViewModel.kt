package com.tally.ui.screens.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.domain.model.AutoDebit
import com.tally.domain.model.Category
import com.tally.domain.repo.AutoDebitRepository
import com.tally.domain.repo.CategoryRepository
import com.tally.ui.model.dayLabel
import com.tally.ui.model.shortDate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/** One recurring payment. [next] is the day it is due. */
data class RecurringRow(
    val id: String,
    val name: String,
    val amount: Pence,
    val colorIndex: Int?,
    val paysCard: Boolean,
    val next: String,
)

/** The payments that come equally often, the soonest first. */
data class RecurringGroup(
    val title: String,
    val rows: List<RecurringRow>,
)

/**
 * State for the Recurring tab.
 *
 * @property dueSoon what leaves in the next 30 days. Each payment counts at most once.
 * @property groups "Every month", then "Every year". A group with no payment is left out.
 */
data class RecurringUiState(
    val dueSoon: Pence = Pence.ZERO,
    val groups: List<RecurringGroup> = emptyList(),
    val loaded: Boolean = false,
)

/** Days to look ahead. A monthly payment always falls in it once, because no month is longer than 31 days. */
private const val SOON_DAYS = 30

/** Builds [RecurringUiState] for [today]. Pure, so it is unit-tested directly. */
internal fun recurringState(
    autoDebits: List<AutoDebit>,
    categories: List<Category>,
    today: LocalDate,
): RecurringUiState {
    val dated = autoDebits.map { it to it.nextDate(today) }.sortedBy { it.second }
    val horizon = today.plus(SOON_DAYS, DateTimeUnit.DAY)
    val (yearly, monthly) = dated.partition { it.first.month != null }

    fun group(
        title: String,
        payments: List<Pair<AutoDebit, LocalDate>>,
    ) = RecurringGroup(
        title = title,
        rows =
            payments.map { (debit, next) ->
                RecurringRow(
                    id = debit.id,
                    name = debit.name,
                    amount = debit.amount,
                    colorIndex = categories.find { it.id == debit.categoryId }?.colorIndex,
                    paysCard = debit.paysCard,
                    // A monthly one is never more than a month away, so its year says nothing.
                    next = if (debit.month == null && next != today) shortDate(next) else dayLabel(next, today),
                )
            },
    )
    return RecurringUiState(
        dueSoon = Pence(dated.filter { it.second <= horizon }.sumOf { it.first.amount.value }),
        groups = listOf(group("Every month", monthly), group("Every year", yearly)).filter { it.rows.isNotEmpty() },
        loaded = true,
    )
}

/** Observes the recurring payments. [onResume] re-reads the date after midnight. */
@HiltViewModel
class RecurringViewModel
    @Inject
    constructor(
        autoDebitRepository: AutoDebitRepository,
        categoryRepository: CategoryRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val timeZone = TimeZone.currentSystemDefault()
        private val today = MutableStateFlow(clock.now().toLocalDateTime(timeZone).date)

        fun onResume() {
            today.value = clock.now().toLocalDateTime(timeZone).date
        }

        val uiState: StateFlow<RecurringUiState> =
            combine(autoDebitRepository.observeAutoDebits(), categoryRepository.observeAll(), today, ::recurringState)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecurringUiState())
    }
