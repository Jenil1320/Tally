package com.tally.domain.fx

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Money
import com.tally.core.money.Pence
import com.tally.core.time.FakeClock
import com.tally.domain.model.NewTransaction
import com.tally.fakes.FakeTransactionRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class ConvertPendingPaymentsTest {
    private val transactions = FakeTransactionRepository(FakeClock(1_000))
    private val asked = mutableListOf<Pair<String, LocalDate>>()
    private val results = mutableMapOf<String, RateResult>()
    private val rates =
        object : ExchangeRates {
            override suspend fun gbpRate(
                currency: String,
                date: LocalDate,
            ): RateResult {
                asked += currency to date
                return results.getValue(currency)
            }
        }
    private val convert = ConvertPendingPayments(transactions, rates)

    private suspend fun add(
        currency: String,
        amount: Long = 0,
    ) = transactions.add(
        NewTransaction(
            amount = Pence(amount),
            merchant = "Shop",
            occurredAt = Instant.parse("2026-12-20T13:00:00Z"),
            original = Money(1250, currency),
        ),
    )

    @Test fun `uses the rate for the day of the payment`() =
        runTest {
            results["EUR"] = RateResult.Found(BigDecimal("0.83483"))
            val id = add("EUR")

            assertThat(convert()).isEqualTo(ConvertPendingPayments.Outcome(listOf(id), tryAgain = false))
            assertThat(asked).containsExactly("EUR" to LocalDate(2026, 12, 20))
            assertThat(transactions.findById(id)!!.amount).isEqualTo(Pence(1044))
        }

    @Test fun `one failed rate does not stop the others, and asks for another try`() =
        runTest {
            results["USD"] = RateResult.TryLater
            results["EUR"] = RateResult.Found(BigDecimal("0.83483"))
            val dollars = add("USD")
            val euros = add("EUR")

            assertThat(convert()).isEqualTo(ConvertPendingPayments.Outcome(listOf(euros), tryAgain = true))
            assertThat(transactions.findById(dollars)!!.awaitingRate).isTrue()
        }

    @Test fun `an unpublished currency stays in its own currency with no endless retry`() =
        runTest {
            results["KPW"] = RateResult.NotPublished
            val id = add("KPW")

            assertThat(convert()).isEqualTo(ConvertPendingPayments.Outcome(emptyList(), tryAgain = false))
            assertThat(transactions.findById(id)!!.awaitingRate).isTrue()
        }

    @Test fun `a second run and a payment with a GBP amount make no request`() =
        runTest {
            results["EUR"] = RateResult.Found(BigDecimal("0.83483"))
            add("EUR", amount = 1100)
            add("EUR")
            convert()
            convert()
            assertThat(asked).hasSize(1)
        }

    @Test fun `a payment worth less than half a penny is converted once`() =
        runTest {
            results["VND"] = RateResult.Found(BigDecimal("0.000001"))
            val id = add("VND")
            convert()
            convert()
            assertThat(asked).hasSize(1)
            assertThat(transactions.findById(id)!!.awaitingRate).isFalse()
        }
}
