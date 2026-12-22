package com.tally.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme

/** Space from the screen edge to a row's ripple. With [ROW_INNER] it adds up to the 20 dp side margin. */
private val ROW_OUTER = 8.dp
private val ROW_INNER = 12.dp

/**
 * The one row shape in the app: an optional category [dot], a [title] with a
 * quiet [subtitle], and whatever stands on the right ([trailing]). Rows have no
 * box and no divider. They bring their own side margin, so place them in a
 * full-width column. [selected] fills the row, for a row that filters the screen.
 */
@Composable
fun TRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color = TallyTheme.colors.textLo,
    dot: Color? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    val shape = TallyTheme.shapes.row
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = ROW_OUTER)
                .clip(shape)
                .then(if (selected) Modifier.background(TallyTheme.colors.bg2) else Modifier)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(),
                            role = Role.Button,
                            onClickLabel = onClickLabel,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                )
                .heightIn(min = TallyTheme.spacing.rowHeight)
                .padding(horizontal = ROW_INNER, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (dot != null) TCatDot(color = dot)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            TText(text = title, style = TallyTheme.typography.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) TText(text = subtitle, style = TallyTheme.typography.caption, color = subtitleColor)
        }
        trailing()
    }
}
