package com.tally.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.domain.insight.DatedTransaction
import com.tally.domain.insight.firstOfMonth
import com.tally.domain.insight.inMonth
import com.tally.domain.insight.total
import com.tally.domain.model.Category
import com.tally.domain.model.Transaction
import com.tally.domain.repo.CategoryRepository
import com.tally.domain.repo.TransactionRepository
import com.tally.ui.components.TransactionRowUi
import com.tally.ui.model.comparison
import com.tally.ui.model.dayLabel
import com.tally.ui.model.monthName
import com.tally.ui.model.toRowUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/**
 * State for the Home screen. Every figure is cash flow, the full amount paid.
 *
 * @property sentence what the total means: this month so far beside the same
 *   point last month, or a prompt when there is nothing to show yet.
 */
data class HomeUiState(
    val monthName: String = "",
    val monthTotal: Pence = Pence.ZERO,
    val sentence: String = "",
    val recent: List<TransactionRowUi> = emptyList(),
    val loaded: Boolean = false,
)

private const val RECENT_COUNT = 5

/**
 * Builds [HomeUiState] from the whole ledger, newest first. Pure (no Android, no
 * clock): [today] and [timeZone] are passed in, so it is unit-tested directly.
 */
internal fun homeState(
    transactions: List<Transaction>,
    categories: List<Category>,
    today: LocalDate,
    timeZone: TimeZone,
): HomeUiState {
    val byId = categories.associateBy { it.id }
    val dated = transactions.map { DatedTransaction(it, it.occurredAt.toLocalDateTime(timeZone).date) }
    val firstOfMonth = today.firstOfMonth()
    val lastMonth = firstOfMonth.minus(1, DateTimeUnit.MONTH)
    val total = dated.inMonth(firstOfMonth).total()
    // Compare like with like: last month only up to the same day number.
    val sameDays = dated.inMonth(lastMonth).filter { it.date.dayOfMonth <= today.dayOfMonth }.total()

    val sentence =
        if (transactions.isEmpty()) {
            "Pay with Google Pay, or add a payment in Activity."
        } else {
            listOfNotNull("Spent so far.", comparison(total, sameDays, "at this point in ${monthName(lastMonth)}")).joinToString(" ")
        }
    return HomeUiState(
        monthName = monthName(today),
        monthTotal = total,
        sentence = sentence,
        recent =
            dated.take(RECENT_COUNT).map { (transaction, date) ->
                val category = byId[transaction.categoryId]
                val day = dayLabel(date, today).let { if (it == "Today" || it == "Yesterday") it.lowercase() else it }
                transaction.toRowUi(category = category, subtitle = "${category?.name ?: "Uncategorised"}, $day")
            },
        loaded = true,
    )
}

/** Observes the ledger and reduces it to this month's snapshot. */
@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        transactionRepository: TransactionRepository,
        categoryRepository: CategoryRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val timeZone = TimeZone.currentSystemDefault()
        private val today = MutableStateFlow(clock.now().toLocalDateTime(timeZone).date)

        /** Re-reads the date, so the month rolls over when the app is opened after midnight. */
        fun onResume() {
            today.value = clock.now().toLocalDateTime(timeZone).date
        }

        val uiState: StateFlow<HomeUiState> =
            combine(
                transactionRepository.observeAll(),
                categoryRepository.observeAll(),
                today,
            ) { transactions, categories, date ->
                homeState(transactions, categories, date, timeZone)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
    }
