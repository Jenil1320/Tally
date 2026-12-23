package com.tally.ui.screens.accounts

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.core.time.FakeClock
import com.tally.domain.autodebit.RecordAutoDebits
import com.tally.domain.model.AutoDebit
import com.tally.domain.model.Category
import com.tally.fakes.FakeAccountRepository
import com.tally.fakes.FakeCategoryRepository
import com.tally.fakes.FakeMerchantRuleStore
import com.tally.fakes.FakeTransactionRepository
import com.tally.util.MainDispatcherExtension
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(MainDispatcherExtension::class)
class AutoDebitViewModelTest {
    private val clock = FakeClock(1_798_020_000_000) // 23 December 2026, 10:40 UTC
    private val payments = FakeTransactionRepository(clock)
    private val categories = listOf(Category("rent", "Rent", 9, true, 0), Category("subs", "Subscriptions", 10, true, 1))

    private fun viewModel(accounts: FakeAccountRepository) =
        AutoDebitViewModel(
            accounts,
            FakeCategoryRepository(categories),
            FakeMerchantRuleStore(mapOf("GYM" to "subs")),
            RecordAutoDebits(accounts, payments, clock),
            clock,
        )

    @Test fun `a new one needs an amount, a name and a day, and is recorded at once if it is due today`() =
        runTest {
            val accounts = FakeAccountRepository()
            val vm = viewModel(accounts)
            vm.start(null)
            vm.onAmount { 3_000 }
            vm.onName("Gym ")
            assertThat(vm.uiState.value.canSave).isFalse()
            vm.onNewAccount("Monzo")
            vm.onDay(23)
            assertThat(vm.uiState.value.category?.name).isEqualTo("Subscriptions")

            var closed = false
            vm.save { closed = true }

            assertThat(closed).isTrue()
            val saved = accounts.autoDebits.value.single()
            assertThat(saved.name).isEqualTo("Gym")
            assertThat(saved.accountId).isEqualTo(accounts.accounts.value.single().id)
            assertThat(saved.startsOn).isEqualTo(LocalDate(2026, 12, 23))
            assertThat(payments.observeAll().first().single().amount).isEqualTo(Pence(3_000))
        }

    @Test fun `a card bill loses its category and records no payment`() =
        runTest {
            val rent = AutoDebit("d1", "Amex", Pence(100), 23, null, "rent", paysCard = false, startsOn = LocalDate(2026, 12, 23))
            val accounts = FakeAccountRepository(autoDebits = listOf(rent))
            val vm = viewModel(accounts)
            vm.start("d1")
            assertThat(vm.uiState.value.hasChanges).isFalse()

            vm.onPaysCard(true)
            assertThat(vm.uiState.value.hasChanges).isTrue()
            vm.save {}

            assertThat(accounts.autoDebits.value.single().categoryId).isNull()
            assertThat(payments.observeAll().first()).isEmpty()
        }
}
