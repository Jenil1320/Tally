package com.tally.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.tally.data.db.entity.CategoryEntity
import com.tally.data.db.entity.TransactionEntity

/** Whole-table reads for the export, and an insert-only write for the import. */
@Dao
interface BackupDao {
    /** Every row, tombstoned ones included, oldest first. */
    @Query("SELECT * FROM transactions ORDER BY createdAt ASC, id ASC")
    suspend fun allTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC")
    suspend fun allCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    /** Adds the rows that are not there yet: all of them or, on an error, none. Never changes a stored row. */
    @Transaction
    suspend fun addMissing(
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
    ) {
        insertCategories(categories)
        insertTransactions(transactions)
    }
}
