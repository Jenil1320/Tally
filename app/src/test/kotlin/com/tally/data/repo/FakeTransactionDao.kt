package com.tally.data.repo

import com.tally.data.db.dao.TransactionDao
import com.tally.data.db.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [TransactionDao] for repository unit tests. */
class FakeTransactionDao : TransactionDao {
    private val rows = MutableStateFlow<List<TransactionEntity>>(emptyList())

    private fun live(list: List<TransactionEntity>) = list.filter { it.deletedAt == null }.sortedByDescending { it.occurredAt }

    override fun observeAll(): Flow<List<TransactionEntity>> = rows.map { live(it) }

    override fun observeBetween(
        from: Long,
        until: Long,
    ): Flow<List<TransactionEntity>> = rows.map { list -> live(list).filter { it.occurredAt in from until until } }

    override suspend fun findById(id: String): TransactionEntity? = rows.value.find { it.id == id }

    override suspend fun countLive(): Int = rows.value.count { it.deletedAt == null }

    override suspend fun insert(transaction: TransactionEntity) {
        rows.value = rows.value + transaction
    }

    override suspend fun insertIfNew(transaction: TransactionEntity) {
        if (rows.value.none { it.id == transaction.id }) insert(transaction)
    }

    override suspend fun update(transaction: TransactionEntity) {
        rows.value = rows.value.map { if (it.id == transaction.id) transaction else it }
    }

    override suspend fun updateCategory(
        id: String,
        categoryId: String?,
    ) {
        rows.value = rows.value.map { if (it.id == id) it.copy(categoryId = categoryId) else it }
    }

    override suspend fun updateShare(
        id: String,
        myShare: Long?,
    ) {
        rows.value = rows.value.map { if (it.id == id) it.copy(myShare = myShare) else it }
    }

    private fun TransactionEntity.isAwaitingRate() = originalCurrency != null && gbpRate == null && amount == 0L

    override suspend fun awaitingRate(): List<TransactionEntity> = live(rows.value).filter { it.isAwaitingRate() }

    override suspend fun applyRate(
        id: String,
        amount: Long,
        gbpRate: String,
    ): Int {
        val changed = rows.value.count { it.id == id && it.isAwaitingRate() }
        rows.value =
            rows.value.map { if (it.id == id && it.isAwaitingRate()) it.copy(amount = amount, gbpRate = gbpRate) else it }
        return changed
    }

    override suspend fun countMatching(
        source: String,
        charged: Long,
        currency: String?,
        merchant: String,
        occurredAt: Long,
    ): Int =
        rows.value.count {
            it.deletedAt == null && it.source == source &&
                it.originalCurrency == currency && (it.originalAmount ?: it.amount) == charged &&
                it.merchant == merchant && it.occurredAt == occurredAt
        }

    override suspend fun topCategoryIds(limit: Int): List<String> =
        rows.value
            .filter { it.deletedAt == null }
            .mapNotNull { it.categoryId }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }

    override suspend fun softDelete(
        id: String,
        deletedAt: Long,
    ) {
        rows.value = rows.value.map { if (it.id == id) it.copy(deletedAt = deletedAt) else it }
    }

    override suspend fun restore(id: String) {
        rows.value = rows.value.map { if (it.id == id) it.copy(deletedAt = null) else it }
    }
}
