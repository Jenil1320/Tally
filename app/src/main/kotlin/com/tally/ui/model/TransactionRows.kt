package com.tally.ui.model

import com.tally.domain.model.Category
import com.tally.domain.model.Transaction
import com.tally.ui.components.TransactionRowUi

/** Builds the row a screen shows for this payment. [category] is null when it has none. */
fun Transaction.toRowUi(category: Category?): TransactionRowUi =
    TransactionRowUi(
        id = id,
        merchant = merchant,
        amount = amount,
        colorIndex = category?.colorIndex,
        original = original?.format(),
        awaitingRate = awaitingRate,
    )
