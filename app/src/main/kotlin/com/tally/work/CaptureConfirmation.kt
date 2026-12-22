package com.tally.work

import android.content.Context
import com.tally.core.money.MoneyFormat
import com.tally.domain.model.Transaction
import com.tally.domain.notify.categoryCandidates
import com.tally.domain.repo.CategoryRepository
import com.tally.domain.repo.TransactionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Posts the capture notification for a stored transaction, from what is stored
 * now. Posting again after a change (a category, a GBP amount) updates the same
 * notification.
 */
class CaptureConfirmation
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val transactionRepository: TransactionRepository,
        private val categoryRepository: CategoryRepository,
    ) {
        suspend fun post(transactionId: String) {
            val transaction = transactionRepository.findById(transactionId) ?: return
            val categories = categoryRepository.observeAll().first()
            val chosen = categories.find { it.id == transaction.categoryId }
            CaptureNotifier.show(
                context = context,
                transactionId = transactionId,
                merchant = transaction.merchant,
                amountText = captureAmountText(transaction),
                categoryName = chosen?.name,
                candidates =
                    if (chosen == null) {
                        categoryCandidates(transactionRepository.topCategoryIds(CANDIDATE_COUNT), categories, CANDIDATE_COUNT)
                    } else {
                        emptyList()
                    },
                // A share is a part of the GBP amount, so it cannot be asked for before there is one.
                share = if (transaction.awaitingRate) CaptureShare.NotYet else CaptureShare.Auto,
            )
        }

        private companion object {
            const val CANDIDATE_COUNT = 3
        }
    }

/** `£4.20`, or `EUR 12.50 (about £10.44)`, or `EUR 12.50 (GBP to follow)` while there is no rate. */
internal fun captureAmountText(transaction: Transaction): String {
    val gbp = MoneyFormat.format(transaction.amount)
    val original = transaction.original?.format() ?: return gbp
    return if (transaction.awaitingRate) "$original (GBP to follow)" else "$original (about $gbp)"
}
