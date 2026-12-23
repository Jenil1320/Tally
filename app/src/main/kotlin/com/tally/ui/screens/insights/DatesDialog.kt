package com.tally.ui.screens.insights

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DateRangePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tally.domain.insight.Period
import com.tally.domain.insight.PeriodUnit
import com.tally.ui.components.TText
import com.tally.ui.model.datesLabel
import com.tally.ui.theme.TallyTheme
import kotlinx.datetime.LocalDate

private const val MILLIS_IN_DAY = 86_400_000L

/** Lets the user choose a first and a last day. One day alone is a period too. Days after [today] cannot be chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatesDialog(
    period: Period,
    today: LocalDate,
    onPick: (Period) -> Unit,
    onDismiss: () -> Unit,
) {
    val upToToday =
        remember(today) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.toUtcMillis()

                override fun isSelectableYear(year: Int) = year <= today.year
            }
        }
    val state =
        rememberDateRangePickerState(
            initialSelectedStartDateMillis = period.from.toUtcMillis(),
            initialSelectedEndDateMillis = minOf(period.to, today).toUtcMillis(),
            selectableDates = upToToday,
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedStartDateMillis != null,
                onClick = {
                    state.selectedStartDateMillis?.let { first ->
                        val last = state.selectedEndDateMillis ?: first
                        onPick(Period(PeriodUnit.Custom, first.toUtcDate(), last.toUtcDate()))
                    }
                    onDismiss()
                },
            ) { Text("Show") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatesPicker(state = state, modifier = Modifier.weight(1f))
    }
}

/** The calendar itself, apart from the dialog, so a screenshot test can draw it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatesPicker(
    state: DateRangePickerState,
    modifier: Modifier = Modifier,
) {
    DateRangePicker(
        state = state,
        modifier = modifier,
        title = null,
        headline = {
            TText(
                text = chosenDates(state.selectedStartDateMillis?.toUtcDate(), state.selectedEndDateMillis?.toUtcDate()),
                style = TallyTheme.typography.group,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
        },
        showModeToggle = false,
    )
}

private fun chosenDates(
    first: LocalDate?,
    last: LocalDate?,
): String =
    when {
        first == null -> "Choose the first day"
        last == null -> "${datesLabel(first, first)}, choose the last day"
        else -> datesLabel(first, last)
    }

// The date picker counts in UTC midnights, whatever the phone's time zone.
private fun LocalDate.toUtcMillis(): Long = toEpochDays() * MILLIS_IN_DAY

private fun Long.toUtcDate(): LocalDate = LocalDate.fromEpochDays((this / MILLIS_IN_DAY).toInt())
