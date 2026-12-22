package com.tally.domain.fx

import kotlinx.datetime.LocalDate
import java.math.BigDecimal

/** Looks up exchange rates into pounds. */
interface ExchangeRates {
    /** Pounds given for one unit of [currency] (an ISO code) on [date]. */
    suspend fun gbpRate(
        currency: String,
        date: LocalDate,
    ): RateResult
}

sealed interface RateResult {
    data class Found(val rate: BigDecimal) : RateResult

    /** The source does not publish this currency. Another try soon will not help. */
    data object NotPublished : RateResult

    /** No connection, or the source had a fault. Try again later. */
    data object TryLater : RateResult
}
