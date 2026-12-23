package com.tally.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Room row for an account that the user typed in. */
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
)

/**
 * Room row for a payment that leaves an account each month. `startsOn` is a day
 * count from 1970, not a time, so a change of time zone cannot move it.
 * `deletedAt` is the soft-delete tombstone, so an import does not start it again.
 */
@Entity(
    tableName = "auto_debits",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("accountId"), Index("categoryId")],
)
data class AutoDebitEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amount: Long,
    val day: Int,
    val accountId: String?,
    val categoryId: String?,
    val paysCard: Boolean,
    val startsOn: Long,
    val createdAt: Long,
    val deletedAt: Long?,
)
