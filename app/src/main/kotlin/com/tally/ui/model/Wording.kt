package com.tally.ui.model

import com.tally.core.money.MoneyFormat
import com.tally.core.money.Pence
import com.tally.domain.model.TransactionSource
import kotlinx.datetime.LocalDate
import kotlin.math.abs

/*
 * The short sentences and labels the screens share. An amount inside a sentence
 * is text, so it is formatted here with MoneyFormat. An amount that stands on its
 * own always goes through `TNum`.
 */

/** "October". */
fun monthName(date: LocalDate): String = date.month.name.lowercase().replaceFirstChar { it.uppercase() }

/** "1 payment", "38 payments". */
fun paymentCount(count: Int): String = if (count == 1) "1 payment" else "$count payments"

/** "£300" for whole pounds, "£56.80" otherwise. For amounts inside a sentence. */
fun Pence.inWords(): String = MoneyFormat.format(this).removeSuffix(".00")

/** Whole pounds from £10 up, because the pence only add noise there. "£36", but "£4.50". */
fun Pence.roughly(): String = if (abs(value) < 1_000) inWords() else Pence((value + 50) / 100 * 100).inWords()

/**
 * [total] beside [earlier], as a short phrase: "£36 more than last month".
 * Null when there was no spending to compare with.
 */
fun comparison(
    total: Pence,
    earlier: Pence,
    reference: String,
): String? {
    if (earlier.value <= 0) return null
    val gap = total - earlier
    return when {
        gap.value < 0 -> "${(-gap).roughly()} less than $reference"
        gap.value > 0 -> "${gap.roughly()} more than $reference"
        else -> "The same as $reference"
    }
}

/** How a payment reached the app, in the user's words. */
val TransactionSource.label: String
    get() =
        when (this) {
            TransactionSource.NOTIFICATION -> "Google Pay"
            TransactionSource.MANUAL -> "Added by hand"
            TransactionSource.SMS -> "Bank text message"
            TransactionSource.IMPORT -> "Imported"
            TransactionSource.AUTO_DEBIT -> "Recurring payment"
        }
