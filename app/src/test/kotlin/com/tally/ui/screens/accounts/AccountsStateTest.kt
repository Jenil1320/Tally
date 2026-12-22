package com.tally.ui.screens.accounts

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.jupiter.api.Test

class AccountsStateTest {
    private fun tx(
        date: String,
        amount: Long,
        source: TransactionSource,
    ): Transaction {
        val at = Instant.parse("${date}T12:00:00Z")
        return Transaction("t$date$amount", Pence(amount), "Shop", null, null, at, at, source)
    }

    private fun state(vararg transactions: Transaction) =
        accountsState(transactions.toList(), captureEnabled = true, today = LocalDate(2026, 10, 6), timeZone = TimeZone.UTC)

    @Test fun `counts only this month's Google Pay payments`() {
        val s =
            state(
                tx("2026-10-05", 1_200, TransactionSource.NOTIFICATION),
                tx("2026-10-04", 300, TransactionSource.NOTIFICATION),
                tx("2026-10-03", 9_000, TransactionSource.MANUAL),
                tx("2026-09-30", 7_000, TransactionSource.NOTIFICATION),
            )
        assertThat(s.googlePayTotal).isEqualTo(Pence(1_500))
        assertThat(s.sentence).isEqualTo("Paid with Google Pay in October, in 2 payments.")
    }

    @Test fun `says so when there are none`() {
        assertThat(state().sentence).isEqualTo("Nothing paid with Google Pay in October yet.")
    }
}
