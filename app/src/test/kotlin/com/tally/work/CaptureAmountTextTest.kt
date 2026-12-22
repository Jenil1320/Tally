package com.tally.work

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Money
import com.tally.core.money.Pence
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Test

class CaptureAmountTextTest {
    private val at = Instant.fromEpochMilliseconds(0)

    private fun transaction(
        pence: Long,
        original: Money?,
    ) = Transaction("t", Pence(pence), "Shop", null, null, at, at, TransactionSource.NOTIFICATION, original = original)

    @Test fun `names both currencies, and says when GBP is still to come`() {
        assertThat(captureAmountText(transaction(420, null))).isEqualTo("£4.20")
        assertThat(captureAmountText(transaction(1044, Money(1250, "EUR")))).isEqualTo("EUR 12.50 (about £10.44)")
        assertThat(captureAmountText(transaction(0, Money(1250, "EUR")))).isEqualTo("EUR 12.50 (GBP to follow)")
    }
}
