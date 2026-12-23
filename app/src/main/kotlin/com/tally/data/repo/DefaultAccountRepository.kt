package com.tally.data.repo

import com.tally.core.id.UlidGenerator
import com.tally.core.money.Pence
import com.tally.core.time.Clock
import com.tally.data.db.dao.AccountDao
import com.tally.data.db.entity.AccountEntity
import com.tally.data.db.entity.AutoDebitEntity
import com.tally.di.IoDispatcher
import com.tally.domain.model.Account
import com.tally.domain.model.AutoDebit
import com.tally.domain.repo.AccountRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import javax.inject.Inject

/** Room-backed [AccountRepository]. */
class DefaultAccountRepository
    @Inject
    constructor(
        private val dao: AccountDao,
        private val ulidGenerator: UlidGenerator,
        private val clock: Clock,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : AccountRepository {
        override fun observeAccounts(): Flow<List<Account>> =
            dao.observeAccounts()
                .map { rows -> rows.map { Account(it.id, it.name) } }
                .flowOn(ioDispatcher)

        override suspend fun addAccount(name: String): String =
            withContext(ioDispatcher) {
                val id = ulidGenerator.next()
                dao.insertAccount(AccountEntity(id, name, clock.nowMillis()))
                id
            }

        override suspend fun renameAccount(
            id: String,
            name: String,
        ) = withContext(ioDispatcher) { dao.renameAccount(id, name) }

        override suspend fun deleteAccount(id: String) = withContext(ioDispatcher) { dao.deleteAccount(id) }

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
                        id = debit.id,
                        name = debit.name,
                        amount = debit.amount.value,
                        day = debit.day,
                        accountId = debit.accountId,
                        categoryId = debit.categoryId,
                        paysCard = debit.paysCard,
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
    accountId = accountId,
    categoryId = categoryId,
    paysCard = paysCard,
    startsOn = startsOn.toEpochDays().toLong(),
    createdAt = createdAt,
    deletedAt = null,
)
