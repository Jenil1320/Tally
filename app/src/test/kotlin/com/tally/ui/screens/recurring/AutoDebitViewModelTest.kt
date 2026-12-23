package com.tally.ui.screens.recurring

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.core.time.FakeClock
import com.tally.domain.autodebit.RecordAutoDebits
import com.tally.domain.model.AutoDebit
import com.tally.domain.model.Category
import com.tally.fakes.FakeAutoDebitRepository
import com.tally.fakes.FakeCategoryRepository
import com.tally.fakes.FakeMerchantRuleStore
import com.tally.fakes.FakeTransactionRepository
import com.tally.ui.model.AmountKey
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

    private fun viewModel(accounts: FakeAutoDebitRepository) =
        AutoDebitViewModel(
            accounts,
            FakeCategoryRepository(categories),
            FakeMerchantRuleStore(mapOf("GYM" to "subs")),
            RecordAutoDebits(accounts, payments, clock),
            clock,
        )

    @Test fun `a new one needs an amount, a name and a day, and is recorded at once if it is due today`() =
        runTest {
            val accounts = FakeAutoDebitRepository()
            val vm = viewModel(accounts)
            vm.start(null)
            "30".forEach { vm.onAmountKey(AmountKey.Digit(it.digitToInt())) }
            vm.onName("Gym ")
            assertThat(vm.uiState.value.canSave).isFalse()
            vm.onDay(23)
            assertThat(vm.uiState.value.category?.name).isEqualTo("Subscriptions")

            var closed = false
            vm.save { closed = true }

            assertThat(closed).isTrue()
            val saved = accounts.autoDebits.value.single()
            assertThat(saved.name).isEqualTo("Gym")
            assertThat(saved.startsOn).isEqualTo(LocalDate(2026, 12, 23))
            assertThat(payments.observeAll().first().single().amount).isEqualTo(Pence(3_000))
        }

    @Test fun `a card bill loses its category and records no payment`() =
        runTest {
            val rent = AutoDebit("d1", "Amex", Pence(100), 23, null, "rent", paysCard = false, startsOn = LocalDate(2026, 12, 23))
            val accounts = FakeAutoDebitRepository(autoDebits = listOf(rent))
            val vm = viewModel(accounts)
            vm.start("d1")
            assertThat(vm.uiState.value.hasChanges).isFalse()

            vm.onPaysCard(true)
            assertThat(vm.uiState.value.hasChanges).isTrue()
            vm.save {}

            assertThat(accounts.autoDebits.value.single().categoryId).isNull()
            assertThat(payments.observeAll().first()).isEmpty()
        }

    @Test fun `a monthly payment can become yearly, and keeps its account`() =
        runTest {
            val cloud =
                AutoDebit("d1", "Google Cloud", Pence(9_600), 20, "lloyds", "subs", paysCard = false, startsOn = LocalDate(2026, 12, 1))
            val accounts = FakeAutoDebitRepository(autoDebits = listOf(cloud))
            val vm = viewModel(accounts)
            vm.start("d1")

            vm.onYearly(true)
            assertThat(vm.uiState.value.canSave).isFalse() // the month is still missing
            vm.onMonth(12)
            assertThat(vm.uiState.value.canSave).isTrue()
            vm.save {}

            // It counts from today, so the 20 December that has passed is not added.
            assertThat(accounts.autoDebits.value.single()).isEqualTo(cloud.copy(month = 12, startsOn = LocalDate(2026, 12, 23)))
            assertThat(payments.observeAll().first()).isEmpty()
        }

    @Test fun `a new amount keeps the start, so a missed payment is still recorded`() =
        runTest {
            val gym = AutoDebit("d1", "Gym", Pence(3_000), 20, null, "subs", paysCard = false, startsOn = LocalDate(2026, 12, 1))
            val accounts = FakeAutoDebitRepository(autoDebits = listOf(gym))
            val vm = viewModel(accounts)
            vm.start("d1")
            vm.onAmountKey(AmountKey.Digit(4))
            vm.save {}
            assertThat(accounts.autoDebits.value.single().startsOn).isEqualTo(LocalDate(2026, 12, 1))
            assertThat(payments.observeAll().first().single().amount).isEqualTo(Pence(400))
        }

    @Test fun `the day fits the month`() {
        val vm = viewModel(FakeAutoDebitRepository())
        vm.onYearly(true)
        vm.onDay(31)
        vm.onMonth(2)
        assertThat(vm.uiState.value.day).isEqualTo(29)
    }
}
