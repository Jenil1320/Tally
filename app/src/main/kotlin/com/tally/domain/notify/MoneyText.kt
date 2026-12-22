package com.tally.domain.notify

import com.tally.core.money.Money
import com.tally.core.money.fractionDigits
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency
import java.util.Locale

/**
 * Currency symbols, each with the currencies it can mean. The first one is the
 * default. The others are chosen only when the phone is in that country. ISO
 * codes ("CHF 12.50") need no entry here.
 */
private val SYMBOLS: Map<String, List<String>> =
    mapOf(
        "£" to listOf("GBP"),
        "€" to listOf("EUR"),
        "US$" to listOf("USD"),
        "A$" to listOf("AUD"),
        "AU$" to listOf("AUD"),
        "C$" to listOf("CAD"),
        "CA$" to listOf("CAD"),
        "NZ$" to listOf("NZD"),
        "HK$" to listOf("HKD"),
        "S$" to listOf("SGD"),
        "SG$" to listOf("SGD"),
        "NT$" to listOf("TWD"),
        "MX$" to listOf("MXN"),
        "R$" to listOf("BRL"),
        "$" to listOf("USD", "CAD", "AUD", "NZD", "SGD", "HKD", "TWD", "MXN", "ARS", "CLP", "COP"),
        "JP¥" to listOf("JPY"),
        "CN¥" to listOf("CNY"),
        "¥" to listOf("JPY", "CNY"),
        // The full-width yen sign.
        "\uFFE5" to listOf("JPY", "CNY"),
        "₹" to listOf("INR"),
        "Rs." to listOf("INR", "PKR", "LKR", "NPR", "MUR"),
        "Rs" to listOf("INR", "PKR", "LKR", "NPR", "MUR"),
        "₩" to listOf("KRW"),
        "₺" to listOf("TRY"),
        "₫" to listOf("VND"),
        "฿" to listOf("THB"),
        "₱" to listOf("PHP"),
        "₪" to listOf("ILS"),
        "₴" to listOf("UAH"),
        "₦" to listOf("NGN"),
        "₽" to listOf("RUB"),
        "₸" to listOf("KZT"),
        "₾" to listOf("GEL"),
        "₡" to listOf("CRC"),
        "GH₵" to listOf("GHS"),
        "RM" to listOf("MYR"),
        "Rp" to listOf("IDR"),
        "zł" to listOf("PLN"),
        "Kč" to listOf("CZK"),
        "Ft" to listOf("HUF"),
        "lei" to listOf("RON"),
        "kr." to listOf("DKK", "SEK", "NOK", "ISK"),
        "kr" to listOf("SEK", "NOK", "DKK", "ISK"),
    )

private val ISO_CODES: Set<String> =
    Currency.getAvailableCurrencies()
        .filter { it.defaultFractionDigits >= 0 } // drops gold, test codes and the like
        .map { it.currencyCode }
        .toSet()

/** Every symbol and code, longest first, so "US$" wins over "$". */
private val TOKEN: String = (SYMBOLS.keys + ISO_CODES).sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }

private const val NUMBER = """[0-9]+(?:[.,'’][0-9]+)*"""

private val PREFIXED = """(?<![A-Za-z])(?:$TOKEN)\s?$NUMBER"""
private val SUFFIXED = """(?<![0-9.,A-Za-z])$NUMBER\s?(?:$TOKEN)(?![A-Za-z]|\s?[0-9])"""

/** Matches one amount with its currency on either side. Has no capturing groups, so it can be embedded. */
internal val MONEY_PATTERN: String = "(?:$PREFIXED|$SUFFIXED)"

private val MONEY_REGEX = Regex(MONEY_PATTERN)
private val NUMBER_REGEX = Regex(NUMBER)
private val DIGIT_GROUP_SPACE = Regex("(?<=[0-9])[\u00a0\u202f](?=[0-9])")
private val HARD_SPACE = Regex("[\u00a0\u202f]")

/**
 * Android puts non-breaking spaces inside formatted amounts ("CHF 12.50",
 * "1 234,50 kr"). Drops those between digits and turns the rest into plain spaces.
 */
internal fun normaliseSpaces(text: String): String = text.replace(DIGIT_GROUP_SPACE, "").replace(HARD_SPACE, " ")

/**
 * The first amount in [text], or null. [text] must already be through
 * [normaliseSpaces]. [countryIso] is where the phone is (`ca`, `se`); it settles
 * a symbol that several currencies share.
 */
internal fun findMoney(
    text: String,
    countryIso: String?,
): Money? {
    val match = MONEY_REGEX.find(text)?.value ?: return null
    val number = NUMBER_REGEX.find(match)?.value ?: return null
    val currency = resolveCurrency(match.replace(number, "").trim(), countryIso) ?: return null
    val minorUnits = parseMinorUnits(number, fractionDigits(currency)) ?: return null
    return Money(minorUnits, currency)
}

private fun resolveCurrency(
    token: String,
    countryIso: String?,
): String? {
    val candidates = SYMBOLS[token] ?: return token.takeIf { it in ISO_CODES }
    return candidates.find { it == localCurrency(countryIso) } ?: candidates.first()
}

private fun localCurrency(countryIso: String?): String? {
    if (countryIso.isNullOrBlank()) return null
    return try {
        Currency.getInstance(Locale("", countryIso.uppercase(Locale.ROOT)))?.currencyCode
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** Reads "1,234.56", "1.234,56", "1'234.50", "12,5" and "1,200" into minor units, or null if out of range. */
private fun parseMinorUnits(
    number: String,
    fractionDigits: Int,
): Long? {
    val text = number.filterNot { it == '\'' || it == '’' }
    val decimalAt = decimalSeparatorIndex(text, fractionDigits)
    val whole = (if (decimalAt < 0) text else text.substring(0, decimalAt)).filter { it.isDigit() }
    val fraction = if (decimalAt < 0) "" else text.substring(decimalAt + 1)
    return try {
        BigDecimal("$whole.${fraction}0")
            .movePointRight(fractionDigits)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    } catch (_: ArithmeticException) {
        null
    }
}

/**
 * Finds the decimal separator, or -1 when every separator only groups digits.
 * With both `.` and `,` the last one is the decimal. A lone separator with three
 * digits after it groups thousands ("1,200"), except a dot in a currency that
 * has three decimals ("KWD 1.250").
 */
private fun decimalSeparatorIndex(
    text: String,
    fractionDigits: Int,
): Int {
    val last = text.lastIndexOfAny(charArrayOf('.', ','))
    if (last < 0) return -1
    val separators = text.filter { it == '.' || it == ',' }
    if (separators.toSet().size == 2) return last
    if (separators.length > 1) return -1
    val groups = text.length - last - 1 == 3 && last in 1..3 && text.first() != '0'
    val threeDecimals = fractionDigits == 3 && text[last] == '.'
    return if (groups && !threeDecimals) -1 else last
}
