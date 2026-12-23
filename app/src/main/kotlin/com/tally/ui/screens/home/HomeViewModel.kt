package com.tally.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.domain.insight.CategoryLimitStore
import com.tally.domain.insight.DatedTransaction
import com.tally.domain.insight.firstOfMonth
import com.tally.domain.insight.inMonth
import com.tally.domain.insight.total
import com.tally.domain.model.Category
import com.tally.domain.model.Transaction
import com.tally.domain.notify.NotificationIngestPreferences
import com.tally.domain.repo.CategoryRepository
import com.tally.domain.repo.TransactionRepository
import com.tally.ui.components.TransactionRowUi
import com.tally.ui.model.LimitUi
import com.tally.ui.model.comparison
import com.tally.ui.model.limitUi
import com.tally.ui.model.monthAndYear
import com.tally.ui.model.toRowUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/**
 * State for the Home screen. Every figure is cash flow, the full amount paid.
 *
 * @property sentence this month so far beside the same days last month, or null
 *   when there is nothing to compare with.
 * @property limits every category that has a limit, in the category order.
 * @property empty true when the app holds no payment at all, from any month.
 * @property recording the app's own switch for Google Pay payments. The screen
 *   checks the phone's permission separately.
 */
data class HomeUiState(
    val monthName: String = "",
    val monthTotal: Pence = Pence.ZERO,
    val sentence: String? = null,
    val limits: List<LimitUi> = emptyList(),
    val latest: List<TransactionRowUi> = emptyList(),
    val empty: Boolean = false,
    val recording: Boolean = false,
    val loaded: Boolean = false,
)

private const val LATEST_COUNT = 3

/**
 * Builds [HomeUiState] from the whole ledger, newest first. Pure (no Android, no
 * clock): [today] and [timeZone] are passed in, so it is unit-tested directly.
 */
internal fun homeState(
    transactions: List<Transaction>,
    categories: List<Category>,
    limits: Map<String, Pence>,
    today: LocalDate,
    timeZone: TimeZone,
): HomeUiState {
    val byId = categories.associateBy { it.id }
    val dated = transactions.map { DatedTransaction(it, it.occurredAt.toLocalDateTime(timeZone).date) }
    val month = dated.inMonth(today.firstOfMonth())
    // Compare like with like: last month only up to the same day number.
    val sameDays =
        dated
            .inMonth(today.firstOfMonth().minus(1, DateTimeUnit.MONTH))
            .filter { it.date.dayOfMonth <= today.dayOfMonth }
    return HomeUiState(
        monthName = monthAndYear(today),
        monthTotal = month.total(),
        sentence = comparison(month.total(), sameDays.total(), "this time last month"),
        limits =
            categories.sortedBy { it.sortOrder }.mapNotNull { category ->
                val limit = limits[category.id]?.takeIf { it.value > 0 } ?: return@mapNotNull null
                limitUi(category, month.filter { it.transaction.categoryId == category.id }.total(), limit)
            },
        latest = transactions.take(LATEST_COUNT).map { it.toRowUi(byId[it.categoryId]) },
        empty = transactions.isEmpty(),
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
        categoryLimitStore: CategoryLimitStore,
        private val notificationIngestPreferences: NotificationIngestPreferences,
        private val clock: Clock,
    ) : ViewModel() {
        private val timeZone = TimeZone.currentSystemDefault()
        private val today = MutableStateFlow(clock.now().toLocalDateTime(timeZone).date)

        /** Re-reads the date, so the month rolls over when the app is opened after midnight. */
        fun onResume() {
            today.value = clock.now().toLocalDateTime(timeZone).date
        }

        fun setRecording(enabled: Boolean) {
            viewModelScope.launch { notificationIngestPreferences.setEnabled(enabled) }
        }

        val uiState: StateFlow<HomeUiState> =
            combine(
                transactionRepository.observeAll(),
                categoryRepository.observeAll(),
                categoryLimitStore.limits,
                notificationIngestPreferences.enabled,
                today,
            ) { transactions, categories, limits, recording, date ->
                homeState(transactions, categories, limits, date, timeZone).copy(recording = recording)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
    }
