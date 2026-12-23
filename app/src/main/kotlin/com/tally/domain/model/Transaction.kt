package com.tally.domain.model

import com.tally.core.money.Money
import com.tally.core.money.Pence
import kotlinx.datetime.Instant
import java.math.BigDecimal

/**
 * A single recorded transaction, in domain terms (no Room/Android types).
 *
 * [amount] is signed in spend terms: a purchase is **positive** (money out), a
 * refund/credit is **negative** (money back). "Spent today/this month" is the
 * sum of amounts, so refunds correctly reduce the total. Income tracking is out
 * of scope (CONTRIBUTING §16), so there is no separate income concept.
 *
 * @property occurredAt when the spend happened (user-editable).
 * @property createdAt when the row was written (immutable; ULIDs also encode it).
 * @property myShare the part of [amount] that was the user's own spend, when
 *   someone else covered the rest (a shared meal). Null means the whole [amount]
 *   is theirs. Cash flow always uses [amount]; [myShare] is for awareness only
 *   (see ADR-0010).
 * @property original what was charged, when the payment was in another currency.
 *   Null for a GBP payment. [amount] is then its value in pounds.
 * @property gbpRate the rate that turned [original] into [amount]. Null when
 *   there is no rate yet, or when the user typed the GBP amount (see ADR-0011).
 * @property accountId the account that paid, or null when it is not known.
 */
data class Transaction(
    val id: String,
    val amount: Pence,
    val merchant: String,
    val note: String?,
    val categoryId: String?,
    val occurredAt: Instant,
    val createdAt: Instant,
    val source: TransactionSource,
    val myShare: Pence? = null,
    val original: Money? = null,
    val gbpRate: BigDecimal? = null,
    val accountId: String? = null,
) {
    /** What this transaction cost the user personally: [myShare], or the whole [amount]. */
    val ownSpend: Pence get() = myShare ?: amount

    /** True when the user recorded a share that is smaller than what was paid. */
    val isShared: Boolean get() = myShare != null && myShare < amount

    /** True for a foreign payment with no GBP amount yet. It counts as zero in totals until it has one. */
    val awaitingRate: Boolean get() = original != null && gbpRate == null && amount.isZero
}

/** How a transaction entered Tally. */
enum class TransactionSource {
    /** Typed in via the Add sheet. */
    MANUAL,

    /** Parsed from a bank SMS the user granted access to (M4). */
    SMS,

    /**
     * Auto-captured from a payment app's notification (Google Pay / Wallet), read
     * via a [NotificationListenerService][android.service.notification.NotificationListenerService]
     * the user granted access to. Best-effort — the user can edit or remove it.
     */
    NOTIFICATION,

    /** Brought in by the CSV importer (M4). */
    IMPORT,

    /** Recorded by the app on the day of an [AutoDebit] that the user typed in. */
    AUTO_DEBIT,
}
