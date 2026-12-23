package com.tally.fakes

import com.tally.core.money.HOME_CURRENCY
import com.tally.core.money.Money
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.domain.model.NewTransaction
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.domain.repo.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Instant
import java.math.BigDecimal

/** In-memory [TransactionRepository] for ViewModel tests. */
class FakeTransactionRepository(
    private val clock: Clock,
) : TransactionRepository {
    private val items = MutableStateFlow<List<Transaction>>(emptyList())
    private val deleted = mutableListOf<Transaction>()
    private var nextId = 0

    override fun observeAll(): Flow<List<Transaction>> = items.map { list -> list.sortedByDescending { it.occurredAt } }

    override fun observeBetween(
        from: Instant,
        until: Instant,
    ): Flow<List<Transaction>> =
        items.map { list ->
            list.filter { it.occurredAt >= from && it.occurredAt < until }
                .sortedByDescending { it.occurredAt }
        }

    override suspend fun findById(id: String): Transaction? = items.value.find { it.id == id }

    override suspend fun update(
        id: String,
        draft: NewTransaction,
    ) {
        items.value =
            items.value.map { existing ->
                if (existing.id == id) {
                    val keepAmount = existing.original != null && draft.amount.isZero
                    val amount = if (keepAmount) existing.amount else draft.amount
                    existing.copy(
                        amount = amount,
                        gbpRate = existing.gbpRate.takeIf { amount == existing.amount },
                        merchant = draft.merchant,
                        note = draft.note,
                        categoryId = draft.categoryId,
                        occurredAt = draft.occurredAt,
                        source = draft.source,
                        myShare = draft.myShare,
                    )
                } else {
                    existing
                }
            }
    }

    override suspend fun add(draft: NewTransaction): String {
        val id = "tx${nextId++}"
        insert(id, draft)
        return id
    }

    override suspend fun addOnce(
        id: String,
        draft: NewTransaction,
    ) {
        if ((items.value + deleted).none { it.id == id }) insert(id, draft)
    }

    private fun insert(
        id: String,
        draft: NewTransaction,
    ) {
        items.value =
            items.value +
            Transaction(
                id = id,
                amount = draft.amount,
                merchant = draft.merchant,
                note = draft.note,
                categoryId = draft.categoryId,
                occurredAt = draft.occurredAt,
                createdAt = clock.now(),
                source = draft.source,
                myShare = draft.myShare,
                original = draft.original,
                accountId = draft.accountId,
            )
    }

    override suspend fun updateCategory(
        id: String,
        categoryId: String?,
    ) {
        items.value = items.value.map { if (it.id == id) it.copy(categoryId = categoryId) else it }
    }

    override suspend fun updateShare(
        id: String,
        myShare: Pence?,
    ) {
        items.value =
            items.value.map { existing ->
                if (existing.id == id && (myShare == null || myShare.value in 0..existing.amount.value)) {
                    existing.copy(myShare = myShare)
                } else {
                    existing
                }
            }
    }

    override suspend fun awaitingRate(): List<Transaction> = items.value.filter { it.awaitingRate }

    override suspend fun applyRate(
        id: String,
        amount: Pence,
        rate: BigDecimal,
    ): Boolean {
        val waiting = items.value.any { it.id == id && it.awaitingRate }
        if (waiting) items.value = items.value.map { if (it.id == id) it.copy(amount = amount, gbpRate = rate) else it }
        return waiting
    }

    override suspend fun topCategoryIds(limit: Int): List<String> =
        items.value
            .mapNotNull { it.categoryId }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }

    override suspend fun notificationTransactionExists(
        charged: Money,
        merchant: String,
        occurredAt: Instant,
    ): Boolean =
        items.value.any {
            it.source == TransactionSource.NOTIFICATION &&
                (it.original ?: Money(it.amount.value, HOME_CURRENCY)) == charged &&
                it.merchant == merchant &&
                it.occurredAt == occurredAt
        }

    override suspend fun softDelete(id: String) {
        deleted.addAll(items.value.filter { it.id == id })
        items.value = items.value.filterNot { it.id == id }
    }

    override suspend fun restore(id: String) {
        items.value += deleted.filter { it.id == id }
        deleted.removeAll { it.id == id }
    }

    override suspend fun countLive(): Int = items.value.size
}
