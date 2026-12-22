package com.tally.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/**
 * Corner-radius tokens. [row] shapes the ripple and the selected fill of a row,
 * [sheet] is the top radius for the payment sheet, [pill] is fully rounded for
 * buttons and choices.
 */
@Immutable
data class TallyShapes(
    val row: RoundedCornerShape = RoundedCornerShape(16.dp),
    val sheet: RoundedCornerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    val pill: RoundedCornerShape = RoundedCornerShape(percent = 50),
)

val LocalTallyShapes = staticCompositionLocalOf { TallyShapes() }
