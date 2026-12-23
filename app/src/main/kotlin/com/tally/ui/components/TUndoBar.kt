package com.tally.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme

/** Says what was just deleted and offers to put it back. TalkBack reads it when it appears. */
@Composable
fun TUndoBar(
    message: String,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TallyTheme.colors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(TallyTheme.shapes.button)
                .background(colors.ink)
                .heightIn(min = 56.dp)
                .padding(start = TallyTheme.spacing.inner, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap),
    ) {
        TText(
            text = message,
            color = colors.card,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        Box(
            modifier =
                Modifier
                    .clip(TallyTheme.shapes.tile)
                    .background(colors.card)
                    .clickable(role = Role.Button, onClick = onUndo)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            TText(text = "Undo", style = TallyTheme.typography.row, maxLines = 1)
        }
    }
}
