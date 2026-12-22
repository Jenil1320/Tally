package com.tally.data.backup

import com.tally.data.db.dao.BackupDao
import com.tally.data.db.entity.CategoryEntity
import com.tally.data.db.entity.TransactionEntity

/** In-memory [BackupDao]. Like SQLite, it refuses a transaction whose category does not exist. */
class FakeBackupDao(
    var categories: List<CategoryEntity> = emptyList(),
    var transactions: List<TransactionEntity> = emptyList(),
) : BackupDao {
    override suspend fun allTransactions() = transactions

    override suspend fun allCategories() = categories

    override suspend fun insertCategories(categories: List<CategoryEntity>) {
        this.categories = (this.categories + categories).distinctBy { it.id }
    }

    override suspend fun insertTransactions(transactions: List<TransactionEntity>) {
        val categoryIds = categories.map { it.id }.toSet()
        check(transactions.all { it.categoryId == null || it.categoryId in categoryIds }) { "FOREIGN KEY constraint failed" }
        this.transactions = (this.transactions + transactions).distinctBy { it.id }
    }
}
