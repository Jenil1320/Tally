package com.tally.domain.fx

import com.tally.domain.repo.TransactionRepository
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import javax.inject.Inject

/**
 * Fills in the GBP amount of every foreign payment that still waits for a rate.
 * Safe to run at any time and more than once: a payment that already has a GBP
 * amount, from a rate or typed by the user, is never changed.
 */
class ConvertPendingPayments
    @Inject
    constructor(
        private val transactionRepository: TransactionRepository,
        private val exchangeRates: ExchangeRates,
    ) {
        /**
         * @property convertedIds the transactions this run gave a GBP amount.
         * @property tryAgain true when at least one rate could not be fetched for now.
         */
        data class Outcome(
            val convertedIds: List<String>,
            val tryAgain: Boolean,
        )

        suspend operator fun invoke(): Outcome {
            val converted = mutableListOf<String>()
            var tryAgain = false
            for (transaction in transactionRepository.awaitingRate()) {
                val original = transaction.original ?: continue
                val date = transaction.occurredAt.toLocalDateTime(TimeZone.UTC).date
                when (val result = exchangeRates.gbpRate(original.currency, date)) {
                    is RateResult.Found -> {
                        val amount = original.toPence(result.rate)
                        if (transactionRepository.applyRate(transaction.id, amount, result.rate)) converted += transaction.id
                    }
                    RateResult.NotPublished -> Unit
                    RateResult.TryLater -> tryAgain = true
                }
            }
            return Outcome(converted, tryAgain)
        }
    }
