package com.tally.ui.screens.insights

import com.tally.core.money.Pence
import com.tally.domain.insight.DatedTransaction
import com.tally.domain.insight.Grain
import com.tally.domain.insight.Period
import com.tally.domain.insight.PeriodUnit
import com.tally.domain.insight.categoryBreakdown
import com.tally.domain.insight.eatingOutSummary
import com.tally.domain.insight.grain
import com.tally.domain.insight.isEatingOut
import com.tally.domain.insight.isPaidMonthly
import com.tally.domain.insight.lengthOfMonth
import com.tally.domain.insight.monthEndEstimate
import com.tally.domain.insight.parts
import com.tally.domain.insight.total
import com.tally.domain.insight.within
import com.tally.domain.model.Category
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.ui.components.TransactionRowUi
import com.tally.ui.model.comparison
import com.tally.ui.model.datesLabel
import com.tally.ui.model.inWords
import com.tally.ui.model.label
import com.tally.ui.model.monthName
import com.tally.ui.model.partLabel
import com.tally.ui.model.paymentCount
import com.tally.ui.model.roughly
import com.tally.ui.model.shortMonth
import com.tally.ui.model.sourceSpend
import com.tally.ui.model.toRowUi
import com.tally.ui.model.weekdayName
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** Which payments the whole tab counts. */
sealed interface SpendFilter {
    data object All : SpendFilter

    /** Everything except rent, bills and subscriptions, which would hide the rest in a chart. */
    data object WithoutBills : SpendFilter

    /** Only what the app recorded from an auto debit. */
    data object AutoDebits : SpendFilter

    /** One category or more. A null id is the payments that have none. */
    data class Of(val categoryIds: Set<String?>) : SpendFilter {
        constructor(vararg categoryIds: String?) : this(categoryIds.toSet())
    }
}

/** This filter with one category added, or taken away if it was there. With none left, it is [SpendFilter.All]. */
private fun SpendFilter.toggled(categoryId: String?): SpendFilter {
    val chosen = (this as? SpendFilter.Of)?.categoryIds.orEmpty()
    val next = if (categoryId in chosen) chosen - categoryId else chosen + categoryId
    return if (next.isEmpty()) SpendFilter.All else SpendFilter.Of(next)
}

/** How the list divides the total. */
enum class SpendBy(val label: String) { Categories("Categories"), Shops("Shops"), Accounts("Accounts") }

/** What stands for a row in its tile. */
sealed interface SpendMark {
    /** [colorIndex] is null for payments with no category. */
    data class OfCategory(val colorIndex: Int?) : SpendMark

    data class OfSource(val source: TransactionSource) : SpendMark
}

/**
 * One choice in the row of filters.
 *
 * @property tap the filter after a tap. A category adds to the ones already chosen, or leaves them.
 * @property joins true for a category, which can be chosen together with others.
 */
data class FilterOption(
    val label: String,
    val chosen: Boolean,
    val tap: SpendFilter,
    val joins: Boolean,
)

/** One figure about the period, as text, with what it is. */
data class Fact(
    val value: String,
    val label: String,
)

/**
 * One column of the chart.
 *
 * @property axis the short label under the column, or null where there is no room for one.
 * @property ahead true for days that have not come yet.
 * @property opens the period to look at more closely, or null for a single day.
 * @property payments the payments of a single day. Empty for a longer part.
 */
data class ChartPart(
    val label: String,
    val axis: String?,
    val total: Pence,
    val count: Int,
    val ahead: Boolean,
    val opens: Period?,
    val payments: List<TransactionRowUi>,
)

/** @property earlier the totals of the period before this one, cut in the same way. */
data class SpendChart(
    val parts: List<ChartPart>,
    val earlier: List<Pence>,
    val earlierLabel: String,
)

/**
 * One line of the list.
 *
 * @property fraction the share of the total, for the bar.
 * @property filter what a tap narrows the tab to, or null when a tap does nothing.
 */
data class SpendRow(
    val mark: SpendMark,
    val name: String,
    val total: Pence,
    val fraction: Float,
    val note: String,
    val overNote: String? = null,
    val filter: SpendFilter? = null,
)

/** How much more (or less, when negative) a category cost than in the period before. */
data class ChangeRow(
    val name: String,
    val colorIndex: Int?,
    val change: Pence,
)

data class LargestRow(
    val payment: TransactionRowUi,
    val date: String,
)

/** The parts of a day in [InsightsUiState.times]. */
enum class DayPart(val label: String) { Night("Night"), Morning("Morning"), Afternoon("Afternoon"), Evening("Evening") }

/**
 * State for the Insights tab: one period, seen in several ways. Totals are cash
 * flow, the full amount paid. Every figure counts the same payments: the ones in
 * [period] that pass [filter].
 *
 * @property times the number of Google Pay payments for each weekday (Monday first) and
 *   [DayPart]. Payments added by hand are not in it, because their time is not exact.
 */
data class InsightsUiState(
    val period: Period? = null,
    val today: LocalDate? = null,
    val title: String = "",
    val previousTitle: String = "",
    val nextTitle: String = "",
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val filters: List<FilterOption> = emptyList(),
    val filter: SpendFilter = SpendFilter.All,
    val total: Pence = Pence.ZERO,
    val sentence: String? = null,
    val facts: List<Fact> = emptyList(),
    val chart: SpendChart? = null,
    val by: SpendBy = SpendBy.Categories,
    val rows: List<SpendRow> = emptyList(),
    val changes: List<ChangeRow> = emptyList(),
    val times: List<List<Int>> = emptyList(),
    val largest: List<LargestRow> = emptyList(),
    val empty: Boolean = false,
    val loaded: Boolean = false,
)

/** What the user chose to look at. */
internal data class InsightsView(
    val period: Period,
    val today: LocalDate,
    val filter: SpendFilter = SpendFilter.All,
    val by: SpendBy = SpendBy.Categories,
)

private const val LARGEST_COUNT = 3
private const val CHANGE_COUNT = 5

/** Builds [InsightsUiState] from the whole ledger. Pure, so it is unit-tested directly. */
internal fun insightsState(
    transactions: List<Transaction>,
    categories: List<Category>,
    limits: Map<String, Pence>,
    view: InsightsView,
    timeZone: TimeZone,
): InsightsUiState {
    val dated = transactions.map { DatedTransaction(it, it.occurredAt.toLocalDateTime(timeZone).date) }
    val period = view.period
    val byId = categories.associateBy { it.id }
    val inPeriod = dated.within(period)
    val payments = inPeriod.filter { view.filter.accepts(it, byId) }
    val earlier = dated.within(period.comparedWith(view.today)).filter { view.filter.accepts(it, byId) }
    val base =
        InsightsUiState(
            period = period,
            today = view.today,
            title = period.label,
            previousTitle = period.previous().label,
            nextTitle = period.next().label,
            canGoBack = dated.any { it.date < period.from },
            canGoForward = period.to < view.today,
            filters = filterOptions(inPeriod, categories, view.filter),
            filter = view.filter,
            total = payments.total(),
            by = view.by,
            empty = payments.isEmpty(),
            loaded = true,
        )
    if (payments.isEmpty()) return base.copy(sentence = "No payments in this period")
    return base.copy(
        sentence =
            listOfNotNull(
                comparison(payments.total(), earlier.total(), earlierName(period, view.today)),
                estimate(dated, categories, view),
            ).joinToString(". ").ifEmpty { null },
        facts = facts(payments, from = maxOf(period.from, dated.minOf { it.date }), to = minOf(period.to, view.today)),
        chart = chart(dated.filter { view.filter.accepts(it, byId) }, byId, view),
        rows =
            when (view.by) {
                SpendBy.Categories -> categoryRows(payments, categories, limits.takeIf { period.unit == PeriodUnit.Month }.orEmpty())
                SpendBy.Shops -> shopRows(payments, byId)
                SpendBy.Accounts -> accountRows(payments)
            },
        changes = if ((view.filter as? SpendFilter.Of)?.categoryIds?.size == 1) emptyList() else changes(payments, earlier, categories),
        times = times(payments, timeZone),
        largest =
            payments
                .sortedByDescending { it.transaction.amount.value }
                .take(LARGEST_COUNT)
                .map { LargestRow(it.transaction.toRowUi(byId[it.transaction.categoryId]), datesLabel(it.date, it.date)) },
    )
}

private fun SpendFilter.accepts(
    payment: DatedTransaction,
    categories: Map<String, Category>,
): Boolean =
    when (this) {
        SpendFilter.All -> true
        SpendFilter.WithoutBills -> categories[payment.transaction.categoryId]?.isPaidMonthly != true
        SpendFilter.AutoDebits -> payment.transaction.source == TransactionSource.AUTO_DEBIT
        is SpendFilter.Of -> payment.transaction.categoryId in categoryIds
    }

/** "All", "Without bills" when it differs from it, "Auto debits" when there are any, then each category with a payment. The chosen ones are always there. */
private fun filterOptions(
    payments: List<DatedTransaction>,
    categories: List<Category>,
    chosen: SpendFilter,
): List<FilterOption> {
    val used = payments.map { it.transaction.categoryId }.toSet()
    val shown = used + (chosen as? SpendFilter.Of)?.categoryIds.orEmpty()

    fun option(
        id: String?,
        name: String,
    ) = FilterOption(name, chosen is SpendFilter.Of && id in chosen.categoryIds, chosen.toggled(id), joins = true)

    fun preset(
        filter: SpendFilter,
        name: String,
    ) = FilterOption(name, chosen == filter, filter, joins = false)
    val hasBills = chosen == SpendFilter.WithoutBills || categories.any { it.isPaidMonthly && it.id in used }
    return buildList {
        add(preset(SpendFilter.All, "All"))
        if (hasBills) add(preset(SpendFilter.WithoutBills, "Without bills"))
        if (chosen == SpendFilter.AutoDebits || payments.any { it.transaction.source == TransactionSource.AUTO_DEBIT }) {
            add(preset(SpendFilter.AutoDebits, "Auto debits"))
        }
        categories
            .sortedBy { it.sortOrder }
            .filter { it.id in shown }
            .forEach { add(option(it.id, it.name)) }
        if (null in shown) add(option(null, "Uncategorised"))
    }
}

private fun earlierName(
    period: Period,
    today: LocalDate,
): String =
    when (period.unit) {
        PeriodUnit.Custom -> if (period.days == 1) "the day before" else "the ${period.days} days before"
        else -> if (today in period && today != period.to) "this time last ${period.unit.name.lowercase()}" else period.previous().label
    }

/** What this month will probably come to, or null when the tab does not show all of this month. */
private fun estimate(
    dated: List<DatedTransaction>,
    categories: List<Category>,
    view: InsightsView,
): String? {
    if (view.period.unit != PeriodUnit.Month || view.today !in view.period || view.filter != SpendFilter.All) return null
    return monthEndEstimate(
        thisMonth = dated.within(view.period).map { it.transaction },
        lastMonth = dated.within(view.period.previous()).map { it.transaction },
        categories = categories,
        dayOfMonth = view.today.dayOfMonth,
        daysInMonth = view.today.lengthOfMonth(),
    )?.let { "About ${it.toTens().inWords()} by the end of ${monthName(view.today)}" }
}

/** The nearest £10. More detail would look more exact than an estimate is. */
private fun Pence.toTens(): Pence = Pence((value + 500) / 1_000 * 1_000)

/** [from] is never before the first payment in the app: the days before it are unknown, not days without spending. */
private fun facts(
    payments: List<DatedTransaction>,
    from: LocalDate,
    to: LocalDate,
): List<Fact> {
    val daysSoFar = from.daysUntil(to).coerceAtLeast(0) + 1
    val daysWithout = (daysSoFar - payments.map { it.date }.distinct().size).coerceAtLeast(0)
    val total = payments.total().value
    return listOf(
        Fact(payments.size.toString(), if (payments.size == 1) "Payment" else "Payments"),
        Fact(Pence(total / payments.size).inWords(), "Average payment"),
        Fact(Pence(total / daysSoFar).inWords(), "Average a day"),
        Fact(daysWithout.toString(), if (daysWithout == 1) "Day with no payment" else "Days with no payment"),
    )
}

private fun chart(
    dated: List<DatedTransaction>,
    categories: Map<String, Category>,
    view: InsightsView,
): SpendChart {
    val grain = view.period.grain()
    val parts = view.period.parts(grain)

    fun paidIn(part: ClosedRange<LocalDate>) = dated.filter { it.date in part }
    return SpendChart(
        parts =
            parts.mapIndexed { index, part ->
                val paid = paidIn(part)
                ChartPart(
                    label = partLabel(part, grain),
                    axis = axisLabel(part.start, index, parts.size, grain),
                    total = paid.total(),
                    count = paid.size,
                    ahead = part.start > view.today,
                    opens = part.toPeriod(grain),
                    payments =
                        if (grain == Grain.Day) {
                            paid.map {
                                it.transaction.toRowUi(
                                    categories[it.transaction.categoryId],
                                )
                            }
                        } else {
                            emptyList()
                        },
                )
            },
        earlier = view.period.previous().parts(grain).map { paidIn(it).total() },
        earlierLabel = view.period.previous().label,
    )
}

private fun ClosedRange<LocalDate>.toPeriod(grain: Grain): Period? =
    when (grain) {
        Grain.Day -> null
        Grain.Week -> Period(PeriodUnit.Custom, start, endInclusive)
        Grain.Month -> Period.of(PeriodUnit.Month, start)
        Grain.Year -> Period.of(PeriodUnit.Year, start)
    }

/** The label under column [index] of [count], or null for the columns between two labels. */
private fun axisLabel(
    start: LocalDate,
    index: Int,
    count: Int,
    grain: Grain,
): String? {
    val oneWeek = grain == Grain.Day && count <= 7
    val step =
        when {
            oneWeek -> 1
            grain == Grain.Day -> 7
            else -> (count + MAX_AXIS_LABELS - 1) / MAX_AXIS_LABELS
        }
    if (index % step != 0) return null
    return when {
        oneWeek -> weekdayName(start).take(3)
        grain == Grain.Day -> start.dayOfMonth.toString()
        grain == Grain.Week -> "${start.dayOfMonth} ${shortMonth(start)}"
        grain == Grain.Month && count > 12 -> "${shortMonth(start)} ${start.year % 100}"
        grain == Grain.Month -> shortMonth(start)
        else -> start.year.toString()
    }
}

private const val MAX_AXIS_LABELS = 4

/** "38%, 12 payments". */
private fun shareNote(
    fraction: Float,
    count: Int,
): String {
    val percent = (fraction * 100).roundToInt()
    return "${if (percent == 0) "Under 1" else percent}%, ${paymentCount(count)}"
}

private fun categoryRows(
    payments: List<DatedTransaction>,
    categories: List<Category>,
    limits: Map<String, Pence>,
): List<SpendRow> {
    val byId = categories.associateBy { it.id }
    val paid = payments.map { it.transaction }
    return categoryBreakdown(paid, categories).map { spend ->
        val limit = limits[spend.categoryId]?.takeIf { it.value > 0 }
        val shared = byId[spend.categoryId]?.takeIf { it.isEatingOut }?.let { eatingOutSummary(paid, categories) }?.takeIf { it.hasShared }
        SpendRow(
            mark = SpendMark.OfCategory(spend.colorIndex),
            name = spend.name,
            total = spend.total,
            fraction = spend.fraction,
            note =
                if (shared != null) {
                    "Your share ${shared.mine.inWords()}"
                } else {
                    shareNote(spend.fraction, paid.count { it.categoryId == spend.categoryId })
                },
            overNote = if (limit != null && spend.total > limit) "${(spend.total - limit).roughly()} over limit" else null,
            filter = SpendFilter.Of(spend.categoryId),
        )
    }
}

/** Groups payments by shop. "TESCO" and "Tesco " are one shop, under its newest name. */
private fun shopRows(
    payments: List<DatedTransaction>,
    categories: Map<String, Category>,
): List<SpendRow> {
    val total = payments.total().value
    return payments
        .groupBy { it.transaction.merchant.trim().lowercase() }
        .values
        .map { group ->
            val newest = group.maxBy { it.transaction.occurredAt }.transaction
            val fraction = if (total > 0) group.total().value.toFloat() / total else 0f
            SpendRow(
                mark = SpendMark.OfCategory(categories[newest.categoryId]?.colorIndex),
                name = newest.merchant.trim(),
                total = group.total(),
                fraction = fraction,
                note = shareNote(fraction, group.size),
            )
        }.sortedByDescending { it.total.value }
}

private fun accountRows(payments: List<DatedTransaction>): List<SpendRow> {
    val total = payments.total().value
    return sourceSpend(payments).map { spend ->
        val fraction = if (total > 0) spend.total.value.toFloat() / total else 0f
        SpendRow(
            mark = SpendMark.OfSource(spend.source),
            name = spend.source.label,
            total = spend.total,
            fraction = fraction,
            note = shareNote(fraction, spend.count),
        )
    }
}

/** The categories that changed the most, largest change first. Empty when there is nothing to compare with. */
private fun changes(
    payments: List<DatedTransaction>,
    earlier: List<DatedTransaction>,
    categories: List<Category>,
): List<ChangeRow> {
    if (earlier.total().value <= 0) return emptyList()
    val now = categoryBreakdown(payments.map { it.transaction }, categories).associateBy { it.categoryId }
    val before = categoryBreakdown(earlier.map { it.transaction }, categories).associateBy { it.categoryId }
    return (now.keys + before.keys)
        .map { id ->
            val either = checkNotNull(now[id] ?: before[id])
            ChangeRow(either.name, either.colorIndex, (now[id]?.total ?: Pence.ZERO) - (before[id]?.total ?: Pence.ZERO))
        }.filter { !it.change.isZero }
        .sortedByDescending { it.change.value.absoluteValue }
        .take(CHANGE_COUNT)
}

/** Empty when no payment has an exact time. */
private fun times(
    payments: List<DatedTransaction>,
    timeZone: TimeZone,
): List<List<Int>> {
    val exact = payments.filter { it.transaction.source == TransactionSource.NOTIFICATION }
    if (exact.isEmpty()) return emptyList()
    val counts = List(7) { MutableList(DayPart.entries.size) { 0 } }
    exact.forEach { payment ->
        val hour = payment.transaction.occurredAt.toLocalDateTime(timeZone).hour
        counts[payment.date.dayOfWeek.isoDayNumber - 1][dayPart(hour).ordinal]++
    }
    return counts
}

private fun dayPart(hour: Int): DayPart =
    when {
        hour < 6 -> DayPart.Night
        hour < 12 -> DayPart.Morning
        hour < 17 -> DayPart.Afternoon
        else -> DayPart.Evening
    }
