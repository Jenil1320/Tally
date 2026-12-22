package com.tally.ui.screens.home

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.core.time.FakeClock
import com.tally.domain.model.Category
import com.tally.domain.model.NewTransaction
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.fakes.FakeCategoryRepository
import com.tally.fakes.FakeTransactionRepository
import com.tally.util.MainDispatcherExtension
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class HomeViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val utc = TimeZone.UTC
    private val eatingOut = Category("c-eat", "Eating out", 1, true, 1)
    private val transport = Category("c-trn", "Transport", 2, true, 2)
    private val categories = listOf(eatingOut, transport)
    private var counter = 0

    // Tuesday 6 October 2026, midday UTC.
    private val today = LocalDate(2026, 10, 6)

    private fun at(
        date: String,
        time: String = "12:00:00",
    ): Instant = Instant.parse("${date}T${time}Z")

    private fun tx(
        date: String,
        amount: Long,
        categoryId: String? = null,
        myShare: Long? = null,
        merchant: String = "Shop",
    ): Transaction {
        val occurredAt = at(date)
        return Transaction(
            id = "t${counter++}",
            amount = Pence(amount),
            merchant = merchant,
            note = null,
            categoryId = categoryId,
            occurredAt = occurredAt,
            createdAt = occurredAt,
            source = TransactionSource.MANUAL,
            myShare = myShare?.let(::Pence),
        )
    }

    private fun state(vararg transactions: Transaction) =
        homeState(
            transactions.sortedByDescending { it.occurredAt },
            categories,
            today,
            utc,
        )

    @Test fun `the total sums only the current month, at the full amount paid`() {
        val s =
            state(
                tx("2026-10-06", 485, "c-trn"),
                tx("2026-10-05", 6_000, "c-eat", myShare = 1_500),
                tx("2026-09-30", 9_999),
            )
        assertThat(s.monthTotal).isEqualTo(Pence(6_485))
        assertThat(s.monthName).isEqualTo("October")
    }

    @Test fun `the sentence compares with the same point last month`() {
        val s =
            state(
                tx("2026-10-03", 1_500),
                // Inside the same days last month.
                tx("2026-09-04", 1_050),
                // Later in September, so it must not count.
                tx("2026-09-20", 8_000),
            )
        assertThat(s.sentence).isEqualTo("Spent so far. That is £4.50 more than at this point in September.")
    }

    @Test fun `on the last day of a longer month the whole of last month counts`() {
        val s = homeState(listOf(tx("2026-10-31", 1_000), tx("2026-09-30", 3_000)), categories, LocalDate(2026, 10, 31), utc)
        assertThat(s.sentence).isEqualTo("Spent so far. That is £20 less than at this point in September.")
    }

    @Test fun `no comparison when last month had nothing by now`() {
        assertThat(state(tx("2026-10-03", 1_500), tx("2026-09-20", 900)).sentence).isEqualTo("Spent so far.")
    }

    @Test fun `recent shows the five newest with a day in the subtitle`() {
        val s =
            state(
                tx("2026-10-06", 600),
                tx("2026-10-05", 500, "c-eat"),
                tx("2026-10-04", 400),
                tx("2026-10-03", 300),
                tx("2026-10-02", 200),
                tx("2026-10-01", 100),
            )
        assertThat(s.recent.map { it.amount.value }).containsExactly(600L, 500L, 400L, 300L, 200L).inOrder()
        assertThat(s.recent.take(3).map { it.subtitle })
            .containsExactly("Uncategorised, today", "Eating out, yesterday", "Uncategorised, 4 Oct")
            .inOrder()
    }

    @Test fun `an empty ledger says how to start`() {
        val s = state()
        assertThat(s.loaded).isTrue()
        assertThat(s.monthTotal).isEqualTo(Pence.ZERO)
        assertThat(s.sentence).contains("add a payment in Activity")
    }

    @Test fun `the view model follows the ledger and rolls the month on resume`() =
        runTest {
            val clock = FakeClock(at("2026-10-31", "10:00:00").toEpochMilliseconds())
            val repository = FakeTransactionRepository(clock)
            repository.add(NewTransaction(Pence(500), "Late October", occurredAt = at("2026-10-31", "09:00:00")))

            val viewModel = HomeViewModel(repository, FakeCategoryRepository(categories), clock)
            viewModel.uiState.test {
                var current = awaitItem()
                while (!current.loaded) current = awaitItem()
                assertThat(current.monthTotal).isEqualTo(Pence(500))

                clock.setTo(at("2026-11-01", "08:00:00").toEpochMilliseconds())
                viewModel.onResume()
                var rolled = awaitItem()
                while (rolled.monthTotal != Pence.ZERO) rolled = awaitItem()
                assertThat(rolled.monthName).isEqualTo("November")
                cancelAndIgnoreRemainingEvents()
            }
        }
}
