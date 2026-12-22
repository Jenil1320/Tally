package com.tally.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tally.ui.components.TCard
import com.tally.ui.components.TGroup
import com.tally.ui.components.TLimitRing
import com.tally.ui.components.TRow
import com.tally.ui.components.TText
import com.tally.ui.components.TTextAction
import com.tally.ui.components.categoryIcon
import com.tally.ui.model.LimitUi
import com.tally.ui.theme.TallyTheme

private const val COLUMNS = 3

/** From this system font size on, the names no longer fit under the rings. */
private const val LIST_FONT_SCALE = 1.3f

/** Every limit as a ring, three in a line. With large text they become a list. */
@Composable
internal fun Limits(
    limits: List<LimitUi>,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (limits.isEmpty()) {
        TCard(modifier = modifier) { TRow(title = "Set a monthly limit", chevron = true, onClick = onEdit) }
        return
    }
    TGroup(
        title = "Limits",
        modifier = modifier,
        trailing = { TTextAction(text = "Edit", onClickLabel = "Edit the limits", onClick = onEdit) },
    ) {
        if (LocalDensity.current.fontScale >= LIST_FONT_SCALE) {
            limits.forEach { limit ->
                TRow(
                    title = limit.name,
                    note = limit.note,
                    noteColor = limit.noteColor(),
                    tile = { TLimitRing(fraction = limit.fraction, icon = categoryIcon(limit.colorIndex)) },
                )
            }
        } else {
            limits.chunked(COLUMNS).forEach { line ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    line.forEach { LimitColumn(limit = it, modifier = Modifier.weight(1f)) }
                    // Keeps the columns in line when the last row is not full.
                    if (limits.size > COLUMNS) repeat(COLUMNS - line.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun LimitColumn(
    limit: LimitUi,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TLimitRing(fraction = limit.fraction, icon = categoryIcon(limit.colorIndex))
        TText(
            text = limit.name,
            style = TallyTheme.typography.row,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(top = 8.dp),
        )
        TText(text = limit.note, style = TallyTheme.typography.support, color = limit.noteColor(), textAlign = TextAlign.Center)
    }
}

@Composable
private fun LimitUi.noteColor(): Color = if (over) TallyTheme.colors.bad else TallyTheme.colors.mid
