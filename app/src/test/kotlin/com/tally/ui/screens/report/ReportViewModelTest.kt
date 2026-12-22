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
        pick: CategoryPick? = null,
        limits: Map<String, Pence> = emptyMap(),
        transactions: List<Transaction> = ledger,
        today: LocalDate = november10,
    ) = reportState(transactions, categories, limits, ReportView(month, today, pick), TimeZone.UTC)

    @Test fun `a finished month is compared with the whole month before`() {
        val s = report()
        assertThat(s.title).isEqualTo("October report")
        assertThat(s.total).isEqualTo(Pence(158_000))
        assertThat(s.sentence).isEqualTo("Spent in 4 payments. That is £20.50 less than in September.")
        assertThat(s.canGoForward).isTrue()
    }

    @Test fun `payments are grouped by how they arrived, one dot each, biggest category first`() {
        val groups = report().groups
        assertThat(groups.map { it.name }).containsExactly("Google Pay", "Added by hand").inOrder()
        assertThat(groups[0].count).isEqualTo(3)
        assertThat(groups[0].total).isEqualTo(Pence(13_000))
        assertThat(groups[0].dots.map { it.colorIndex }).containsExactly(1, 1, null).inOrder()
        assertThat(groups.flatMap { it.dots }.all { it.lit }).isTrue()
    }

    @Test fun `picking a category changes the figure and leaves only its dots lit`() {
        val s = report(pick = CategoryPick("eat"))
        assertThat(s.total).isEqualTo(Pence(10_000))
        assertThat(s.sentence).isEqualTo("Spent on eating out, in 2 payments. Your own share was £55.")
        assertThat(s.groups.first { it.name == "Google Pay" }.dots.count { it.lit }).isEqualTo(2)
        // The other group keeps its dots, unlit, so the screen does not jump.
        val byHand = s.groups.first { it.name == "Added by hand" }
        assertThat(byHand.count).isEqualTo(0)
        assertThat(byHand.dots.map { it.lit }).containsExactly(false)
        // The list still shows every category at its own total.
        assertThat(s.categories.map { it.name }).containsExactly("Rent", "Eating out", "Uncategorised").inOrder()
        assertThat(s.categories.filter { it.selected }.map { it.name }).containsExactly("Eating out")
    }

    @Test fun `payments with no category can be picked`() {
        val s = report(pick = CategoryPick(null))
        assertThat(s.total).isEqualTo(Pence(3_000))
        assertThat(s.sentence).isEqualTo("Spent with no category, in 1 payment.")
    }

    @Test fun `a pick is ignored in a month that does not have it`() {
        val s = report(month = LocalDate(2026, 9, 1), pick = CategoryPick("rent"))
        assertThat(s.total).isEqualTo(Pence(160_050))
        assertThat(s.categories.none { it.selected }).isTrue()
    }

    @Test fun `limits say what is left or how far over`() {
        val rows = report(limits = mapOf("eat" to Pence(9_320), "rent" to Pence(150_000))).categories.associateBy { it.name }
        assertThat(rows.getValue("Eating out").limitNote).isEqualTo("£6.80 over your £93.20 limit")
        assertThat(rows.getValue("Eating out").overLimit).isTrue()
        assertThat(rows.getValue("Rent").limitNote).isEqualTo("£50 left of your £1,500 limit")
        assertThat(rows.getValue("Rent").overLimit).isFalse()
        assertThat(rows.getValue("Uncategorised").limitNote).isNull()
    }

    @Test fun `this month compares the same days and gives an estimate`() {
        val s = report(month = LocalDate(2026, 11, 1))
        // £99 in 10 of 30 days is £297, and October's £1,450 rent is still to come.
        assertThat(s.sentence)
            .isEqualTo("Spent in 1 payment. That is £1,351 less than at this point in October. November is on course for about £1,747.")
        assertThat(s.canGoForward).isFalse()
    }

    @Test fun `an empty month says so, and an older year is named`() {
        val s = report(month = LocalDate(2025, 10, 1))
        assertThat(s.title).isEqualTo("October 2025 report")
        assertThat(s.sentence).isEqualTo("No payments in October.")
        assertThat(s.groups).isEmpty()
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
                suspend fun until(title: String): ReportUiState {
                    var state = awaitItem()
                    while (state.title != title) state = awaitItem()
                    return state
                }
                until("November report")
                viewModel.nextMonth()
                viewModel.previousMonth()
                assertThat(until("October report").total).isEqualTo(Pence(700))

                val food = CategoryPick("food")
                viewModel.togglePick(food)
                assertThat(awaitItem().categories.single().selected).isTrue()
                viewModel.togglePick(food)
                assertThat(awaitItem().categories.single().selected).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }
}
