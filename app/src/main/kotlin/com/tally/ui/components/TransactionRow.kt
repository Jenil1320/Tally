package com.tally.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tally.core.money.Pence
import com.tally.ui.theme.TallyTheme

/**
 * View state for one payment row. The ViewModel joins the category, so the row
 * only draws.
 *
 * @property amount the full amount paid. This is what cash flow counts.
 * @property colorIndex null when the payment has no category. The row then asks for one.
 * @property unconverted what was charged in another currency (`EUR 12.50`), while there
 *   is no GBP amount yet. The row shows it in place of a false £0.00. Null otherwise.
 */
data class TransactionRowUi(
    val id: String,
    val merchant: String,
    val amount: Pence,
    val colorIndex: Int?,
    val unconverted: String? = null,
)

/** One payment: the category's tile, the shop and the amount. */
@Composable
fun TTransactionRow(
    item: TransactionRowUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TRow(
        title = item.merchant,
        note = if (item.colorIndex == null) "Choose a category" else null,
        noteColor = TallyTheme.colors.onTint,
        tile = { TCategoryTile(item.colorIndex) },
        onClick = onClick,
        onClickLabel = "Open this payment",
        modifier = modifier,
    ) {
        if (item.unconverted != null) {
            TText(text = item.unconverted, style = TallyTheme.typography.row, maxLines = 1)
        } else {
            TNum(amount = item.amount)
        }
    }
}
