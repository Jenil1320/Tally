package com.tally.domain.autodebit

import com.tally.core.time.Clock
import com.tally.domain.model.AutoDebit
import com.tally.domain.model.NewTransaction
import com.tally.domain.model.TransactionSource
import com.tally.domain.repo.AutoDebitRepository
import com.tally.domain.repo.TransactionRepository
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/**
 * Records each auto debit on its day, and the days that were missed while the phone was off.
 *
 * The id of the payment holds the auto debit and the month, so a run can repeat with no
 * effect: a month is never recorded twice, and a payment that the user changed or
 * deleted stays as they left it.
 */
class RecordAutoDebits
    @Inject
    constructor(
        private val autoDebitRepository: AutoDebitRepository,
        private val transactionRepository: TransactionRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(timeZone: TimeZone = TimeZone.currentSystemDefault()) {
            val today = clock.now().toLocalDateTime(timeZone).date
            autoDebitRepository.observeAutoDebits().first().filterNot { it.paysCard }.forEach { debit ->
                debit.datesUpTo(today).forEach { date ->
                    transactionRepository.addOnce(debit.paymentId(date), debit.paymentOn(date, timeZone))
                }
            }
        }

        private fun AutoDebit.paymentId(date: LocalDate): String = "$id-${date.year}-${date.monthNumber}"

        private fun AutoDebit.paymentOn(
            date: LocalDate,
            timeZone: TimeZone,
        ) = NewTransaction(
            amount = amount,
            merchant = name,
            occurredAt = date.atStartOfDayIn(timeZone),
            categoryId = categoryId,
            source = TransactionSource.AUTO_DEBIT,
            accountId = accountId,
        )
    }
