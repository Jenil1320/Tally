package com.tally.ui.screens.recurring

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.domain.model.AutoDebit
import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Test

class RecurringStateTest {
    private val today = LocalDate(2026, 12, 23)

    private fun debit(
        name: String,
        day: Int,
        amount: Long,
        month: Int? = null,
    ) = AutoDebit(name, name, Pence(amount), day, null, null, paysCard = false, startsOn = LocalDate(2026, 1, 1), month = month)

    @Test fun `monthly and yearly payments have their own group, soonest first`() {
        val s =
            recurringState(
                listOf(
                    debit("Cloud", 20, 9_600, month = 12),
                    debit("Rent", 1, 145_000),
                    debit("Phone", 23, 1_250),
                    debit("Domain", 3, 1_100, month = 2),
                ),
                emptyList(),
                today,
            )
        assertThat(s.groups.map { it.title }).containsExactly("Every month", "Every year").inOrder()
        assertThat(s.groups.flatMap { it.rows }.map { it.name to it.next })
            .containsExactly("Phone" to "Today", "Rent" to "1 Jan 2027", "Domain" to "3 Feb 2027", "Cloud" to "20 Dec 2027").inOrder()
        assertThat(s.dueSoon).isEqualTo(Pence(146_250))
    }

    @Test fun `each monthly payment is due soon exactly once, whatever the day`() {
        val everyDay = (1..31).map { debit("d$it", it, 100) }
        listOf(today, LocalDate(2027, 1, 31), LocalDate(2027, 2, 28), LocalDate(2027, 4, 30), LocalDate(2027, 7, 1)).forEach {
            assertThat(recurringState(everyDay, emptyList(), it).dueSoon).isEqualTo(Pence(3_100))
        }
    }

    @Test fun `a yearly payment is due soon only when it is near`() {
        val yearly = listOf(debit("Cloud", 20, 9_600, month = 12))
        assertThat(recurringState(yearly, emptyList(), LocalDate(2026, 11, 20)).dueSoon).isEqualTo(Pence(9_600))
        assertThat(recurringState(yearly, emptyList(), LocalDate(2026, 11, 19)).dueSoon).isEqualTo(Pence.ZERO)
    }

    @Test fun `a group with no payment is left out`() {
        assertThat(recurringState(listOf(debit("Rent", 1, 1)), emptyList(), today).groups.map { it.title }).containsExactly("Every month")
        assertThat(recurringState(emptyList(), emptyList(), today).groups).isEmpty()
    }
}
