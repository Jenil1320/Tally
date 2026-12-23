package com.tally.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.tally.data.db.entity.AccountEntity
import com.tally.data.db.entity.AutoDebitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY createdAt ASC, id ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Insert
    suspend fun insertAccount(account: AccountEntity)

    @Query("UPDATE accounts SET name = :name WHERE id = :id")
    suspend fun renameAccount(
        id: String,
        name: String,
    )

    /** The foreign keys set `accountId` to null in the payments and auto debits of this account. */
    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteAccount(id: String)

    @Query("SELECT * FROM auto_debits WHERE deletedAt IS NULL ORDER BY createdAt ASC, id ASC")
    fun observeAutoDebits(): Flow<List<AutoDebitEntity>>

    @Insert
    suspend fun insertAutoDebit(debit: AutoDebitEntity)

    /** Changes what the user can edit. `startsOn` and `createdAt` stay. */
    @Query(
        "UPDATE auto_debits SET name = :name, amount = :amount, day = :day, accountId = :accountId, " +
            "categoryId = :categoryId, paysCard = :paysCard WHERE id = :id",
    )
    suspend fun updateAutoDebit(
        id: String,
        name: String,
        amount: Long,
        day: Int,
        accountId: String?,
        categoryId: String?,
        paysCard: Boolean,
    )

    @Query("UPDATE auto_debits SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteAutoDebit(
        id: String,
        deletedAt: Long,
    )
}
