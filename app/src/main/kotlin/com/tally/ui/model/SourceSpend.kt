package com.tally.ui.model

import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.vector.ImageVector
import com.tally.core.money.Pence
import com.tally.domain.insight.DatedTransaction
import com.tally.domain.insight.total
import com.tally.domain.model.TransactionSource
import com.tally.ui.components.TIcons
import com.tally.ui.theme.TallyColors
import com.tally.ui.theme.Tone
import kotlinx.coroutines.flow.map

/** What reached the app one way (Google Pay, by hand) in a period. */
data class SourceSpend(
    val source: TransactionSource,
    val count: Int,
    val total: Pence,
)

/** Groups payments by how they arrived, largest total first. */
fun sourceSpend(payments: List<DatedTransaction>): List<SourceSpend> =
    payments
        .groupBy { it.transaction.source }
        .map { (source, group) -> SourceSpend(source, group.size, group.total()) }
        .sortedByDescending { it.total.value }

val TransactionSource.icon: ImageVector
    get() =
        when (this) {
            TransactionSource.NOTIFICATION -> TIcons.Phone
            TransactionSource.MANUAL -> TIcons.Pencil
            TransactionSource.SMS -> TIcons.Message
            TransactionSource.IMPORT -> TIcons.Download
            TransactionSource.AUTO_DEBIT -> TIcons.Repeat
        }

/** Borrows the category tones that differ most from each other. */
fun TransactionSource.tone(colors: TallyColors): Tone =
    when (this) {
        TransactionSource.NOTIFICATION -> colors.category(9)
        TransactionSource.MANUAL -> colors.category(1)
        TransactionSource.SMS -> colors.category(2)
        TransactionSource.IMPORT -> colors.category(3)
        TransactionSource.AUTO_DEBIT -> colors.category(5)
    }
