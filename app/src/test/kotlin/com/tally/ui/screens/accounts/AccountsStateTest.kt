package com.tally.ui.screens.accounts

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.domain.model.Account
import com.tally.domain.model.AutoDebit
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
        accountsState(
            transactions.toList(),
            emptyList(),
            emptyList(),
            emptyList(),
            recording = true,
            today = LocalDate(2026, 10, 6),
            timeZone = TimeZone.UTC,
        )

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

    @Test fun `auto debits come soonest first, and each account says what leaves it`() {
        fun debit(
            id: String,
            day: Int,
            amount: Long,
            accountId: String?,
        ) = AutoDebit(id, id, Pence(amount), day, accountId, null, paysCard = false, startsOn = LocalDate(2026, 1, 1))
        val s =
            accountsState(
                transactions = emptyList(),
                accounts = listOf(Account("a", "Lloyds"), Account("b", "Monzo")),
                autoDebits = listOf(debit("Rent", 1, 145_000, "a"), debit("Phone", 6, 1_250, "a"), debit("Gym", 7, 3_000, null)),
                categories = emptyList(),
                recording = true,
                today = LocalDate(2026, 10, 6),
                timeZone = TimeZone.UTC,
            )
        assertThat(s.accounts.map { it.note }).containsExactly("2 auto debits, £1,462.50 a month", "No auto debits").inOrder()
        assertThat(s.autoDebits.map { it.name to it.note })
            .containsExactly("Phone" to "Today, Lloyds", "Gym" to "7 Oct", "Rent" to "1 Nov, Lloyds")
            .inOrder()
    }

    @Test fun `Google Pay is there with no payments too`() {
        assertThat(state().sources).containsExactly(SourceSpend(TransactionSource.NOTIFICATION, 0, Pence.ZERO))
    }
}
