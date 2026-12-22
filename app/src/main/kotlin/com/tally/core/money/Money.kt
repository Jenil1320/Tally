package com.tally.core.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency

/** The app's home currency. Every total is in it, held as [Pence]. */
const val HOME_CURRENCY = "GBP"

/**
 * An amount in any currency, as it was charged. Used at the edges only (a
 * captured payment and its record); all totals stay in [Pence].
 *
 * @property minorUnits the amount in the currency's smallest unit. The number of
 *   decimals depends on the currency: `1250` is EUR 12.50, but JPY 1,250.
 * @property currency the ISO 4217 code, e.g. `EUR`.
 */
data class Money(
    val minorUnits: Long,
    val currency: String,
) {
    /** The exact amount in major units, e.g. `12.50`. */
    fun toDecimal(): BigDecimal = BigDecimal.valueOf(minorUnits, fractionDigits(currency))

    /** Renders with the ISO code, e.g. `EUR 1,234.50`. The code is never ambiguous; `$` is. */
    fun format(): String {
        val plain = toDecimal().toPlainString()
        val whole = plain.substringBefore('.')
        val fraction = plain.substringAfter('.', missingDelimiterValue = "")
        return buildString {
            append(currency).append(' ')
            append(MoneyFormat.groupThousands(whole.toLong()))
            if (fraction.isNotEmpty()) append('.').append(fraction)
        }
    }

    /**
     * Converts to pounds. [gbpRate] is the pounds given for one major unit. The
     * result is rounded to the nearest penny, half up.
     */
    fun toPence(gbpRate: BigDecimal): Pence =
        Pence(
            toDecimal()
                .multiply(gbpRate)
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact(),
        )
}

/** Decimal places the currency uses: 2 for EUR, 0 for JPY, 3 for KWD. */
fun fractionDigits(currency: String): Int = Currency.getInstance(currency).defaultFractionDigits.coerceAtLeast(0)
