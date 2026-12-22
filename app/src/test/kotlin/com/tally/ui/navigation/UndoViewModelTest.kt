package com.tally.ui.navigation

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.core.time.FakeClock
import com.tally.domain.model.NewTransaction
import com.tally.fakes.FakeTransactionRepository
import com.tally.ui.screens.add.DeletedPayment
import com.tally.util.MainDispatcherExtension
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class UndoViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val transactions = FakeTransactionRepository(FakeClock(1_000))

    @Test fun `undo puts the payment back as it was`() =
        runTest {
            val id = transactions.add(NewTransaction(Pence(485), "Pret", occurredAt = Instant.fromEpochMilliseconds(900)))
            val before = transactions.observeAll().first()
            transactions.softDelete(id)

            val viewModel = UndoViewModel(transactions)
            viewModel.onDeleted(DeletedPayment(id, "Pret, £4.85 deleted"))
            viewModel.undo()

            assertThat(transactions.observeAll().first()).isEqualTo(before)
            assertThat(viewModel.deleted.value).isNull()
        }

    @Test fun `the payment stays deleted when the message goes away`() =
        runTest {
            val id = transactions.add(NewTransaction(Pence(485), "Pret", occurredAt = Instant.fromEpochMilliseconds(900)))
            transactions.softDelete(id)

            val viewModel = UndoViewModel(transactions)
            viewModel.onDeleted(DeletedPayment(id, "Pret, £4.85 deleted"))
            viewModel.dismiss()
            viewModel.undo()

            assertThat(transactions.observeAll().first()).isEmpty()
        }
}
