package com.tally.domain.insight

import com.tally.core.money.Pence
import com.tally.domain.model.Category
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Number of days in this date's month. */
fun LocalDate.lengthOfMonth(): Int {
    val first = LocalDate(year, monthNumber, 1)
    return first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).dayOfMonth
}

/** Seeded categories that are paid once a month, whatever the day. Matched by name because ids are minted per install. */
private val PAID_MONTHLY = setOf("rent", "bills", "subscriptions")

/** True for spending that comes once a month and does not change from day to day. */
val Category.isPaidMonthly: Boolean get() = name.lowercase() in PAID_MONTHLY

/** Before this day there is too little daily spending to project from. */
private const val FIRST_ESTIMATE_DAY = 7

/**
 * Estimates what the month will come to.
 *
 * Rent, bills and subscriptions do not grow with the days, so each counts once:
 * what was paid this month, or last month's figure when that is higher (it is
 * probably still to come). An auto debit counts once too, whatever its category.
 * Everything else is projected from the daily pace.
 *
 * Returns null in the first days of a month, and on its last day, when the total
 * needs no estimate. Pure and integer-only.
 *
 * @param thisMonth this month's transactions so far.
 * @param lastMonth all of last month's transactions.
 */
fun monthEndEstimate(
    thisMonth: List<Transaction>,
    lastMonth: List<Transaction>,
    categories: List<Category>,
    dayOfMonth: Int,
    daysInMonth: Int,
): Pence? {
    if (dayOfMonth < FIRST_ESTIMATE_DAY || dayOfMonth >= daysInMonth) return null
    val monthlyIds = categories.filter { it.isPaidMonthly }.map { it.id }.toSet()

    fun List<Transaction>.spentIn(categoryId: String) = filter { it.categoryId == categoryId }.sumOf { it.amount.value }

    val monthly = monthlyIds.sumOf { maxOf(thisMonth.spentIn(it), lastMonth.spentIn(it)) }
    val (autoDebits, daily) =
        thisMonth
            .filter { it.categoryId !in monthlyIds }
            .partition { it.source == TransactionSource.AUTO_DEBIT }
            .let { (once, everyDay) -> once.sumOf { it.amount.value } to everyDay.sumOf { it.amount.value } }
    return Pence(monthly + autoDebits + daily * daysInMonth / dayOfMonth)
}
