package com.tally.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.tally.core.money.Pence
import com.tally.ui.theme.TallyTheme

/**
 * View state for one payment row. The ViewModel joins the category, so the row
 * only draws.
 *
 * @property amount the full amount paid. This is what cash flow counts.
 * @property colorIndex null when the payment has no category. The row then asks for one.
 * @property original what was charged in another currency (`EUR 12.50`), or null
 *   for a GBP payment. Shown under the GBP amount.
 * @property awaitingRate true when there is no GBP amount yet. The row then leads
 *   with [original], so it never shows a false £0.00.
 */
data class TransactionRowUi(
    val id: String,
    val merchant: String,
    val amount: Pence,
    val colorIndex: Int?,
    val original: String? = null,
    val awaitingRate: Boolean = false,
)

/** One payment: the category's tile, the shop and the amount. */
@Composable
fun TTransactionRow(
    item: TransactionRowUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typography = TallyTheme.typography
    val quiet = TallyTheme.colors.mid
    TRow(
        title = item.merchant,
        note = if (item.colorIndex == null) "Choose a category" else null,
        noteColor = TallyTheme.colors.onTint,
        tile = { TCategoryTile(item.colorIndex) },
        onClick = onClick,
        onClickLabel = "Open this payment",
        modifier = modifier,
    ) {
        Column(horizontalAlignment = Alignment.End) {
            if (item.awaitingRate) {
                TText(text = item.original.orEmpty(), style = typography.row, maxLines = 1)
                TText(text = "GBP to follow", style = typography.support, color = quiet)
            } else {
                TNum(amount = item.amount)
                item.original?.let { TText(text = it, style = typography.support, color = quiet, maxLines = 1) }
            }
        }
    }
}
