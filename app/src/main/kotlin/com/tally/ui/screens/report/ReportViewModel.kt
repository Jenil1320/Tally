package com.tally.ui.screens.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.di.DefaultDispatcher
import com.tally.domain.insight.CategoryLimitStore
import com.tally.domain.insight.DatedTransaction
import com.tally.domain.insight.categoryBreakdown
import com.tally.domain.insight.eatingOutSummary
import com.tally.domain.insight.firstOfMonth
import com.tally.domain.insight.inMonth
import com.tally.domain.insight.isEatingOut
import com.tally.domain.insight.lengthOfMonth
import com.tally.domain.insight.monthEndEstimate
import com.tally.domain.insight.total
import com.tally.domain.model.Category
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.domain.repo.CategoryRepository
import com.tally.domain.repo.TransactionRepository
import com.tally.ui.model.comparison
import com.tally.ui.model.inWords
import com.tally.ui.model.label
import com.tally.ui.model.monthName
import com.tally.ui.model.paymentCount
import com.tally.ui.model.roughly
import com.tally.ui.model.sourceSpend
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/** How the report divides the month. */
enum class ReportBy(val label: String) { Categories("Categories"), Accounts("Accounts") }

/** What stands for a row in the ring and in its tile. */
sealed interface ReportMark {
    /** [colorIndex] is null for payments with no category. */
    data class OfCategory(val colorIndex: Int?) : ReportMark

    data class OfSource(val source: TransactionSource) : ReportMark
}

/**
 * One line of the report, and one part of the ring.
 *
 * @property overNote how far over its limit the category is, or null.
 * @property note a plain fact: the number of payments, or the user's own share.
 */
data class ReportRow(
    val mark: ReportMark,
    val name: String,
    val total: Pence,
    val fraction: Float,
    val overNote: String? = null,
    val note: String? = null,
)

/**
 * State for the Report tab: one month, divided by category or by account. Totals
 * are cash flow, the full amount paid.
 */
data class ReportUiState(
    val month: String = "",
    val previousMonth: String = "",
    val nextMonth: String = "",
    val canGoForward: Boolean = false,
    val by: ReportBy = ReportBy.Categories,
    val total: Pence = Pence.ZERO,
    val sentence: String? = null,
    val rows: List<ReportRow> = emptyList(),
    val loaded: Boolean = false,
)

/** What the user chose to look at. */
internal data class ReportView(
    val month: LocalDate,
    val today: LocalDate,
    val by: ReportBy = ReportBy.Categories,
)

/** Builds [ReportUiState] from the whole ledger. Pure, so it is unit-tested directly. */
internal fun reportState(
    transactions: List<Transaction>,
    categories: List<Category>,
    limits: Map<String, Pence>,
    view: ReportView,
    timeZone: TimeZone,
): ReportUiState {
    val dated = transactions.map { DatedTransaction(it, it.occurredAt.toLocalDateTime(timeZone).date) }
    val month = dated.inMonth(view.month)
    val lastMonth = dated.inMonth(view.month.minus(1, DateTimeUnit.MONTH))
    val year = if (view.month.year == view.today.year) "" else " ${view.month.year}"
    return ReportUiState(
        month = "${monthName(view.month)}$year",
        previousMonth = monthName(view.month.minus(1, DateTimeUnit.MONTH)),
        nextMonth = monthName(view.month.plus(1, DateTimeUnit.MONTH)),
        canGoForward = view.month < view.today.firstOfMonth(),
        by = view.by,
        total = month.total(),
        sentence =
            when {
                month.isEmpty() -> "No payments in ${monthName(view.month)}"
                view.month == view.today.firstOfMonth() -> estimateSentence(month, lastMonth, categories, view.today)
                else -> comparison(month.total(), lastMonth.total(), monthName(view.month.minus(1, DateTimeUnit.MONTH)))
            },
        rows =
            when (view.by) {
                ReportBy.Categories -> categoryRows(month.map { it.transaction }, categories, limits)
                ReportBy.Accounts -> accountRows(month)
            },
        loaded = true,
    )
}

private fun categoryRows(
    payments: List<Transaction>,
    categories: List<Category>,
    limits: Map<String, Pence>,
): List<ReportRow> {
    val byId = categories.associateBy { it.id }
    return categoryBreakdown(payments, categories).map { spend ->
        val category = byId[spend.categoryId]
        val limit = limits[spend.categoryId]?.takeIf { it.value > 0 }
        val eatingOut = if (category?.isEatingOut == true) eatingOutSummary(payments, categories) else null
        ReportRow(
            mark = ReportMark.OfCategory(spend.colorIndex),
            name = spend.name,
            total = spend.total,
            fraction = spend.fraction,
            overNote = if (limit != null && spend.total > limit) "${(spend.total - limit).roughly()} over limit" else null,
            note = eatingOut?.takeIf { it.hasShared }?.let { "Your share ${it.mine.inWords()}" },
        )
    }
}

private fun accountRows(month: List<DatedTransaction>): List<ReportRow> {
    val total = month.total().value
    return sourceSpend(month).map { spend ->
        ReportRow(
            mark = ReportMark.OfSource(spend.source),
            name = spend.source.label,
            total = spend.total,
            fraction = if (total > 0) spend.total.value.toFloat() / total else 0f,
            note = paymentCount(spend.count),
        )
    }
}

/** What this month will probably come to, or null when it is too early or too late to say. */
private fun estimateSentence(
    month: List<DatedTransaction>,
    lastMonth: List<DatedTransaction>,
    categories: List<Category>,
    today: LocalDate,
): String? =
    monthEndEstimate(
        thisMonth = month.map { it.transaction },
        lastMonth = lastMonth.map { it.transaction },
        categories = categories,
        dayOfMonth = today.dayOfMonth,
        daysInMonth = today.lengthOfMonth(),
    )?.let { "About ${it.toTens().inWords()} by the end of ${monthName(today)}" }

/** The nearest £10. More detail would look more exact than an estimate is. */
private fun Pence.toTens(): Pence = Pence((value + 500) / 1_000 * 1_000)

/** Backs the Report tab. [onResume] re-reads the date, so a new month opens once it has started. */
@HiltViewModel
class ReportViewModel
    @Inject
    constructor(
        transactionRepository: TransactionRepository,
        categoryRepository: CategoryRepository,
        categoryLimitStore: CategoryLimitStore,
        private val clock: Clock,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val timeZone = TimeZone.currentSystemDefault()
        private val view = MutableStateFlow(today().let { ReportView(month = it.firstOfMonth(), today = it) })

        val uiState: StateFlow<ReportUiState> =
            combine(
                transactionRepository.observeAll(),
                categoryRepository.observeAll(),
                categoryLimitStore.limits,
                view,
            ) { transactions, categories, limits, current ->
                reportState(transactions, categories, limits, current, timeZone)
            }.flowOn(defaultDispatcher)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportUiState())

        fun previousMonth() = view.update { it.copy(month = it.month.minus(1, DateTimeUnit.MONTH)) }

        fun nextMonth() =
            view.update {
                if (it.month < it.today.firstOfMonth()) it.copy(month = it.month.plus(1, DateTimeUnit.MONTH)) else it
            }

        fun showBy(by: ReportBy) = view.update { it.copy(by = by) }

        fun onResume() = view.update { it.copy(today = today()) }

        private fun today(): LocalDate = clock.now().toLocalDateTime(timeZone).date
    }
