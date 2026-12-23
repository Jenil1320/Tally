package com.tally.domain.insight

import com.tally.core.money.Pence
import com.tally.domain.model.Transaction
import kotlinx.datetime.LocalDate

/** A transaction with the calendar day it falls on, so the time zone is applied once. */
data class DatedTransaction(
    val transaction: Transaction,
    val date: LocalDate,
)

fun LocalDate.firstOfMonth(): LocalDate = LocalDate(year, monthNumber, 1)

/** The transactions in the month that starts on [firstOfMonth]. */
fun List<DatedTransaction>.inMonth(firstOfMonth: LocalDate): List<DatedTransaction> = filter { it.date.firstOfMonth() == firstOfMonth }

/** Cash flow: the full amounts paid. */
fun List<DatedTransaction>.total(): Pence = Pence(sumOf { it.transaction.amount.value })
