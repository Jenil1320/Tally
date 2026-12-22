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
import com.tally.domain.repo.CategoryRepository
import com.tally.domain.repo.TransactionRepository
import com.tally.ui.model.comparison
import com.tally.ui.model.inWords
import com.tally.ui.model.label
import com.tally.ui.model.monthName
import com.tally.ui.model.paymentCount
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/** A category the user tapped. [categoryId] is null for payments with no category. */
data class CategoryPick(val categoryId: String?)

/** One payment in the report. [lit] is false when another category is picked. */
data class PaymentDot(
    val colorIndex: Int?,
    val lit: Boolean,
)

/** The payments that reached the app one way (Google Pay, by hand), after the category pick. */
data class ReportGroup(
    val name: String,
    val count: Int,
    val total: Pence,
    val dots: List<PaymentDot>,
)

/**
 * One category's row.
 *
 * @property limitNote where the category stands against its limit, or null when it has none.
 */
data class ReportCategory(
    val pick: CategoryPick,
    val name: String,
    val colorIndex: Int?,
    val total: Pence,
    val limitNote: String?,
    val overLimit: Boolean,
    val selected: Boolean,
)

/**
 * State for the Report tab: one month, or one category of that month when the
 * user picked it. Totals are cash flow, the full amount paid.
 */
data class ReportUiState(
    val title: String = "",
    val previousMonth: String = "",
    val nextMonth: String = "",
    val canGoForward: Boolean = false,
    val total: Pence = Pence.ZERO,
    val sentence: String = "",
    val groups: List<ReportGroup> = emptyList(),
    val categories: List<ReportCategory> = emptyList(),
    val loaded: Boolean = false,
)

/** What the user chose to look at. */
internal data class ReportView(
    val month: LocalDate,
    val today: LocalDate,
    val pick: CategoryPick? = null,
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
    val breakdown = categoryBreakdown(month.map { it.transaction }, categories)
    // A pick only holds while the month on screen has that category.
    val pick = view.pick?.takeIf { p -> breakdown.any { it.categoryId == p.categoryId } }
    val picked = month.filter { pick == null || it.transaction.categoryId == pick.categoryId }
    val year = if (view.month.year == view.today.year) "" else " ${view.month.year}"

    return ReportUiState(
        title = "${monthName(view.month)}$year report",
        previousMonth = monthName(view.month.minus(1, DateTimeUnit.MONTH)),
        nextMonth = monthName(view.month.plus(1, DateTimeUnit.MONTH)),
        canGoForward = view.month < view.today.firstOfMonth(),
        total = picked.total(),
        sentence =
            when {
                month.isEmpty() -> "No payments in ${monthName(view.month)}."
                pick != null -> categorySentence(categories.find { it.id == pick.categoryId }, picked, categories)
                else -> monthSentence(month, lastMonth, categories, view)
            },
        groups = groups(month, breakdown.map { it.categoryId }, categories, pick),
        categories =
            breakdown.map { spend ->
                val limit = limits[spend.categoryId]?.takeIf { it.value > 0 }
                ReportCategory(
                    pick = CategoryPick(spend.categoryId),
                    name = spend.name,
                    colorIndex = spend.colorIndex,
                    total = spend.total,
                    limitNote = limit?.let { limitNote(spend.total, it) },
                    overLimit = limit != null && spend.total > limit,
                    selected = pick?.categoryId == spend.categoryId && pick != null,
                )
            },
        loaded = true,
    )
}

/** Groups by how the payment arrived, most payments first. The dots follow the order of the category list. */
private fun groups(
    month: List<DatedTransaction>,
    categoryOrder: List<String?>,
    categories: List<Category>,
    pick: CategoryPick?,
): List<ReportGroup> {
    val colors = categories.associate { it.id to it.colorIndex }
    return month
        .map { it.transaction }
        .groupBy { it.source }
        .map { (source, payments) ->
            val lit = payments.filter { pick == null || it.categoryId == pick.categoryId }
            ReportGroup(
                name = source.label,
                count = lit.size,
                total = Pence(lit.sumOf { it.amount.value }),
                dots =
                    payments
                        .sortedBy { categoryOrder.indexOf(it.categoryId) }
                        .map { PaymentDot(colors[it.categoryId], lit = pick == null || it.categoryId == pick.categoryId) },
            )
        }.sortedByDescending { it.dots.size }
}

private fun limitNote(
    spent: Pence,
    limit: Pence,
): String =
    if (spent > limit) {
        "${(spent - limit).inWords()} over your ${limit.inWords()} limit"
    } else {
        "${(limit - spent).inWords()} left of your ${limit.inWords()} limit"
    }

private fun categorySentence(
    category: Category?,
    payments: List<DatedTransaction>,
    categories: List<Category>,
): String {
    val base =
        if (category == null) {
            "Spent with no category, in ${paymentCount(payments.size)}."
        } else {
            "Spent on ${category.name.lowercase()}, in ${paymentCount(payments.size)}."
        }
    val eatingOut = if (category?.isEatingOut == true) eatingOutSummary(payments.map { it.transaction }, categories) else null
    return if (eatingOut?.hasShared == true) "$base Your own share was ${eatingOut.mine.inWords()}." else base
}

private fun monthSentence(
    month: List<DatedTransaction>,
    lastMonth: List<DatedTransaction>,
    categories: List<Category>,
    view: ReportView,
): String {
    val lastMonthName = monthName(view.month.minus(1, DateTimeUnit.MONTH))
    val base = "Spent in ${paymentCount(month.size)}."
    if (view.month != view.today.firstOfMonth()) {
        return listOfNotNull(base, comparison(month.total(), lastMonth.total(), "in $lastMonthName")).joinToString(" ")
    }
    val sameDays = lastMonth.filter { it.date.dayOfMonth <= view.today.dayOfMonth }.total()
    val estimate =
        monthEndEstimate(
            thisMonth = month.map { it.transaction },
            lastMonth = lastMonth.map { it.transaction },
            categories = categories,
            dayOfMonth = view.today.dayOfMonth,
            daysInMonth = view.today.lengthOfMonth(),
        )
    return listOfNotNull(
        base,
        comparison(month.total(), sameDays, "at this point in $lastMonthName"),
        estimate?.let { "${monthName(view.month)} is on course for about ${it.toWholePounds().inWords()}." },
    ).joinToString(" ")
}

/** An estimate with pence would look more exact than it is. */
private fun Pence.toWholePounds(): Pence = Pence((value + 50) / 100 * 100)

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

        /** Shows one category, or the whole month again when it was already picked. */
        fun togglePick(pick: CategoryPick) = view.update { it.copy(pick = if (it.pick == pick) null else pick) }

        fun onResume() = view.update { it.copy(today = today()) }

        private fun today(): LocalDate = clock.now().toLocalDateTime(timeZone).date
    }
