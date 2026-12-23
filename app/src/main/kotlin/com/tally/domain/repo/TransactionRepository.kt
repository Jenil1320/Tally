package com.tally.domain.repo

import com.tally.core.money.Money
import com.tally.core.money.Pence
import com.tally.domain.model.NewTransaction
import com.tally.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.Instant
import java.math.BigDecimal

/**
 * The source of truth for transactions (ARCHITECTURE §2). Screens subscribe to
 * the [Flow]s and never cache derived state the repo couldn't recompute.
 */
interface TransactionRepository {
    /** Live transactions, newest first. */
    fun observeAll(): Flow<List<Transaction>>

    /** Live transactions with `occurredAt` in `[from, until)`. */
    fun observeBetween(
        from: Instant,
        until: Instant,
    ): Flow<List<Transaction>>

    /** A single transaction by id, or null if it doesn't exist. */
    suspend fun findById(id: String): Transaction?

    /** Creates a transaction and returns its new ULID. */
    suspend fun add(draft: NewTransaction): String

    /** Creates a transaction with this [id]. Does nothing if there is, or ever was, one with it. */
    suspend fun addOnce(
        id: String,
        draft: NewTransaction,
    )

    /**
     * Applies [draft]'s editable fields to the transaction [id], preserving its
     * id, createdAt, smsRaw, account, and soft-delete state. No-op if [id] is unknown.
     *
     * The original currency amount is a record of what was charged, so it is kept
     * and [NewTransaction.original] is ignored. A new GBP amount drops the stored
     * rate, because the rate no longer explains it. A zero GBP amount on a foreign
     * payment means "no GBP amount given", and leaves the stored one alone.
     */
    suspend fun update(
        id: String,
        draft: NewTransaction,
    )

    /** Sets only the category of a transaction (the notification quick-picker). */
    suspend fun updateCategory(
        id: String,
        categoryId: String?,
    )

    /**
     * Sets only the user's share of a transaction (the capture notification's
     * share actions). A share outside zero to the amount paid, or an unknown
     * [id], is ignored. Null clears the share.
     */
    suspend fun updateShare(
        id: String,
        myShare: Pence?,
    )

    /** Live foreign payments that have no GBP amount yet. */
    suspend fun awaitingRate(): List<Transaction>

    /**
     * Gives a waiting foreign payment its GBP [amount] and the [rate] used. Returns
     * false, and changes nothing, if the payment no longer waits for one.
     */
    suspend fun applyRate(
        id: String,
        amount: Pence,
        rate: BigDecimal,
    ): Boolean

    /** The most-used category ids across live rows, most-frequent first, up to [limit]. */
    suspend fun topCategoryIds(limit: Int): List<String>

    /**
     * True if a notification-sourced transaction that was charged this exact amount, merchant,
     * and time already exists — the de-dup guard so rescanning the notification
     * shade can't log the same payment twice.
     */
    suspend fun notificationTransactionExists(
        charged: Money,
        merchant: String,
        occurredAt: Instant,
    ): Boolean

    /** Soft-deletes (tombstones) a transaction. */
    suspend fun softDelete(id: String)

    /** Puts a soft-deleted transaction back, exactly as it was. */
    suspend fun restore(id: String)

    /** Count of live transactions — used by the first-run seeder. */
    suspend fun countLive(): Int
}
