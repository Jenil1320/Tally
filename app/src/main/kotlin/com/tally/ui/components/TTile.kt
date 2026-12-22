package com.tally.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme
import com.tally.ui.theme.Tone

/** The icon for a category's stored colour index, or null when the payment has no category. */
fun categoryIcon(colorIndex: Int): ImageVector = CATEGORY_ICONS[colorIndex.mod(CATEGORY_ICONS.size)]

// In the order of `DefaultCategories` and `TallyColors.categories`.
private val CATEGORY_ICONS =
    listOf(
        TIcons.Basket,
        TIcons.Cutlery,
        TIcons.Train,
        TIcons.Bag,
        TIcons.Receipt,
        TIcons.Heart,
        TIcons.Ticket,
        TIcons.Sofa,
        TIcons.Shapes,
        TIcons.Home,
        TIcons.Repeat,
    )

/** The coloured square with an icon that starts a row. Decorative: the row's text says the same. */
@Composable
fun TTile(
    icon: ImageVector,
    tone: Tone,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    TileBox(color = tone.tile, size = size, modifier = modifier) {
        Icon(imageVector = icon, contentDescription = null, tint = tone.ink, modifier = Modifier.size(size / 2))
    }
}

/** A category's tile, or a question mark when [colorIndex] is null. */
@Composable
fun TCategoryTile(
    colorIndex: Int?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    if (colorIndex != null) {
        TTile(icon = categoryIcon(colorIndex), tone = TallyTheme.colors.category(colorIndex), modifier = modifier, size = size)
    } else {
        TileBox(color = TallyTheme.colors.line, size = size, modifier = modifier) {
            CapFontScale(max = 1.3f) { TText(text = "?", style = TallyTheme.typography.row) }
        }
    }
}

@Composable
private fun TileBox(
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            modifier
                .clearAndSetSemantics {}
                .size(size)
                .clip(TallyTheme.shapes.tile)
                .background(color),
        contentAlignment = Alignment.Center,
    ) { content() }
}
