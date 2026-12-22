package com.tally.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme

/** How much a button asks for attention. A screen has one [Main] button at most. */
enum class TButtonKind { Main, Soft, Bad }

/** A full-width style button, 52 dp tall. Two side by side share the width with `Modifier.weight(1f)`. */
@Composable
fun TButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: TButtonKind = TButtonKind.Main,
    enabled: Boolean = true,
) {
    val colors = TallyTheme.colors
    val (background, foreground) =
        when {
            !enabled -> colors.line to colors.mid
            kind == TButtonKind.Main -> colors.brand to colors.onBrand
            kind == TButtonKind.Soft -> colors.tint to colors.onTint
            else -> colors.badTint to colors.bad
        }
    Box(
        modifier =
            modifier
                .clip(TallyTheme.shapes.button)
                .background(background)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = TallyTheme.spacing.controlHeight)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        TText(text = text, style = TallyTheme.typography.row, color = foreground, textAlign = TextAlign.Center)
    }
}

/** The one action of a screen's header, for example "Add". */
@Composable
fun THeaderButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
) {
    val colors = TallyTheme.colors
    Row(
        modifier =
            modifier
                .clip(CircleShape)
                .background(colors.brand)
                .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                .heightIn(min = TallyTheme.spacing.minTouchTarget)
                .padding(start = 18.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = colors.onBrand, modifier = Modifier.size(20.dp))
        TText(text = text, style = TallyTheme.typography.row, color = colors.onBrand, maxLines = 1)
    }
}
