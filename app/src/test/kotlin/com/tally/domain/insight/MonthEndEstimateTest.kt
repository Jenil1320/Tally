package com.tally.domain.insight

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.domain.model.Category
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Test

class MonthEndEstimateTest {
    private val categories =
        listOf(
            Category("rent", "Rent", 9, true, 0),
            Category("bills", "Bills", 4, true, 1),
            Category("food", "Groceries", 0, true, 2),
        )

    private fun tx(
        amount: Long,
        categoryId: String?,
        source: TransactionSource = TransactionSource.MANUAL,
    ) = Transaction(
        id = "x",
        amount = Pence(amount),
        merchant = "m",
        note = null,
        categoryId = categoryId,
        occurredAt = Instant.fromEpochMilliseconds(0),
        createdAt = Instant.fromEpochMilliseconds(0),
        source = source,
    )

    private fun estimate(
        thisMonth: List<Transaction>,
        lastMonth: List<Transaction> = emptyList(),
        day: Int = 10,
    ) = monthEndEstimate(thisMonth, lastMonth, categories, dayOfMonth = day, daysInMonth = 30)

    @Test fun `rent counts once and daily spending is projected`() {
        // £1,450 rent, plus £100 in 10 of 30 days.
        assertThat(estimate(listOf(tx(145_000, "rent"), tx(10_000, "food")))).isEqualTo(Pence(175_000))
    }

    @Test fun `a bill still to come is taken from last month, but never added twice`() {
        val lastMonth = listOf(tx(145_000, "rent"), tx(16_000, "bills"), tx(99_999, "food"))
        // Rent is paid; bills have only started.
        val thisMonth = listOf(tx(145_000, "rent"), tx(3_000, "bills"))
        assertThat(estimate(thisMonth, lastMonth)).isEqualTo(Pence(161_000))
    }

    @Test fun `an auto debit counts once, whatever its category`() {
        val gym = tx(3_000, "food", TransactionSource.AUTO_DEBIT)
        assertThat(estimate(listOf(gym, tx(10_000, "food")))).isEqualTo(Pence(33_000))
    }

    @Test fun `spending with no category is projected`() {
        assertThat(estimate(listOf(tx(1_000, null)))).isEqualTo(Pence(3_000))
    }

    @Test fun `no estimate in the first days or on the last day`() {
        val spent = listOf(tx(1_000, "food"))
        assertThat(estimate(spent, day = 6)).isNull()
        assertThat(estimate(spent, day = 7)).isNotNull()
        assertThat(estimate(spent, day = 29)).isNotNull()
        assertThat(estimate(spent, day = 30)).isNull()
    }

    @Test fun `lengthOfMonth handles month lengths and leap years`() {
        assertThat(LocalDate(2026, 6, 1).lengthOfMonth()).isEqualTo(30)
        assertThat(LocalDate(2026, 1, 31).lengthOfMonth()).isEqualTo(31)
        assertThat(LocalDate(2026, 2, 1).lengthOfMonth()).isEqualTo(28)
        assertThat(LocalDate(2024, 2, 1).lengthOfMonth()).isEqualTo(29)
    }
}
