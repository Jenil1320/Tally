package com.tally.domain.model

import com.tally.core.money.Pence
import com.tally.domain.insight.firstOfMonth
import com.tally.domain.insight.lengthOfMonth
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * A payment that leaves an account by itself every month or every year: a Direct Debit,
 * a standing order or a card subscription (ADR-0015). The user sees "recurring payment".
 *
 * @property day the day of the month, 1 to 31. A shorter month uses its last day.
 * @property month 1 to 12 for a payment once a year in that month, or null for every month.
 * @property accountId the account it leaves, or null. The app does not ask for it yet.
 * @property paysCard true when it pays a credit card bill. The purchases on that card
 *   are the spending, so the bill itself is never recorded as a payment.
 * @property startsOn the first day it can be recorded. Earlier dates are left alone.
 */
data class AutoDebit(
    val id: String,
    val name: String,
    val amount: Pence,
    val day: Int,
    val accountId: String?,
    val categoryId: String?,
    val paysCard: Boolean,
    val startsOn: LocalDate,
    val month: Int? = null,
) {
    init {
        require(day in 1..31) { "The day of the month must be 1 to 31, not $day" }
        require(month == null || month in 1..12) { "The month must be 1 to 12, not $month" }
    }

    /** Every date it was due, from [startsOn] up to and including [today], oldest first. */
    fun datesUpTo(today: LocalDate): List<LocalDate> = dates().takeWhile { it <= today }.toList()

    /** The next date it is due. That is [today] if it is due today. */
    fun nextDate(today: LocalDate): LocalDate = dates(maxOf(startsOn, today)).first()

    private fun dates(from: LocalDate = startsOn): Sequence<LocalDate> =
        generateSequence(from.firstOfMonth()) { it.plus(1, DateTimeUnit.MONTH) }
            .filter { month == null || it.monthNumber == month }
            .map { LocalDate(it.year, it.monthNumber, minOf(day, it.lengthOfMonth())) }
            .dropWhile { it < from }
}
