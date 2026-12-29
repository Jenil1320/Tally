package com.tally.data.backup

import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.data.db.dao.BackupDao
import com.tally.data.db.entity.AccountEntity
import com.tally.data.db.entity.AutoDebitEntity
import com.tally.data.db.entity.CategoryEntity
import com.tally.data.db.entity.TransactionEntity
import com.tally.di.DefaultDispatcher
import com.tally.domain.category.MerchantRuleStore
import com.tally.domain.insight.CategoryLimitStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** An export ready to save. [payments] leaves out deleted ones, and [rows] counts them too. */
data class Export(
    val json: String,
    val payments: Int,
    val rows: Int,
)

/** What an import did. The counts leave out payments that the file itself holds as deleted. */
sealed interface ImportResult {
    /**
     * @property added payments that were not in the app.
     * @property alreadyHere payments that the app already had. They keep the app's version.
     * @property keptDeleted payments that were deleted in the app. They stay deleted.
     */
    data class Done(
        val added: Int,
        val alreadyHere: Int,
        val keptDeleted: Int,
    ) : ImportResult

    data object InvalidFile : ImportResult

    data object FileTooNew : ImportResult
}

/**
 * Turns everything the user recorded into one file, and adds such a file back
 * (ADR-0012). An import only adds: it never changes or deletes what the app
 * already holds, so the same file can be imported more than once.
 */
class DataBackup
    @Inject
    constructor(
        private val dao: BackupDao,
        private val limitStore: CategoryLimitStore,
        private val ruleStore: MerchantRuleStore,
        private val clock: Clock,
        @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        suspend fun export(): Export = withContext(dispatcher) { buildExport() }

        suspend fun import(json: String): ImportResult =
            withContext(dispatcher) {
                when (val result = readBackup(json)) {
                    BackupReadResult.Invalid -> ImportResult.InvalidFile
                    BackupReadResult.TooNew -> ImportResult.FileTooNew
                    is BackupReadResult.Ok -> add(result.file)
                }
            }

        private suspend fun buildExport(): Export {
            val transactions = dao.allTransactions()
            val file =
                BackupFile(
                    exportedAt = clock.nowMillis(),
                    categories = dao.allCategories().map { it.toBackup() },
                    transactions = transactions.map { it.toBackup() },
                    limits = limitStore.limits.first().mapValues { (_, limit) -> limit.value },
                    merchantRules = ruleStore.rules.first(),
                    accounts = dao.allAccounts().map { BackupAccount(it.id, it.name, it.createdAt) },
                    autoDebits = dao.allAutoDebits().map { it.toBackup() },
                )
            return Export(file.toJson(), payments = transactions.count { it.deletedAt == null }, rows = transactions.size)
        }

        private suspend fun add(file: BackupFile): ImportResult {
            // Each install gives the default categories new ids, so match on the name too.
            val localCategories = dao.allCategories()
            val localIds = localCategories.map { it.id }.toSet()
            val localIdByName = localCategories.associate { it.name to it.id }
            val categoryIds = file.categories.associate { it.id to if (it.id in localIds) it.id else localIdByName[it.name] ?: it.id }
            val newCategories = file.categories.filter { categoryIds.getValue(it.id) !in localIds }

            // The same bank typed on two phones has two ids, so match on the name here too.
            val localAccounts = dao.allAccounts()
            val localAccountIds = localAccounts.map { it.id }.toSet()
            val localAccountByName = localAccounts.associate { it.name.lowercase() to it.id }
            val accountIds =
                file.accounts.associate { account ->
                    val known = if (account.id in localAccountIds) account.id else localAccountByName[account.name.lowercase()]
                    account.id to (known ?: account.id)
                }

            val stored = dao.allTransactions().associateBy { it.id }
            val (known, new) = file.transactions.partition { it.id in stored }
            dao.addMissing(
                categories = newCategories.map { it.toEntity() },
                accounts =
                    file.accounts
                        .filter { accountIds.getValue(it.id) !in localAccountIds }
                        .map { AccountEntity(it.id, it.name, it.createdAt) },
                autoDebits = file.autoDebits.map { it.toEntity(categoryIds[it.categoryId], accountIds[it.accountId]) },
                transactions = new.map { it.toEntity(categoryIds[it.categoryId], accountIds[it.accountId]) },
            )
            addSettings(file, categoryIds)

            val (deletedHere, here) = known.filter { it.deletedAt == null }.partition { stored.getValue(it.id).deletedAt != null }
            return ImportResult.Done(
                added = new.count { it.deletedAt == null },
                alreadyHere = here.size,
                keptDeleted = deletedHere.size,
            )
        }

        /** Adds the limits and merchant rules that the app has no value for. */
        private suspend fun addSettings(
            file: BackupFile,
            categoryIds: Map<String, String>,
        ) {
            val localLimits = limitStore.limits.first()
            file.limits.forEach { (fileId, pence) ->
                val id = categoryIds[fileId]
                if (id != null && id !in localLimits) limitStore.setLimit(id, Pence(pence))
            }
            val localRules = ruleStore.rules.first()
            file.merchantRules.forEach { (merchant, fileId) ->
                val id = categoryIds[fileId]
                if (id != null && merchant !in localRules) ruleStore.learn(merchant, id)
            }
        }
    }

private fun CategoryEntity.toBackup() = BackupCategory(id, name, colorIndex, isSystem, sortOrder)

private fun BackupCategory.toEntity() = CategoryEntity(id, name, colorIndex, isSystem, sortOrder)

/** Leaves out `smsRaw`: the text of a message does not belong in a readable file. */
private fun TransactionEntity.toBackup() =
    BackupTransaction(
        id = id,
        amount = amount,
        merchant = merchant,
        note = note,
        categoryId = categoryId,
        occurredAt = occurredAt,
        createdAt = createdAt,
        source = source,
        deletedAt = deletedAt,
        myShare = myShare,
        originalAmount = originalAmount,
        originalCurrency = originalCurrency,
        gbpRate = gbpRate,
        accountId = accountId,
    )

private fun BackupTransaction.toEntity(
    categoryId: String?,
    accountId: String?,
) = TransactionEntity(
    id = id,
    amount = amount,
    merchant = merchant,
    note = note,
    categoryId = categoryId,
    occurredAt = occurredAt,
    createdAt = createdAt,
    source = source,
    smsRaw = null,
    deletedAt = deletedAt,
    myShare = myShare,
    originalAmount = originalAmount,
    originalCurrency = originalCurrency,
    gbpRate = gbpRate,
    accountId = accountId,
)

private fun AutoDebitEntity.toBackup() =
    BackupAutoDebit(id, name, amount, day, accountId, categoryId, paysCard, startsOn, createdAt, deletedAt, month)

private fun BackupAutoDebit.toEntity(
    categoryId: String?,
    accountId: String?,
) = AutoDebitEntity(id, name, amount, day, accountId, categoryId, paysCard, startsOn, createdAt, deletedAt, month)
