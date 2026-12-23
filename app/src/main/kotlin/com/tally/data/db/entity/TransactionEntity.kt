package com.tally.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room row for a transaction. Primitives only (money as `Long` pence, time as
 * epoch-milli `Long`), so no type converters are needed; the repository maps to
 * `domain.model.Transaction`.
 *
 * - PK is a ULID (sorts by creation time).
 * - Indexed on `categoryId`, `occurredAt`, and `deletedAt` — the columns the
 *   list, date-range, and live-rows queries filter/sort on (ARCHITECTURE §1).
 * - `deletedAt` is the soft-delete tombstone (null = live).
 * - `smsRaw` holds the original bank SMS; it is encrypted at rest from M4 and is
 *   excluded from any future cloud-sync payload (PRIVACY). Null in v1.
 * - Deleting a category nulls the FK rather than cascading away spend history.
 * - `myShare` (schema v2) is the part of `amount` that is the user's own spend,
 *   in pence. Null means "all of it" — every row from before v2 stays null.
 * - `originalAmount` and `originalCurrency` (schema v3) are what was charged, in
 *   the currency's minor units, for a payment that was not in GBP. `gbpRate` is
 *   the rate that gave `amount`, as exact decimal text. All null for GBP.
 * - `accountId` (schema v4) is the account that paid. Null when it is not known.
 */
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("categoryId"),
        Index("occurredAt"),
        Index("deletedAt"),
        Index("accountId"),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val amount: Long,
    val merchant: String,
    val note: String?,
    val categoryId: String?,
    val occurredAt: Long,
    val createdAt: Long,
    val source: String,
    val smsRaw: String?,
    val deletedAt: Long?,
    val myShare: Long? = null,
    val originalAmount: Long? = null,
    val originalCurrency: String? = null,
    val gbpRate: String? = null,
    val accountId: String? = null,
)
