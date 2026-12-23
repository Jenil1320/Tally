package com.tally.ui.model

import com.tally.core.money.Pence
import com.tally.domain.model.Category

/**
 * One category against its monthly limit.
 *
 * @property fraction how much of the limit is spent. Above 1 the limit is passed.
 * @property note "£97 left" or "£30 over".
 */
data class LimitUi(
    val name: String,
    val colorIndex: Int,
    val fraction: Float,
    val note: String,
) {
    val over: Boolean get() = fraction > 1f
}

/** Where [spent] stands against [limit]. The limit must be more than zero. */
fun limitUi(
    category: Category,
    spent: Pence,
    limit: Pence,
): LimitUi =
    LimitUi(
        name = category.name,
        colorIndex = category.colorIndex,
        // Compared in pence, so one penny over a large limit still counts as over.
        fraction = if (spent > limit) maxOf(OVER, spent.value.toFloat() / limit.value) else spent.value.toFloat() / limit.value,
        note = if (spent > limit) "${(spent - limit).roughly()} over" else "${(limit - spent).roughly()} left",
    )

/** The smallest fraction that shows as passed. */
private const val OVER = 1.001f
