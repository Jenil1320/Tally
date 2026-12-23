package com.tally.domain.repo

import com.tally.domain.model.AutoDebit
import kotlinx.coroutines.flow.Flow

/** The recurring payments that the user typed in. */
interface AutoDebitRepository {
    /** Every live auto debit. */
    fun observeAutoDebits(): Flow<List<AutoDebit>>

    /** Adds [debit], or replaces the one with its id. A blank id is a new one. */
    suspend fun saveAutoDebit(debit: AutoDebit)

    /** Stops an auto debit. The payments it already recorded stay. */
    suspend fun deleteAutoDebit(id: String)
}
