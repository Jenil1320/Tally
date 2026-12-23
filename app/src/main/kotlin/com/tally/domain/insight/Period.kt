package com.tally.domain.insight

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** The kinds of period the user can look at. [Custom] is any first and last day they choose. */
enum class PeriodUnit { Week, Month, Year, Custom }

/** A run of days, [from] and [to] included. */
data class Period(
    val unit: PeriodUnit,
    val from: LocalDate,
    val to: LocalDate,
) {
    init {
        require(from <= to) { "A period cannot end ($to) before it starts ($from)" }
    }

    val days: Int get() = from.daysUntil(to) + 1

    operator fun contains(date: LocalDate): Boolean = date in from..to

    /** The period of the same kind just before this one. Chosen dates move back by their own length. */
    fun previous(): Period = shifted(-1)

    /** The period of the same kind just after this one. */
    fun next(): Period = shifted(1)

    /**
     * What to compare this period with: the one before it. While this period is still
     * running, only the same number of days, so half a month is not set against a whole one.
     */
    fun comparedWith(today: LocalDate): Period {
        val earlier = previous()
        if (today !in this) return earlier
        val sameLength = earlier.from.plus(from.daysUntil(today), DateTimeUnit.DAY)
        return earlier.copy(to = minOf(sameLength, earlier.to))
    }

    private fun shifted(steps: Int): Period =
        when (unit) {
            PeriodUnit.Week -> of(unit, from.plus(steps * DAYS_IN_WEEK, DateTimeUnit.DAY))
            PeriodUnit.Month -> of(unit, from.plus(steps, DateTimeUnit.MONTH))
            PeriodUnit.Year -> of(unit, from.plus(steps, DateTimeUnit.YEAR))
            PeriodUnit.Custom ->
                copy(from = from.plus(steps * days, DateTimeUnit.DAY), to = to.plus(steps * days, DateTimeUnit.DAY))
        }

    companion object {
        /** The week (from Monday), month or year that holds [date]. For [PeriodUnit.Custom], that one day. */
        fun of(
            unit: PeriodUnit,
            date: LocalDate,
        ): Period =
            when (unit) {
                PeriodUnit.Week -> {
                    val monday = date.minus(date.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
                    Period(unit, monday, monday.plus(DAYS_IN_WEEK - 1, DateTimeUnit.DAY))
                }
                PeriodUnit.Month -> Period(unit, date.firstOfMonth(), date.lastOfMonth())
                PeriodUnit.Year -> Period(unit, LocalDate(date.year, 1, 1), LocalDate(date.year, 12, 31))
                PeriodUnit.Custom -> Period(unit, date, date)
            }
    }
}

private const val DAYS_IN_WEEK = 7

private fun LocalDate.lastOfMonth(): LocalDate = LocalDate(year, monthNumber, lengthOfMonth())

/** How long each column of a chart is. */
enum class Grain { Day, Week, Month, Year }

/** The grain that gives a period enough columns to show a shape, and few enough to touch. */
fun Period.grain(): Grain =
    when {
        days <= 31 -> Grain.Day
        days <= 124 -> Grain.Week
        days <= 3 * 366 -> Grain.Month
        else -> Grain.Year
    }

/** Cuts a period into parts of one [grain]. The first and last part can be shorter than the rest. */
fun Period.parts(grain: Grain = grain()): List<ClosedRange<LocalDate>> =
    buildList {
        var start = from
        while (start <= to) {
            val next =
                when (grain) {
                    Grain.Day -> start.plus(1, DateTimeUnit.DAY)
                    Grain.Week -> start.plus(DAYS_IN_WEEK, DateTimeUnit.DAY)
                    Grain.Month -> start.firstOfMonth().plus(1, DateTimeUnit.MONTH)
                    Grain.Year -> LocalDate(start.year + 1, 1, 1)
                }
            add(start..minOf(next.minus(1, DateTimeUnit.DAY), to))
            start = next
        }
    }

/** The payments made in [period]. */
fun List<DatedTransaction>.within(period: Period): List<DatedTransaction> = filter { it.date in period }
