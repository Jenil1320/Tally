package com.tally.ui.screens.insights

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.core.time.FakeClock
import com.tally.domain.insight.Period
import com.tally.domain.insight.PeriodUnit
import com.tally.domain.model.Category
import com.tally.domain.model.NewTransaction
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.fakes.FakeCategoryLimitStore
import com.tally.fakes.FakeCategoryRepository
import com.tally.fakes.FakeTransactionRepository
import com.tally.ui.components.axisTicks
import com.tally.util.MainDispatcherExtension
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class InsightsStateTest {
    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val categories =
        listOf(
            Category("eat", "Eating out", 1, true, 0),
            Category("rent", "Rent", 9, true, 1),
            Category("food", "Groceries", 0, true, 2),
        )
    private val october = Period.of(PeriodUnit.Month, LocalDate(2026, 10, 1))
    private val november10 = LocalDate(2026, 11, 10)
    private var counter = 0

    private fun tx(
        at: String,
        amount: Long,
        categoryId: String?,
        source: TransactionSource = TransactionSource.NOTIFICATION,
        myShare: Long? = null,
        merchant: String = "Shop",
    ): Transaction {
        val time = Instant.parse(if ('T' in at) at else "${at}T12:00:00Z")
        return Transaction("t${counter++}", Pence(amount), merchant, null, categoryId, time, time, source, myShare?.let(::Pence))
    }

    private val ledger =
        listOf(
            tx("2026-11-02", 9_900, "food"),
            tx("2026-10-20T19:30:00Z", 6_000, "eat", myShare = 1_500, merchant = "TESCO"),
            tx("2026-10-19", 4_000, "eat", merchant = "Tesco "),
            tx("2026-10-12", 3_000, null),
            tx("2026-10-01", 145_000, "rent", TransactionSource.MANUAL),
            tx("2026-09-15", 160_050, "food"),
        )

    private fun insights(
        period: Period = october,
        filter: SpendFilter = SpendFilter.All,
        by: SpendBy = SpendBy.Categories,
        limits: Map<String, Pence> = emptyMap(),
        today: LocalDate = november10,
    ) = insightsState(ledger, categories, limits, InsightsView(period, today, filter, by), TimeZone.UTC)

    @Test fun `a finished month is compared with the whole month before, and both have a year`() {
        val s = insights()
        assertThat(s.title).isEqualTo("October 2026")
        assertThat(s.total).isEqualTo(Pence(158_000))
        assertThat(s.sentence).isEqualTo("£21 less than September 2026")
        assertThat(s.canGoBack).isTrue()
        assertThat(s.canGoForward).isTrue()
    }

    @Test fun `this month gives an estimate for its end`() {
        val s = insights(Period.of(PeriodUnit.Month, november10))
        // £99 in 10 of 30 days is £297, and October's £1,450 rent is still to come.
        assertThat(s.sentence).isEqualTo("£1,351 less than this time last month. About £1,750 by the end of November")
        assertThat(s.canGoForward).isFalse()
    }

    @Test fun `any dates can be a period, and the figures agree with each other`() {
        val s = insights(Period(PeriodUnit.Custom, LocalDate(2026, 10, 12), LocalDate(2026, 10, 21)))
        assertThat(s.title).isEqualTo("12 to 21 Oct 2026")
        assertThat(s.total).isEqualTo(Pence(13_000))
        assertThat(checkNotNull(s.chart).parts.sumOf { it.total.value }).isEqualTo(13_000)
        assertThat(s.rows.sumOf { it.total.value }).isEqualTo(13_000)
        assertThat(s.facts.map { it.value }).containsExactly("3", "£43.33", "£13", "7").inOrder()
    }

    @Test fun `days before the first payment in the app are not days without a payment`() {
        // From 15 September to 10 November is 57 days, and 6 of them have a payment.
        assertThat(insights(Period.of(PeriodUnit.Year, november10)).facts.last().value).isEqualTo("51")
    }

    @Test fun `a filter narrows every figure and stays on offer`() {
        val s = insights(filter = SpendFilter.Of("eat"))
        assertThat(s.total).isEqualTo(Pence(10_000))
        assertThat(s.rows.single().name).isEqualTo("Eating out")
        assertThat(checkNotNull(s.chart).parts.sumOf { it.total.value }).isEqualTo(10_000)
        assertThat(s.changes).isEmpty()
        assertThat(s.filters.map { it.label })
            .containsExactly("All", "Without bills", "Eating out", "Rent", "Uncategorised")
            .inOrder()
        assertThat(insights(Period.of(PeriodUnit.Year, LocalDate(2025, 1, 1)), SpendFilter.Of("eat")).filters.map { it.label })
            .containsExactly("All", "Eating out")
    }

    @Test fun `categories can be chosen together, and a second tap takes one away`() {
        fun InsightsUiState.tap(label: String) = filters.single { it.label == label }.tap
        val eating = insights(filter = insights().tap("Eating out"))
        val both = insights(filter = eating.tap("Uncategorised"))
        assertThat(both.total).isEqualTo(Pence(13_000))
        assertThat(both.filters.filter { it.chosen }.map { it.label }).containsExactly("Eating out", "Uncategorised")
        assertThat(both.rows.map { it.name }).containsExactly("Eating out", "Uncategorised").inOrder()

        assertThat(both.tap("Eating out")).isEqualTo(SpendFilter.Of(null))
        assertThat(eating.tap("Eating out")).isEqualTo(SpendFilter.All)
        assertThat(both.tap("All")).isEqualTo(SpendFilter.All)
        assertThat(insights(filter = SpendFilter.WithoutBills).tap("Rent")).isEqualTo(SpendFilter.Of("rent"))
    }

    @Test fun `auto debits are on offer only when there are some`() {
        val gym = tx("2026-10-05", 3_000, "food", TransactionSource.AUTO_DEBIT)
        val view = InsightsView(october, november10, SpendFilter.AutoDebits)
        val s = insightsState(ledger + gym, categories, emptyMap(), view, TimeZone.UTC)
        assertThat(s.total).isEqualTo(Pence(3_000))
        assertThat(s.filters.single { it.chosen }.label).isEqualTo("Auto debits")
        assertThat(insights().filters.map { it.label }).doesNotContain("Auto debits")
    }

    @Test fun `without bills also leaves out rent`() {
        assertThat(insights(filter = SpendFilter.WithoutBills).total).isEqualTo(Pence(13_000))
    }

    @Test fun `by category, a passed limit replaces the note`() {
        val rows = insights(limits = mapOf("eat" to Pence(9_320), "rent" to Pence(150_000))).rows.associateBy { it.name }
        assertThat(rows.keys).containsExactly("Rent", "Eating out", "Uncategorised").inOrder()
        assertThat(rows.getValue("Eating out").overNote).isEqualTo("£6.80 over limit")
        assertThat(rows.getValue("Eating out").note).isEqualTo("Your share £55")
        assertThat(rows.getValue("Rent").overNote).isNull()
        assertThat(rows.getValue("Rent").note).isEqualTo("92%, 1 payment")
    }

    @Test fun `a monthly limit is not used for a year`() {
        val year = insights(Period.of(PeriodUnit.Year, november10), limits = mapOf("eat" to Pence(100)))
        assertThat(year.rows.mapNotNull { it.overNote }).isEmpty()
    }

    @Test fun `by shop, spelling does not split a shop, and by account each has its payments`() {
        val shops = insights(by = SpendBy.Shops, filter = SpendFilter.Of("eat")).rows
        assertThat(shops.single().name).isEqualTo("TESCO")
        assertThat(shops.single().note).isEqualTo("100%, 2 payments")
        assertThat(insights(by = SpendBy.Accounts).rows.map { it.name to it.total.value })
            .containsExactly("Added by hand" to 145_000L, "Google Pay" to 13_000L)
            .inOrder()
    }

    @Test fun `what changed names the largest change first, also for a category with no payment now`() {
        assertThat(insights().changes.map { it.name to it.change.value })
            .containsExactly("Groceries" to -160_050L, "Rent" to 145_000L, "Eating out" to 10_000L, "Uncategorised" to 3_000L)
            .inOrder()
    }

    @Test fun `times count only payments with an exact time`() {
        val times = insights().times
        assertThat(times.sumOf { it.sum() }).isEqualTo(3)
        // 20 October 2026 is a Tuesday.
        assertThat(times[1][DayPart.Evening.ordinal]).isEqualTo(1)
    }

    @Test fun `a year has twelve columns, and each opens its month`() {
        val chart = checkNotNull(insights(Period.of(PeriodUnit.Year, november10)).chart)
        assertThat(chart.parts).hasSize(12)
        assertThat(chart.parts[9].opens).isEqualTo(october)
        assertThat(chart.parts.map { it.ahead }.count { it }).isEqualTo(1)
    }

    @Test fun `an empty period says so`() {
        val s = insights(Period.of(PeriodUnit.Month, LocalDate(2025, 10, 1)))
        assertThat(s.title).isEqualTo("October 2025")
        assertThat(s.empty).isTrue()
        assertThat(s.sentence).isEqualTo("No payments in this period")
        assertThat(s.canGoBack).isFalse()
    }

    @Test fun `axis amounts are clean and reach the highest value`() {
        assertThat(axisTicks(0)).containsExactly(0L, 100L).inOrder()
        assertThat(axisTicks(145_000)).containsExactly(0L, 50_000L, 100_000L, 150_000L).inOrder()
        assertThat(axisTicks(3_840)).containsExactly(0L, 1_000L, 2_000L, 3_000L, 4_000L).inOrder()
    }

    @Test fun `the view model moves between periods and never past today`() =
        runTest {
            val clock = FakeClock(Instant.parse("2026-11-10T12:00:00Z").toEpochMilliseconds())
            val repository = FakeTransactionRepository(clock)
            repository.add(NewTransaction(Pence(700), "Shop", occurredAt = Instant.parse("2026-10-10T12:00:00Z"), categoryId = "food"))
            val viewModel =
                InsightsViewModel(
                    repository,
                    FakeCategoryRepository(categories),
                    FakeCategoryLimitStore(),
                    clock,
                    UnconfinedTestDispatcher(),
                )
            viewModel.uiState.test {
                suspend fun until(title: String): InsightsUiState {
                    var state = awaitItem()
                    while (state.title != title) state = awaitItem()
                    return state
                }
                until("November 2026")
                viewModel.next()
                viewModel.previous()
                assertThat(until("October 2026").total).isEqualTo(Pence(700))
                viewModel.showUnit(PeriodUnit.Year)
                assertThat(until("2026").total).isEqualTo(Pence(700))
                // From a whole year the month on offer is this one, not December.
                viewModel.showUnit(PeriodUnit.Month)
                until("November 2026")
                cancelAndIgnoreRemainingEvents()
            }
        }
}
