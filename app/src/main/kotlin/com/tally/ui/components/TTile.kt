package com.tally.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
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

/** The sizes of a tile: in a row, beside the main amount, and as the picture of a first step. */
enum class TTileSize(
    val box: Dp,
    val icon: Dp,
    val corner: Dp,
) {
    Row(box = 40.dp, icon = 20.dp, corner = 12.dp),
    Amount(box = 56.dp, icon = 32.dp, corner = 16.dp),
    Picture(box = 72.dp, icon = 34.dp, corner = 24.dp),
}

/** The coloured square with an icon that starts a row. Decorative: the row's text says the same. */
@Composable
fun TTile(
    icon: ImageVector,
    tone: Tone,
    modifier: Modifier = Modifier,
    size: TTileSize = TTileSize.Row,
) {
    TileBox(color = tone.tile, size = size, modifier = modifier) {
        TIcon(icon = icon, tint = tone.ink, size = size.icon)
    }
}

/** A category's tile, or a question mark when [colorIndex] is null. */
@Composable
fun TCategoryTile(
    colorIndex: Int?,
    modifier: Modifier = Modifier,
    size: TTileSize = TTileSize.Row,
) {
    if (colorIndex != null) {
        TTile(icon = categoryIcon(colorIndex), tone = TallyTheme.colors.category(colorIndex), modifier = modifier, size = size)
    } else {
        TileBox(color = TallyTheme.colors.line, size = size, modifier = modifier) {
            CapFontScale(max = 1.3f) { TText(text = "?", style = TallyTheme.typography.group) }
        }
    }
}

@Composable
private fun TileBox(
    color: Color,
    size: TTileSize,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            modifier
                .clearAndSetSemantics {}
                .size(size.box)
                .clip(RoundedCornerShape(size.corner))
                .background(color),
        contentAlignment = Alignment.Center,
    ) { content() }
}
