package com.tally.domain.repo

import com.tally.domain.model.Account
import com.tally.domain.model.AutoDebit
import kotlinx.coroutines.flow.Flow

/** The accounts the user typed in, and the payments that leave them by themselves. */
interface AccountRepository {
    /** Every account, in the order the user added them. */
    fun observeAccounts(): Flow<List<Account>>

    /** Adds an account and returns its new id. */
    suspend fun addAccount(name: String): String

    suspend fun renameAccount(
        id: String,
        name: String,
    )

    /** Removes an account. Its payments and auto debits stay, with no account. */
    suspend fun deleteAccount(id: String)

    /** Every live auto debit. */
    fun observeAutoDebits(): Flow<List<AutoDebit>>

    /** Adds [debit], or replaces the one with its id. A blank id is a new one. */
    suspend fun saveAutoDebit(debit: AutoDebit)

    /** Stops an auto debit. The payments it already recorded stay. */
    suspend fun deleteAutoDebit(id: String)
}
