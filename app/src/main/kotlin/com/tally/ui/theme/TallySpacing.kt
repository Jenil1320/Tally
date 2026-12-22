package com.tally.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The spacing scale. A card starts at [screen] from the edge and its content at
 * another [inner], so every title, label and row starts on the same line, 32 dp in.
 */
@Immutable
data class TallySpacing(
    val screen: Dp = 16.dp,
    val inner: Dp = 16.dp,
    // The space between two blocks on a screen.
    val block: Dp = 16.dp,
    // The space between two things in a row.
    val gap: Dp = 12.dp,
    val rowHeight: Dp = 64.dp,
    val controlHeight: Dp = 52.dp,
    val minTouchTarget: Dp = 44.dp,
)
