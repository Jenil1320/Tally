package com.tally.ui.screens.accounts

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.ui.model.SourceSpend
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
        accountsState(transactions.toList(), recording = true, today = LocalDate(2026, 10, 6), timeZone = TimeZone.UTC)

    @Test fun `shows this month's payments for each way they arrived`() {
        val s =
            state(
                tx("2026-10-05", 1_200, TransactionSource.NOTIFICATION),
                tx("2026-10-04", 300, TransactionSource.NOTIFICATION),
                tx("2026-10-03", 9_000, TransactionSource.MANUAL),
                tx("2026-09-30", 7_000, TransactionSource.NOTIFICATION),
            )
        assertThat(s.sources)
            .containsExactly(
                SourceSpend(TransactionSource.NOTIFICATION, 2, Pence(1_500)),
                SourceSpend(TransactionSource.MANUAL, 1, Pence(9_000)),
            ).inOrder()
    }

    @Test fun `Google Pay is there with no payments too`() {
        assertThat(state().sources).containsExactly(SourceSpend(TransactionSource.NOTIFICATION, 0, Pence.ZERO))
    }
}
