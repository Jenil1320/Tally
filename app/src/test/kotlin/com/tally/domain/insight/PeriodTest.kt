package com.tally.domain.insight

import com.google.common.truth.Truth.assertThat
import com.tally.ui.model.label
import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Test

class PeriodTest {
    private val today = LocalDate(2026, 12, 23)

    @Test fun `weeks start on Monday and can cross a year`() {
        val week = Period.of(PeriodUnit.Week, LocalDate(2026, 1, 1))
        assertThat(week.from).isEqualTo(LocalDate(2025, 12, 29))
        assertThat(week.label).isEqualTo("29 Dec 2025 to 4 Jan 2026")
        assertThat(week.next().label).isEqualTo("5 to 11 Jan 2026")
    }

    @Test fun `the month before March is a whole February`() {
        val february = Period.of(PeriodUnit.Month, LocalDate(2028, 3, 31)).previous()
        assertThat(february.to).isEqualTo(LocalDate(2028, 2, 29))
        assertThat(february.label).isEqualTo("February 2028")
    }

    @Test fun `chosen dates move by their own length`() {
        val dates = Period(PeriodUnit.Custom, LocalDate(2026, 11, 3), LocalDate(2026, 12, 14))
        assertThat(dates.label).isEqualTo("3 Nov to 14 Dec 2026")
        assertThat(dates.previous().to).isEqualTo(LocalDate(2026, 11, 2))
        assertThat(dates.previous().days).isEqualTo(dates.days)
        assertThat(dates.previous().next()).isEqualTo(dates)
    }

    @Test fun `a running period is compared with the same number of days`() {
        val month = Period.of(PeriodUnit.Month, today)
        assertThat(month.comparedWith(today).to).isEqualTo(LocalDate(2026, 11, 23))
        assertThat(month.previous().comparedWith(today)).isEqualTo(Period.of(PeriodUnit.Month, LocalDate(2026, 10, 5)))
        // Day 31 has no match in a shorter month, so the comparison stops at that month's end.
        val march31 = LocalDate(2026, 3, 31)
        assertThat(Period.of(PeriodUnit.Month, march31).comparedWith(march31).to).isEqualTo(LocalDate(2026, 2, 28))
    }

    @Test fun `parts cover every day once, whatever the length`() {
        for (length in listOf(1, 31, 32, 124, 125, 1_098, 1_099, 3_000)) {
            val period = Period(PeriodUnit.Custom, LocalDate.fromEpochDays(20_000), LocalDate.fromEpochDays(20_000 + length - 1))
            val days = period.parts().flatMap { part -> (part.start.toEpochDays()..part.endInclusive.toEpochDays()).toList() }
            assertThat(days).isEqualTo((20_000 until 20_000 + length).toList())
            assertThat(period.parts().size).isAtMost(38)
        }
    }
}
