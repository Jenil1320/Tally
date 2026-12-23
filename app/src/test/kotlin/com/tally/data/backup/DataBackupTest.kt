package com.tally.data.backup

import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.core.time.FakeClock
import com.tally.data.db.entity.AccountEntity
import com.tally.data.db.entity.AutoDebitEntity
import com.tally.data.db.entity.CategoryEntity
import com.tally.data.db.entity.TransactionEntity
import com.tally.fakes.FakeCategoryLimitStore
import com.tally.fakes.FakeMerchantRuleStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class DataBackupTest {
    /** One install of the app: its database and its stored settings. */
    private class Install(
        val dao: FakeBackupDao,
        val limits: FakeCategoryLimitStore = FakeCategoryLimitStore(),
        val rules: FakeMerchantRuleStore = FakeMerchantRuleStore(),
    ) {
        val backup = DataBackup(dao, limits, rules, FakeClock(9_000), Dispatchers.Unconfined)
    }

    private fun category(
        id: String,
        name: String,
    ) = CategoryEntity(id, name, colorIndex = 3, isSystem = true, sortOrder = 1)

    private fun row(
        id: String,
        categoryId: String? = null,
        deletedAt: Long? = null,
    ) = TransactionEntity(
        id = id,
        amount = 485,
        merchant = "Café “Zoë” ☕",
        note = "line one\nline two",
        categoryId = categoryId,
        occurredAt = 1_000,
        createdAt = 2_000,
        source = "NOTIFICATION",
        smsRaw = null,
        deletedAt = deletedAt,
    )

    private val foreign =
        row("t2", "old-food").copy(
            amount = 1_043,
            myShare = 500,
            originalAmount = 1_250,
            originalCurrency = "EUR",
            gbpRate = "0.8345",
        )

    private val oldInstall =
        Install(
            dao =
                FakeBackupDao(
                    categories = listOf(category("old-food", "Eating out"), category("old-pets", "Pets")),
                    transactions = listOf(row("t1", "old-food"), foreign, row("t3", "old-pets"), row("t4"), row("gone", deletedAt = 5_000)),
                ),
            limits = FakeCategoryLimitStore(mapOf("old-food" to Pence(20_000))),
            rules = FakeMerchantRuleStore(mapOf("cafe zoe" to "old-food")),
        )

    private fun newInstall() = Install(FakeBackupDao(categories = listOf(category("new-food", "Eating out"))))

    @Test fun `an export restores every row, limit and rule into a new install`() =
        runTest {
            val target = newInstall()

            val result = target.backup.import(oldInstall.backup.export().json)

            assertThat(result).isEqualTo(ImportResult.Done(added = 4, alreadyHere = 0, keptDeleted = 0))
            assertThat(target.dao.transactions)
                .containsExactly(
                    row("t1", "new-food"),
                    foreign.copy(categoryId = "new-food"),
                    row("t3", "old-pets"),
                    row("t4"),
                    row("gone", deletedAt = 5_000),
                )
            assertThat(target.dao.categories.map { it.name }).containsExactly("Eating out", "Pets")
            assertThat(target.limits.limits.first()).containsExactly("new-food", Pence(20_000))
            assertThat(target.rules.learned).containsExactly("cafe zoe", "new-food")
        }

    @Test fun `accounts and auto debits come back, on the account with the same name`() =
        runTest {
            val rent = AutoDebitEntity("d1", "Rent", 145_000, 1, "old-lloyds", "old-food", false, 20_000, 3, null, month = 12)
            val stopped = AutoDebitEntity("d2", "Gym", 3_000, 5, "old-amex", null, false, 20_000, 4, deletedAt = 9)
            val old =
                Install(
                    FakeBackupDao(
                        categories = listOf(category("old-food", "Eating out")),
                        transactions = listOf(row("d1-2026-1").copy(source = "AUTO_DEBIT", accountId = "old-lloyds")),
                        accounts = listOf(AccountEntity("old-lloyds", "Lloyds", 1), AccountEntity("old-amex", "Amex", 2)),
                        autoDebits = listOf(rent, stopped),
                    ),
                )
            val target = newInstall().apply { dao.accounts = listOf(AccountEntity("new-lloyds", "lloyds", 5)) }

            repeat(2) { target.backup.import(old.backup.export().json) }

            assertThat(target.dao.accounts.map { it.id }).containsExactly("new-lloyds", "old-amex")
            assertThat(target.dao.autoDebits)
                .containsExactly(rent.copy(accountId = "new-lloyds", categoryId = "new-food"), stopped)
            assertThat(target.dao.transactions.single().accountId).isEqualTo("new-lloyds")
        }

    @Test fun `an auto debit that cannot be right makes the file invalid`() =
        runTest {
            val debit = AutoDebitEntity("d1", "Rent", 145_000, 31, null, null, false, 20_000, 3, null)
            val good = Install(FakeBackupDao(autoDebits = listOf(debit))).backup.export().json
            val target = newInstall()

            listOf(
                good.replace("\"day\":31", "\"day\":32"),
                good.replace("\"day\":31", "\"day\":31,\"month\":13"),
                good.replace("\"startsOn\":20000", "\"startsOn\":99999999999"),
                good.replace("\"amount\":145000", "\"amount\":0"),
            ).forEach { assertThat(target.backup.import(it)).isEqualTo(ImportResult.InvalidFile) }
            assertThat(target.dao.autoDebits).isEmpty()
        }

    @Test fun `a second import of the same file adds nothing`() =
        runTest {
            val target = newInstall()
            val json = oldInstall.backup.export().json
            target.backup.import(json)
            val before = target.dao.transactions

            val result = target.backup.import(json)

            assertThat(result).isEqualTo(ImportResult.Done(added = 0, alreadyHere = 4, keptDeleted = 0))
            assertThat(target.dao.transactions).isEqualTo(before)
            assertThat(target.dao.categories).hasSize(2)
        }

    @Test fun `what the app already holds wins over the file`() =
        runTest {
            val edited = row("t1", "new-food").copy(amount = 999)
            val deleted = row("t4", deletedAt = 8_000)
            val own = row("own", "new-food")
            val target =
                Install(
                    dao = FakeBackupDao(listOf(category("new-food", "Eating out")), listOf(edited, deleted, own)),
                    limits = FakeCategoryLimitStore(mapOf("new-food" to Pence(7_000))),
                    rules = FakeMerchantRuleStore(mapOf("cafe zoe" to "other")),
                )

            val result = target.backup.import(oldInstall.backup.export().json)

            assertThat(result).isEqualTo(ImportResult.Done(added = 2, alreadyHere = 1, keptDeleted = 1))
            assertThat(target.dao.transactions).containsAtLeast(edited, deleted, own)
            assertThat(target.limits.limits.first()).containsExactly("new-food", Pence(7_000))
            assertThat(target.rules.learned).containsExactly("cafe zoe", "other")
        }

    @Test fun `the export counts live payments and leaves out message text`() =
        runTest {
            val install = Install(FakeBackupDao(transactions = listOf(row("a").copy(smsRaw = "SECRET"), row("b", deletedAt = 1))))

            val export = install.backup.export()

            assertThat(export.payments).isEqualTo(1)
            assertThat(export.json).doesNotContain("SECRET")
        }

    @Test fun `a file that is damaged, foreign or too new changes nothing`() =
        runTest {
            val good = oldInstall.backup.export().json
            val target = newInstall()
            val invalid =
                listOf(
                    "",
                    "not json",
                    "[]",
                    "{}",
                    good.dropLast(20),
                    good.replace("spendwise-export", "something-else"),
                    good.replace("\"NOTIFICATION\"", "\"FAX\""),
                    good.replace("\"EUR\"", "\"XQQ\""),
                    good.replace("\"0.8345\"", "\"abc\""),
                    good.replace("\"id\":\"old-pets\"", "\"id\":\"lost\""),
                    good.replace("\"id\":\"t2\"", "\"id\":\"t1\""),
                )

            invalid.forEach { assertThat(target.backup.import(it)).isEqualTo(ImportResult.InvalidFile) }
            assertThat(target.backup.import(good.replace("\"version\":3", "\"version\":4"))).isEqualTo(ImportResult.FileTooNew)

            assertThat(target.dao.transactions).isEmpty()
            assertThat(target.dao.categories).hasSize(1)
            assertThat(target.limits.limits.first()).isEmpty()
        }

    /** A copy of a saved version 1 file. It must stay readable, so do not edit it to make a change pass. */
    @Test fun `a version 1 file stays readable`() =
        runTest {
            val saved =
                """
                {"format":"spendwise-export","version":1,"exportedAt":9000,
                "categories":[{"id":"c1","name":"Travel","colorIndex":2,"isSystem":false,"sortOrder":4}],
                "transactions":[{"id":"t1","amount":1043,"merchant":"Metro","categoryId":"c1","occurredAt":1,"createdAt":2,
                "source":"MANUAL","originalAmount":1250,"originalCurrency":"EUR","gbpRate":"0.8345"}],
                "limits":{"c1":5000},"merchantRules":{"metro":"c1"}}
                """.trimIndent()
            val target = newInstall()

            assertThat(target.backup.import(saved)).isEqualTo(ImportResult.Done(added = 1, alreadyHere = 0, keptDeleted = 0))
            assertThat(target.dao.transactions.single().originalCurrency).isEqualTo("EUR")
        }
}
