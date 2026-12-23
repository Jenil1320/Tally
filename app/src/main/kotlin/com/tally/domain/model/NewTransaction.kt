package com.tally.domain.model

import com.tally.core.money.HOME_CURRENCY
import com.tally.core.money.Money
import com.tally.core.money.Pence
import kotlinx.datetime.Instant

/**
 * A transaction about to be created. The repository mints the ULID id and the
 * `createdAt` stamp, so callers (the Add sheet, the SMS parser, the seeder)
 * supply only the meaningful fields.
 *
 * [myShare], when set, must lie between zero and [amount].
 *
 * [original] is what was charged, for a payment in another currency. When it is
 * set and [amount] is zero, the GBP amount is filled in once a rate is known.
 *
 * [accountId] is the account that paid, when it is known.
 */
data class NewTransaction(
    val amount: Pence,
    val merchant: String,
    val occurredAt: Instant,
    val note: String? = null,
    val categoryId: String? = null,
    val source: TransactionSource = TransactionSource.MANUAL,
    val myShare: Pence? = null,
    val original: Money? = null,
    val accountId: String? = null,
) {
    init {
        require(myShare == null || (amount.value >= 0 && myShare.value in 0..amount.value)) {
            "myShare ${myShare?.value} must be between 0 and the amount ${amount.value}"
        }
        require(original?.currency != HOME_CURRENCY) { "original is only for another currency" }
    }
}
