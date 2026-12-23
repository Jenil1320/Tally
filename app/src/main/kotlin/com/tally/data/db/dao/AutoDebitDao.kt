package com.tally.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.tally.data.db.entity.AutoDebitChanges
import com.tally.data.db.entity.AutoDebitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AutoDebitDao {
    @Query("SELECT * FROM auto_debits WHERE deletedAt IS NULL ORDER BY createdAt ASC, id ASC")
    fun observeAutoDebits(): Flow<List<AutoDebitEntity>>

    @Insert
    suspend fun insertAutoDebit(debit: AutoDebitEntity)

    @Update(entity = AutoDebitEntity::class)
    suspend fun updateAutoDebit(changes: AutoDebitChanges)

    @Query("UPDATE auto_debits SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteAutoDebit(
        id: String,
        deletedAt: Long,
    )
}
