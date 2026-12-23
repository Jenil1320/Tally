package com.tally.ui.model

/** The two halves of a GBP amount, which the user types one at a time. */
enum class AmountPart { Pounds, Pence }

/** What the keypad and a tap on the amount can ask for. */
sealed interface AmountKey {
    data class Digit(val digit: Int) : AmountKey

    /** The "." key: moves to the pence. */
    data object Point : AmountKey

    data object Backspace : AmountKey

    /** A tap on one half of the amount. */
    data class Select(val part: AmountPart) : AmountKey
}

/**
 * Where the keypad is typing. For £12.50 the user types 12, then "." or a tap on the
 * right half, then 50. The first digit after a tap replaces that half.
 *
 * @property typed how many digits went into [part] since it was chosen.
 */
data class AmountTyping(
    val part: AmountPart = AmountPart.Pounds,
    val typed: Int = 0,
) {
    /** The amount and the position after [key]. A key that cannot apply changes nothing. */
    fun press(
        key: AmountKey,
        amount: Long,
    ): Pair<Long, AmountTyping> =
        when (key) {
            is AmountKey.Select -> amount to AmountTyping(key.part)
            AmountKey.Point -> amount to if (part == AmountPart.Pence) this else AmountTyping(AmountPart.Pence)
            is AmountKey.Digit -> if (part == AmountPart.Pounds) typePounds(key.digit, amount) else typePence(key.digit, amount)
            AmountKey.Backspace -> if (part == AmountPart.Pounds) erasePounds(amount) else erasePence(amount)
        }

    private fun typePounds(
        digit: Int,
        amount: Long,
    ): Pair<Long, AmountTyping> {
        val pounds = (if (typed == 0) 0 else amount / 100) * 10 + digit
        return if (pounds > MAX_POUNDS) amount to this else join(pounds, amount % 100) to next()
    }

    private fun typePence(
        digit: Int,
        amount: Long,
    ): Pair<Long, AmountTyping> =
        when (typed) {
            0 -> join(amount / 100, digit * 10L) to next()
            1 -> amount + digit to next()
            else -> amount to this
        }

    private fun erasePounds(amount: Long): Pair<Long, AmountTyping> =
        join(if (typed == 0) 0 else amount / 1_000, amount % 100) to copy(typed = maxOf(typed, 1))

    /** With no pence left to erase, it goes back to the end of the pounds. */
    private fun erasePence(amount: Long): Pair<Long, AmountTyping> =
        when {
            typed == 2 -> amount - amount % 10 to copy(typed = 1)
            typed == 1 || amount % 100 != 0L -> join(amount / 100, 0) to copy(typed = 0)
            else -> amount to AmountTyping(AmountPart.Pounds, typed = 1)
        }

    private fun next() = copy(typed = typed + 1)

    private fun join(
        pounds: Long,
        pence: Long,
    ) = pounds * 100 + pence

    private companion object {
        const val MAX_POUNDS = 9_999_999L
    }
}
