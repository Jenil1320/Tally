package com.tally.data.repo

import com.tally.core.id.UlidGenerator
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.data.db.dao.AutoDebitDao
import com.tally.data.db.entity.AutoDebitChanges
import com.tally.data.db.entity.AutoDebitEntity
import com.tally.di.IoDispatcher
import com.tally.domain.model.AutoDebit
import com.tally.domain.repo.AutoDebitRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import javax.inject.Inject

/** Room-backed [AutoDebitRepository]. */
class DefaultAutoDebitRepository
    @Inject
    constructor(
        private val dao: AutoDebitDao,
        private val ulidGenerator: UlidGenerator,
        private val clock: Clock,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : AutoDebitRepository {
        override fun observeAutoDebits(): Flow<List<AutoDebit>> =
            dao.observeAutoDebits()
                .map { rows -> rows.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override suspend fun saveAutoDebit(debit: AutoDebit) =
            withContext(ioDispatcher) {
                if (debit.id.isBlank()) {
                    dao.insertAutoDebit(debit.toEntity(id = ulidGenerator.next(), createdAt = clock.nowMillis()))
                } else {
                    dao.updateAutoDebit(
                        AutoDebitChanges(
                            id = debit.id,
                            name = debit.name,
                            amount = debit.amount.value,
                            day = debit.day,
                            month = debit.month,
                            startsOn = debit.startsOn.toEpochDays().toLong(),
                            categoryId = debit.categoryId,
                            paysCard = debit.paysCard,
                        ),
                    )
                }
            }

        override suspend fun deleteAutoDebit(id: String) =
            withContext(ioDispatcher) {
                dao.softDeleteAutoDebit(id, clock.nowMillis())
            }
    }

private fun AutoDebitEntity.toDomain() =
    AutoDebit(
        id = id,
        name = name,
        amount = Pence(amount),
        day = day,
        month = month,
        accountId = accountId,
        categoryId = categoryId,
        paysCard = paysCard,
        startsOn = LocalDate.fromEpochDays(startsOn.toInt()),
    )

private fun AutoDebit.toEntity(
    id: String,
    createdAt: Long,
) = AutoDebitEntity(
    id = id,
    name = name,
    amount = amount.value,
    day = day,
    month = month,
    accountId = accountId,
    categoryId = categoryId,
    paysCard = paysCard,
    startsOn = startsOn.toEpochDays().toLong(),
    createdAt = createdAt,
    deletedAt = null,
)
