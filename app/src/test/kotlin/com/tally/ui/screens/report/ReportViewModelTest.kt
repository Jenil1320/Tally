package com.tally.ui.screens.report

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.core.time.FakeClock
import com.tally.domain.model.Category
import com.tally.domain.model.NewTransaction
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.fakes.FakeCategoryLimitStore
import com.tally.fakes.FakeCategoryRepository
import com.tally.fakes.FakeTransactionRepository
import com.tally.ui.components.donutSweeps
import com.tally.util.MainDispatcherExtension
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class ReportViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val categories =
        listOf(
            Category("eat", "Eating out", 1, true, 0),
            Category("rent", "Rent", 9, true, 1),
            Category("food", "Groceries", 0, true, 2),
        )
    private val october = LocalDate(2026, 10, 1)
    private val november10 = LocalDate(2026, 11, 10)
    private var counter = 0

    private fun tx(
        date: String,
        amount: Long,
        categoryId: String?,
        source: TransactionSource = TransactionSource.NOTIFICATION,
        myShare: Long? = null,
    ): Transaction {
        val at = Instant.parse("${date}T12:00:00Z")
        return Transaction("t${counter++}", Pence(amount), "Shop", null, categoryId, at, at, source, myShare?.let(::Pence))
    }

    private val ledger =
        listOf(
            tx("2026-11-02", 9_900, "food"),
            tx("2026-10-20", 6_000, "eat", myShare = 1_500),
            tx("2026-10-19", 4_000, "eat"),
            tx("2026-10-12", 3_000, null),
            tx("2026-10-01", 145_000, "rent", TransactionSource.MANUAL),
            tx("2026-09-15", 160_050, "food"),
        )

    private fun report(
        month: LocalDate = october,
        by: ReportBy = ReportBy.Categories,
        limits: Map<String, Pence> = emptyMap(),
        transactions: List<Transaction> = ledger,
        today: LocalDate = november10,
    ) = reportState(transactions, categories, limits, ReportView(month, today, by), TimeZone.UTC)

    @Test fun `a finished month is compared with the whole month before`() {
        val s = report()
        assertThat(s.month).isEqualTo("October")
        assertThat(s.total).isEqualTo(Pence(158_000))
        assertThat(s.sentence).isEqualTo("£21 less than September")
        assertThat(s.canGoForward).isTrue()
    }

    @Test fun `by category, the largest comes first and the parts make the whole`() {
        val rows = report().rows
        assertThat(rows.map { it.name }).containsExactly("Rent", "Eating out", "Uncategorised").inOrder()
        assertThat(rows.map { it.mark })
            .containsExactly(ReportMark.OfCategory(9), ReportMark.OfCategory(1), ReportMark.OfCategory(null))
            .inOrder()
        assertThat(rows.sumOf { it.total.value }).isEqualTo(158_000)
        assertThat(rows.sumOf { it.fraction.toDouble() }).isWithin(1e-4).of(1.0)
    }

    @Test fun `by account, each has its number of payments`() {
        val rows = report(by = ReportBy.Accounts).rows
        assertThat(rows.map { Triple(it.name, it.note, it.total.value) })
            .containsExactly(Triple("Added by hand", "1 payment", 145_000L), Triple("Google Pay", "3 payments", 13_000L))
            .inOrder()
    }

    @Test fun `only a passed limit is mentioned, beside the user's own share`() {
        val rows = report(limits = mapOf("eat" to Pence(9_320), "rent" to Pence(150_000))).rows.associateBy { it.name }
        assertThat(rows.getValue("Eating out").overNote).isEqualTo("£6.80 over limit")
        assertThat(rows.getValue("Eating out").note).isEqualTo("Your share £55")
        assertThat(rows.getValue("Rent").overNote).isNull()
        assertThat(rows.getValue("Rent").note).isNull()
    }

    @Test fun `this month gives an estimate for its end`() {
        val s = report(month = LocalDate(2026, 11, 1))
        // £99 in 10 of 30 days is £297, and October's £1,450 rent is still to come.
        assertThat(s.sentence).isEqualTo("About £1,750 by the end of November")
        assertThat(s.canGoForward).isFalse()
    }

    @Test fun `an empty month says so, and an older year is named`() {
        val s = report(month = LocalDate(2025, 10, 1))
        assertThat(s.month).isEqualTo("October 2025")
        assertThat(s.sentence).isEqualTo("No payments in October")
        assertThat(s.rows).isEmpty()
    }

    @Test fun `a very small part of the ring is still wide enough to see`() {
        val sweeps = donutSweeps(listOf(0.999f, 0.001f))
        assertThat(sweeps[1]).isAtLeast(3f)
        // Two gaps of 2.3 degrees complete the circle.
        assertThat(sweeps.sum()).isWithin(0.01f).of(355.4f)
        assertThat(donutSweeps(listOf(1f))).containsExactly(360f)
    }

    @Test fun `the view model moves between months and never past this one`() =
        runTest {
            val clock = FakeClock(Instant.parse("2026-11-10T12:00:00Z").toEpochMilliseconds())
            val repository = FakeTransactionRepository(clock)
            repository.add(NewTransaction(Pence(700), "Shop", occurredAt = Instant.parse("2026-10-10T12:00:00Z"), categoryId = "food"))
            val viewModel =
                ReportViewModel(
                    repository,
                    FakeCategoryRepository(categories),
                    FakeCategoryLimitStore(),
                    clock,
                    UnconfinedTestDispatcher(),
                )
            viewModel.uiState.test {
                suspend fun until(month: String): ReportUiState {
                    var state = awaitItem()
                    while (state.month != month) state = awaitItem()
                    return state
                }
                until("November")
                viewModel.nextMonth()
                viewModel.previousMonth()
                assertThat(until("October").total).isEqualTo(Pence(700))

                viewModel.showBy(ReportBy.Accounts)
                assertThat(awaitItem().rows.single().name).isEqualTo("Added by hand")
                cancelAndIgnoreRemainingEvents()
            }
        }
}
