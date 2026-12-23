package com.tally.ui.model

import com.tally.domain.insight.Grain
import com.tally.domain.insight.Period
import com.tally.domain.insight.PeriodUnit
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

/** `HH:mm` for the given instant in [tz]. */
fun Instant.timeLabel(tz: TimeZone): String {
    val time = toLocalDateTime(tz).time
    return "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
}

/** "Today" / "Yesterday" / "5 Jan" (or "5 Jan 2025" if not the current year). */
fun dayLabel(
    date: LocalDate,
    today: LocalDate,
): String =
    when (date) {
        today -> "Today"
        today.minus(1, DateTimeUnit.DAY) -> "Yesterday"
        else -> {
            val month = date.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)
            if (date.year == today.year) {
                "${date.dayOfMonth} $month"
            } else {
                "${date.dayOfMonth} $month ${date.year}"
            }
        }
    }

/** A day group's title: "Today", "Yesterday" or "Monday 16 November" (with the year if it is not this one). */
fun dayTitle(
    date: LocalDate,
    today: LocalDate,
): String =
    when (date) {
        today -> "Today"
        today.minus(1, DateTimeUnit.DAY) -> "Yesterday"
        else -> {
            val year = if (date.year == today.year) "" else " ${date.year}"
            "${weekdayName(date)} ${date.dayOfMonth} ${monthName(date)}$year"
        }
    }

/** "December 2026". */
fun monthAndYear(date: LocalDate): String = "${monthName(date)} ${date.year}"

/** "Dec". */
fun shortMonth(date: LocalDate): String = monthName(date).take(3)

/** "14 Dec". */
internal fun shortDate(date: LocalDate): String = "${date.dayOfMonth} ${shortMonth(date)}"

/** "14 Dec 2026", "3 Nov to 14 Dec 2026", "28 Dec 2025 to 3 Jan 2026". */
fun datesLabel(
    from: LocalDate,
    to: LocalDate,
): String =
    when {
        from == to -> "${shortDate(to)} ${to.year}"
        from.year != to.year -> "${shortDate(from)} ${from.year} to ${shortDate(to)} ${to.year}"
        from.month == to.month -> "${from.dayOfMonth} to ${shortDate(to)} ${to.year}"
        else -> "${shortDate(from)} to ${shortDate(to)} ${to.year}"
    }

/** What a period is called. It always has the year. */
val Period.label: String
    get() =
        when (unit) {
            PeriodUnit.Month -> monthAndYear(from)
            PeriodUnit.Year -> from.year.toString()
            PeriodUnit.Week, PeriodUnit.Custom -> datesLabel(from, to)
        }

/** What one part of a chart is called. */
fun partLabel(
    part: ClosedRange<LocalDate>,
    grain: Grain,
): String =
    when (grain) {
        Grain.Day -> "${weekdayName(part.start)} ${part.start.dayOfMonth} ${monthAndYear(part.start)}"
        Grain.Week -> datesLabel(part.start, part.endInclusive)
        Grain.Month -> monthAndYear(part.start)
        Grain.Year -> part.start.year.toString()
    }

/** "Monday". */
fun weekdayName(date: LocalDate): String = date.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
