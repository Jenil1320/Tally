package com.tally.ui.screens.settings

import com.google.common.truth.Truth.assertThat
import com.tally.core.time.FakeClock
import com.tally.data.backup.DataBackup
import com.tally.data.backup.FakeBackupDao
import com.tally.data.backup.FakeBackupDocuments
import com.tally.data.backup.backupKey
import com.tally.data.backup.newSalt
import com.tally.data.backup.seal
import com.tally.data.db.entity.TransactionEntity
import com.tally.fakes.FakeCategoryLimitStore
import com.tally.fakes.FakeMerchantRuleStore
import com.tally.util.MainDispatcherExtension
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class BackupViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val documents = FakeBackupDocuments()

    private fun viewModel(dao: FakeBackupDao): BackupViewModel {
        val clock = FakeClock(1_798_000_000_000)
        val backup = DataBackup(dao, FakeCategoryLimitStore(), FakeMerchantRuleStore(), clock, Dispatchers.Unconfined)
        return BackupViewModel(backup, documents, clock, Dispatchers.Unconfined)
    }

    private val payment =
        TransactionEntity(
            id = "t1",
            amount = 485,
            merchant = "Coffee",
            note = null,
            categoryId = null,
            occurredAt = 1,
            createdAt = 1,
            source = "MANUAL",
            smsRaw = null,
            deletedAt = null,
        )

    @Test fun `export then import into an empty app reports each result`() {
        val source = viewModel(FakeBackupDao(transactions = listOf(payment)))
        source.exportTo("file")
        assertThat(source.uiState.value).isEqualTo(BackupUiState(message = "Saved 1 payment."))

        val target = viewModel(FakeBackupDao())
        target.importFrom("file")
        assertThat(target.uiState.value.message).isEqualTo("Added 1 payment.")
        target.importFrom("file")
        assertThat(target.uiState.value.message).isEqualTo("Added 0 payments. 1 already in the app.")
    }

    @Test fun `a file that fails to save, open or parse says so`() {
        val viewModel = viewModel(FakeBackupDao())
        documents.saved["photo"] = "not an export"

        viewModel.exportTo("readOnly")
        assertThat(viewModel.uiState.value.message).startsWith("The file could not be saved.")
        viewModel.importFrom("missing")
        assertThat(viewModel.uiState.value.message).isEqualTo("The file could not be read. Nothing changed.")
        viewModel.importFrom("photo")
        assertThat(viewModel.uiState.value.message).isEqualTo("This is not a complete Spendwise export. Nothing changed.")
    }

    @Test fun `an encrypted backup asks for its password, and adds the payments when it is right`() {
        viewModel(FakeBackupDao(transactions = listOf(payment))).exportTo("file")
        val salt = newSalt()
        documents.saved["locked"] = seal(documents.saved.getValue("file"), backupKey("correct horse", salt), salt)
        val target = viewModel(FakeBackupDao())

        target.importFrom("locked")
        assertThat(target.uiState.value.locked).isNotNull()
        target.unlock("wrong horse")
        assertThat(target.uiState.value.message).startsWith("That password does not open this backup.")
        assertThat(target.uiState.value.locked).isNotNull()
        target.unlock("correct horse")

        assertThat(target.uiState.value).isEqualTo(BackupUiState(message = "Added 1 payment."))
    }

    @Test fun `the suggested file name holds the date`() {
        assertThat(viewModel(FakeBackupDao()).suggestedFileName()).matches("spendwise-2026-12-2\\d\\.json")
    }
}
