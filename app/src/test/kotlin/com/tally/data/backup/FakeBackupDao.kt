package com.tally.data.backup

import com.tally.data.db.dao.BackupDao
import com.tally.data.db.entity.AccountEntity
import com.tally.data.db.entity.AutoDebitEntity
import com.tally.data.db.entity.CategoryEntity
import com.tally.data.db.entity.TransactionEntity

/** In-memory [BackupDao]. Like SQLite, it refuses a row whose category or account does not exist. */
class FakeBackupDao(
    var categories: List<CategoryEntity> = emptyList(),
    var transactions: List<TransactionEntity> = emptyList(),
    var accounts: List<AccountEntity> = emptyList(),
    var autoDebits: List<AutoDebitEntity> = emptyList(),
) : BackupDao {
    override suspend fun allTransactions() = transactions

    override suspend fun allCategories() = categories

    override suspend fun allAccounts() = accounts

    override suspend fun allAutoDebits() = autoDebits

    override suspend fun insertAccounts(accounts: List<AccountEntity>) {
        this.accounts = (this.accounts + accounts).distinctBy { it.id }
    }

    override suspend fun insertAutoDebits(autoDebits: List<AutoDebitEntity>) {
        autoDebits.forEach { checkKeys(it.categoryId, it.accountId) }
        this.autoDebits = (this.autoDebits + autoDebits).distinctBy { it.id }
    }

    private fun checkKeys(
        categoryId: String?,
        accountId: String?,
    ) = check(
        (categoryId == null || categories.any { it.id == categoryId }) && (accountId == null || accounts.any { it.id == accountId }),
    ) { "FOREIGN KEY constraint failed" }

    override suspend fun insertCategories(categories: List<CategoryEntity>) {
        this.categories = (this.categories + categories).distinctBy { it.id }
    }

    override suspend fun insertTransactions(transactions: List<TransactionEntity>) {
        transactions.forEach { checkKeys(it.categoryId, it.accountId) }
        this.transactions = (this.transactions + transactions).distinctBy { it.id }
    }
}
