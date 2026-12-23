package com.tally.domain.autodebit

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.core.time.FakeClock
import com.tally.domain.model.AutoDebit
import com.tally.domain.model.NewTransaction
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.fakes.FakeAutoDebitRepository
import com.tally.fakes.FakeTransactionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.junit.jupiter.api.Test

class RecordAutoDebitsTest {
    private val london = TimeZone.of("Europe/London")
    private val rent =
        AutoDebit("rent", "Rent", Pence(145_000), 31, "lloyds", "home", paysCard = false, startsOn = LocalDate(2026, 12, 23))

    private class Phone(vararg debits: AutoDebit) {
        val accounts = FakeAutoDebitRepository(autoDebits = debits.toList())
        val payments = FakeTransactionRepository(FakeClock(0))

        suspend fun runOn(
            time: String,
            zone: TimeZone,
        ) = RecordAutoDebits(accounts, payments, FakeClock(Instant.parse(time).toEpochMilliseconds()))(zone)

        suspend fun all(): List<Transaction> = payments.observeAll().first().reversed()
    }

    private fun Transaction.date() = occurredAt.toLocalDateTime(london).date

    @Test fun `nothing is recorded before the day, and the payment has what the user typed`() =
        runTest {
            val phone = Phone(rent)
            phone.runOn("2026-12-30T23:59:00Z", london)
            assertThat(phone.all()).isEmpty()

            phone.runOn("2026-12-31T00:01:00Z", london)
            val payment = phone.all().single()
            assertThat(payment.date()).isEqualTo(LocalDate(2026, 12, 31))
            assertThat(payment.merchant).isEqualTo("Rent")
            assertThat(payment.amount).isEqualTo(Pence(145_000))
            assertThat(payment.accountId).isEqualTo("lloyds")
            assertThat(payment.categoryId).isEqualTo("home")
            assertThat(payment.source).isEqualTo(TransactionSource.AUTO_DEBIT)
        }

    @Test fun `days missed while the phone was off are recorded, and short months use their last day`() =
        runTest {
            val phone = Phone(rent)
            repeat(3) { phone.runOn("2027-05-01T09:00:00Z", london) }
            assertThat(phone.all().map { it.date().toString() })
                .containsExactly("2026-12-31", "2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30")
                .inOrder()
        }

    @Test fun `a payment that the user deleted or corrected stays that way`() =
        runTest {
            val phone = Phone(rent)
            phone.runOn("2027-01-31T09:00:00Z", london)
            val (december, january) = phone.all()
            phone.payments.softDelete(december.id)
            phone.payments.applyCorrection(january, Pence(150_000))

            phone.runOn("2027-02-01T09:00:00Z", london)

            assertThat(phone.all().map { it.amount }).containsExactly(Pence(150_000))
        }

    @Test fun `a new day or amount changes later months only, and no month is recorded twice`() =
        runTest {
            val phone = Phone(rent.copy(day = 24))
            phone.runOn("2026-12-24T09:00:00Z", london)
            phone.accounts.saveAutoDebit(rent.copy(day = 28, amount = Pence(150_000)))
            phone.runOn("2027-01-28T09:00:00Z", london)

            assertThat(phone.all().map { it.date().toString() to it.amount.value })
                .containsExactly("2026-12-24" to 145_000L, "2027-01-28" to 150_000L)
        }

    @Test fun `a card bill is never spending, and a day before the start is left alone`() =
        runTest {
            val phone = Phone(rent.copy(id = "amex", day = 24, paysCard = true), rent.copy(day = 10))
            phone.runOn("2027-01-09T09:00:00Z", london)
            assertThat(phone.all()).isEmpty()
        }

    @Test fun `the next date is today when it is due today`() {
        assertThat(rent.copy(day = 23).nextDate(LocalDate(2026, 12, 23))).isEqualTo(LocalDate(2026, 12, 23))
        assertThat(rent.copy(day = 22).nextDate(LocalDate(2026, 12, 23))).isEqualTo(LocalDate(2027, 1, 22))
        assertThat(rent.nextDate(LocalDate(2028, 2, 1))).isEqualTo(LocalDate(2028, 2, 29))
    }

    @Test fun `a yearly payment is recorded once a year, and 29 February uses the last day`() =
        runTest {
            val phone = Phone(rent.copy(month = 12, day = 20), rent.copy(id = "leap", month = 2, day = 29))
            phone.runOn("2028-12-20T09:00:00Z", london)
            assertThat(phone.all().map { it.date().toString() })
                .containsExactly("2027-12-20", "2028-12-20", "2027-02-28", "2028-02-29")
        }

    private suspend fun FakeTransactionRepository.applyCorrection(
        payment: Transaction,
        amount: Pence,
    ) = update(
        payment.id,
        NewTransaction(amount, payment.merchant, payment.occurredAt, source = payment.source),
    )
}
