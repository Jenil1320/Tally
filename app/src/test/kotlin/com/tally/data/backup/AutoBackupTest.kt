package com.tally.data.backup

import com.google.common.truth.Truth.assertThat
import com.tally.core.time.FakeClock
import com.tally.data.db.entity.TransactionEntity
import com.tally.fakes.FakeCategoryLimitStore
import com.tally.fakes.FakeMerchantRuleStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class AutoBackupTest {
    private val clock = FakeClock(DAY)
    private val dao = FakeBackupDao(transactions = listOf(payment("t1")))
    private val documents = FakeBackupDocuments()
    private val keys = FakeBackupKeyStore()
    private val autoBackup = fakeAutoBackup(dao, documents, keys, clock)

    private fun payment(id: String) =
        TransactionEntity(
            id = id,
            amount = 485,
            merchant = "Café Zoë",
            note = null,
            categoryId = null,
            occurredAt = 1,
            createdAt = 1,
            source = "MANUAL",
            smsRaw = null,
            deletedAt = null,
        )

    /** What a new phone gets from the saved file and the password. */
    private suspend fun restored(password: String = PASSWORD): List<TransactionEntity> {
        val opened = openSealed(documents.saved.getValue("drive"), password) as OpenResult.Ok
        val newPhone = FakeBackupDao()
        DataBackup(newPhone, FakeCategoryLimitStore(), FakeMerchantRuleStore(), clock, Dispatchers.Unconfined).import(opened.json)
        return newPhone.transactions
    }

    @Test fun `a later backup holds the new payments, and a new phone restores them with the password`() =
        runTest {
            assertThat(autoBackup.turnOn("drive", PASSWORD)).isTrue()
            dao.transactions += payment("t2")
            clock.setTo(2 * DAY)

            assertThat(autoBackup.run()).isTrue()

            assertThat(restored()).containsExactly(payment("t1"), payment("t2"))
            assertThat(autoBackup.status.first()).isEqualTo(AutoBackupStatus.On(savedAt = 2 * DAY, late = false))
        }

    @Test fun `the saved file shows nothing without the password`() =
        runTest {
            autoBackup.turnOn("drive", PASSWORD)

            val text = documents.saved.getValue("drive")

            assertThat(text).doesNotContain("Zoë")
            assertThat(text).doesNotContain("transactions")
            assertThat(text).doesNotContain(PASSWORD)
            assertThat(openSealed(text, "another password")).isEqualTo(OpenResult.WrongPassword)
        }

    @Test fun `it stays off when the first backup is not good`() =
        runTest {
            assertThat(autoBackup.turnOn("readOnly", PASSWORD)).isFalse()
            documents.cutsOffAt = 50
            assertThat(autoBackup.turnOn("drive", PASSWORD)).isFalse()

            assertThat(autoBackup.status.first()).isEqualTo(AutoBackupStatus.Off)
            assertThat(documents.kept).isEmpty()
        }

    @Test fun `a backup that fails keeps the time of the last good one, and is late after three days`() =
        runTest {
            autoBackup.turnOn("drive", PASSWORD)
            documents.cutsOffAt = 50
            clock.setTo(3 * DAY)

            assertThat(autoBackup.run()).isFalse()
            assertThat(autoBackup.status.first()).isEqualTo(AutoBackupStatus.On(savedAt = DAY, late = false))
            clock.setTo(5 * DAY)
            assertThat(autoBackup.status.first()).isEqualTo(AutoBackupStatus.On(savedAt = DAY, late = true))
        }

    @Test fun `an app that lost its payments does not replace the good copy`() =
        runTest {
            autoBackup.turnOn("drive", PASSWORD)
            dao.transactions = emptyList()

            assertThat(autoBackup.run()).isFalse()

            assertThat(restored()).containsExactly(payment("t1"))
        }

    @Test fun `turning it off stops the backups and keeps the file`() =
        runTest {
            autoBackup.turnOn("drive", PASSWORD)
            val saved = documents.saved.getValue("drive")

            autoBackup.turnOff()
            dao.transactions += payment("t2")
            autoBackup.run()

            assertThat(autoBackup.status.first()).isEqualTo(AutoBackupStatus.Off)
            assertThat(documents.saved.getValue("drive")).isEqualTo(saved)
            assertThat(documents.kept).isEmpty()
            assertThat(keys.load()).isNull()
        }

    @Test fun `a damaged or hostile file is refused`() =
        runTest {
            autoBackup.turnOn("drive", PASSWORD)
            val good = documents.saved.getValue("drive")

            assertThat(openSealed("not json", PASSWORD)).isEqualTo(OpenResult.Invalid)
            assertThat(openSealed(good.replace("600000", "2000000000"), PASSWORD)).isEqualTo(OpenResult.Invalid)
            assertThat(openSealed(good.replace("\"data\":\"", "\"data\":\"*"), PASSWORD)).isEqualTo(OpenResult.Invalid)
            assertThat(openSealed(good.replace("\"data\":\"", "\"data\":\"AAAA"), PASSWORD)).isEqualTo(OpenResult.WrongPassword)
            assertThat(openSealed(good.replace("\"version\":1", "\"version\":2"), PASSWORD)).isEqualTo(OpenResult.TooNew)
        }

    /** A backup that a user already has. It must stay readable, so do not edit it to make a change pass. */
    @Test fun `a saved version 1 backup stays readable`() {
        assertThat(openSealed(SAVED_V1, "a saved password é")).isEqualTo(OpenResult.Ok("{\"hello\":\"Zoë\"}"))
    }

    private companion object {
        const val DAY = 86_400_000L
        const val PASSWORD = "correct horse battery"
        const val SAVED_V1 =
            "{\"format\":\"spendwise-encrypted\",\"version\":1,\"iterations\":600000,\"salt\":\"YDgPQjSUeYsdg9Xs75hrAQ==\"," +
                "\"iv\":\"IJItmxp7crWaJWNR\",\"data\":\"+3jnyXuK5iCTklrAo4TxE1pjgsU/hdn1La/rtlwuPFw=\"}"
    }
}
