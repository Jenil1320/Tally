package com.tally.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp

/** Corner shapes, from the largest surface to the smallest part inside one. */
@Immutable
data class TallyShapes(
    val card: RoundedCornerShape = RoundedCornerShape(20.dp),
    val button: RoundedCornerShape = RoundedCornerShape(16.dp),
    val choice: RoundedCornerShape = RoundedCornerShape(14.dp),
    val tile: RoundedCornerShape = RoundedCornerShape(12.dp),
    val choiceOption: RoundedCornerShape = RoundedCornerShape(11.dp),
)
