package com.tally.data.repo

import com.tally.core.id.UlidGenerator
import com.tally.core.money.HOME_CURRENCY
import com.tally.core.money.Money
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.data.db.dao.TransactionDao
import com.tally.di.IoDispatcher
import com.tally.domain.model.NewTransaction
import com.tally.domain.model.Transaction
import com.tally.domain.model.TransactionSource
import com.tally.domain.repo.TransactionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import java.math.BigDecimal
import javax.inject.Inject

/** Room-backed [TransactionRepository]. Maps entities to domain off the IO dispatcher. */
class DefaultTransactionRepository
    @Inject
    constructor(
        private val dao: TransactionDao,
        private val ulidGenerator: UlidGenerator,
        private val clock: Clock,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : TransactionRepository {
        override fun observeAll(): Flow<List<Transaction>> =
            dao.observeAll()
                .map { rows -> rows.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override fun observeBetween(
            from: Instant,
            until: Instant,
        ): Flow<List<Transaction>> =
            dao.observeBetween(from.toEpochMilliseconds(), until.toEpochMilliseconds())
                .map { rows -> rows.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override suspend fun findById(id: String): Transaction? =
            withContext(ioDispatcher) {
                dao.findById(id)?.toDomain()
            }

        override suspend fun add(draft: NewTransaction): String =
            withContext(ioDispatcher) {
                val id = ulidGenerator.next()
                dao.insert(draft.toEntity(id = id, createdAt = clock.now()))
                id
            }

        override suspend fun addOnce(
            id: String,
            draft: NewTransaction,
        ) = withContext(ioDispatcher) {
            dao.insertIfNew(draft.toEntity(id = id, createdAt = clock.now()))
        }

        override suspend fun update(
            id: String,
            draft: NewTransaction,
        ) = withContext(ioDispatcher) {
            val existing = dao.findById(id) ?: return@withContext
            val keepAmount = existing.originalCurrency != null && draft.amount.isZero
            val amount = if (keepAmount) existing.amount else draft.amount.value
            dao.update(
                existing.copy(
                    amount = amount,
                    gbpRate = existing.gbpRate.takeIf { amount == existing.amount },
                    merchant = draft.merchant,
                    note = draft.note,
                    categoryId = draft.categoryId,
                    occurredAt = draft.occurredAt.toEpochMilliseconds(),
                    source = draft.source.name,
                    myShare = draft.myShare?.value,
                ),
            )
        }

        override suspend fun updateCategory(
            id: String,
            categoryId: String?,
        ) = withContext(ioDispatcher) {
            dao.updateCategory(id, categoryId)
        }

        override suspend fun updateShare(
            id: String,
            myShare: Pence?,
        ) = withContext(ioDispatcher) {
            val existing = dao.findById(id) ?: return@withContext
            if (myShare != null && (myShare.value < 0 || myShare.value > existing.amount)) return@withContext
            dao.updateShare(id, myShare?.value)
        }

        override suspend fun awaitingRate(): List<Transaction> =
            withContext(ioDispatcher) {
                dao.awaitingRate().map { it.toDomain() }
            }

        override suspend fun applyRate(
            id: String,
            amount: Pence,
            rate: BigDecimal,
        ): Boolean =
            withContext(ioDispatcher) {
                dao.applyRate(id, amount.value, rate.toPlainString()) > 0
            }

        override suspend fun topCategoryIds(limit: Int): List<String> =
            withContext(ioDispatcher) {
                dao.topCategoryIds(limit)
            }

        override suspend fun notificationTransactionExists(
            charged: Money,
            merchant: String,
            occurredAt: Instant,
        ): Boolean =
            withContext(ioDispatcher) {
                dao.countMatching(
                    source = TransactionSource.NOTIFICATION.name,
                    charged = charged.minorUnits,
                    currency = charged.currency.takeIf { it != HOME_CURRENCY },
                    merchant = merchant,
                    occurredAt = occurredAt.toEpochMilliseconds(),
                ) > 0
            }

        override suspend fun softDelete(id: String) =
            withContext(ioDispatcher) {
                dao.softDelete(id, clock.nowMillis())
            }

        override suspend fun restore(id: String) =
            withContext(ioDispatcher) {
                dao.restore(id)
            }

        override suspend fun countLive(): Int =
            withContext(ioDispatcher) {
                dao.countLive()
            }
    }
