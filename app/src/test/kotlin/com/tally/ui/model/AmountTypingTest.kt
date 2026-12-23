package com.tally.ui.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class AmountTypingTest {
    /** Digits, "." for the pence key, "<" to delete, "L" and "R" for a tap on the left or right half. */
    private fun type(
        keys: String,
        from: Long = 0,
    ): Long =
        keys.fold(from to AmountTyping()) { (amount, typing), key ->
            typing.press(
                when (key) {
                    '.' -> AmountKey.Point
                    '<' -> AmountKey.Backspace
                    'L' -> AmountKey.Select(AmountPart.Pounds)
                    'R' -> AmountKey.Select(AmountPart.Pence)
                    else -> AmountKey.Digit(key.digitToInt())
                },
                amount,
            )
        }.first

    @Test fun `the left half takes the pounds and the right half takes the pence`() {
        assertThat(type("12")).isEqualTo(1_200)
        assertThat(type("12R50")).isEqualTo(1_250)
        assertThat(type("12.50")).isEqualTo(1_250)
        assertThat(type("R99L7")).isEqualTo(799)
        assertThat(type("0.05")).isEqualTo(5)
        assertThat(type("1.5")).isEqualTo(150)
    }

    @Test fun `a tap on a half replaces it and leaves the other one`() {
        assertThat(type("L3", from = 1_250)).isEqualTo(350)
        assertThat(type("R7", from = 1_250)).isEqualTo(1_270)
        assertThat(type("L<", from = 1_250)).isEqualTo(50)
        assertThat(type("R<", from = 1_250)).isEqualTo(1_200)
    }

    @Test fun `a third digit in the pence changes nothing`() {
        assertThat(type("1.234")).isEqualTo(123)
        assertThat(type("1.23.4")).isEqualTo(123)
    }

    @Test fun `delete goes back through the pence into the pounds`() {
        assertThat(type("12.34<")).isEqualTo(1_230)
        assertThat(type("12.34<<")).isEqualTo(1_200)
        assertThat(type("12.34<<<")).isEqualTo(1_200)
        assertThat(type("12.34<<<<")).isEqualTo(100)
        assertThat(type("12.34<<<<<<<")).isEqualTo(0)
        assertThat(type("12<3")).isEqualTo(1_300)
    }

    @Test fun `the amount stops at seven digits of pounds`() {
        assertThat(type("99999999.99")).isEqualTo(999_999_999)
    }
}
