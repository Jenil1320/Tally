package com.tally.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tally.core.money.Pence
import com.tally.ui.theme.TallyTheme

/**
 * View state for one transaction row, resolved by the ViewModel (the category
 * is already joined, so the row stays a dumb renderer).
 *
 * @property amount the full amount paid. This is what cash flow counts.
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
    val subtitle: String,
    val original: String? = null,
    val awaitingRate: Boolean = false,
)

/** One payment: a category dot, the merchant with a quiet subtitle, and the amount. */
@Composable
fun TTransactionRow(
    item: TransactionRowUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typography = TallyTheme.typography
    val quiet = TallyTheme.colors.textLo
    TRow(
        title = item.merchant,
        subtitle = item.subtitle,
        dot = categoryColor(item.colorIndex),
        onClick = onClick,
        onClickLabel = "Open ${item.merchant}",
        modifier = modifier,
    ) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (item.awaitingRate) {
                TText(text = item.original.orEmpty(), style = typography.numericMedium, maxLines = 1)
                TText(text = "GBP to follow", style = typography.caption, color = quiet)
            } else {
                TNum(amount = item.amount)
                item.original?.let { TText(text = it, style = typography.numericSmall, color = quiet, maxLines = 1) }
            }
        }
    }
}
