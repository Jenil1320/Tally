package com.tally.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme

private val CHEVRON = 20.dp

/**
 * The one row shape in the app, for use inside a [TCard]: an optional [tile], a
 * [title] with up to two short lines under it, and a [value] on the right. A
 * [value] that has no room beside the title moves below it, so large text never
 * cuts a word.
 *
 * @param chevron true, for a row that opens something. Null leaves its space empty,
 *   so the value still lines up with the rows around it.
 */
@Composable
fun TRow(
    title: String,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = TallyTheme.typography.row,
    titleColor: Color = TallyTheme.colors.ink,
    note: String? = null,
    noteColor: Color = TallyTheme.colors.mid,
    secondNote: String? = null,
    tile: (@Composable () -> Unit)? = null,
    chevron: Boolean? = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    value: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                    } else {
                        Modifier.semantics(mergeDescendants = true) {}
                    },
                )
                .heightIn(min = TallyTheme.spacing.rowHeight)
                .padding(horizontal = TallyTheme.spacing.inner, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap),
    ) {
        tile?.invoke()
        SideBySideOrStacked(
            modifier = Modifier.weight(1f),
            first = {
                Column {
                    TText(text = title, style = titleStyle, color = titleColor, maxLines = 2)
                    if (note != null) TText(text = note, style = TallyTheme.typography.support, color = noteColor)
                    if (secondNote != null) {
                        TText(text = secondNote, style = TallyTheme.typography.support, color = TallyTheme.colors.mid)
                    }
                }
            },
            second = { if (value != null) Box { value() } },
        )
        when (chevron) {
            true -> TChevron()
            null -> Spacer(modifier = Modifier.width(CHEVRON))
            false -> Unit
        }
    }
}

/** The sign that a row opens something. */
@Composable
fun TChevron(modifier: Modifier = Modifier) {
    Icon(
        imageVector = TIcons.Forward,
        contentDescription = null,
        tint = TallyTheme.colors.mid,
        modifier = modifier.size(CHEVRON),
    )
}

/**
 * Puts [second] at the end of the line with [first]. If the longest word of [first]
 * does not fit in the space that is left, [second] goes below it instead.
 */
@Composable
private fun SideBySideOrStacked(
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = TallyTheme.spacing.gap
    Layout(contents = listOf(first, second), modifier = modifier) { (firsts, seconds), constraints ->
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        val end = seconds.firstOrNull()?.measure(loose)
        val room = if (end == null) width else width - end.width - gap.roundToPx()
        val stacked = end != null && firsts.first().minIntrinsicWidth(Constraints.Infinity) > room
        val start = firsts.first().measure(if (stacked) loose else Constraints(maxWidth = room))
        val height =
            when {
                end == null -> start.height
                stacked -> start.height + end.height
                else -> maxOf(start.height, end.height)
            }
        layout(width, height) {
            if (end == null || stacked) {
                start.place(0, 0)
                end?.place(0, start.height)
            } else {
                start.place(0, (height - start.height) / 2)
                end.place(width - end.width, (height - end.height) / 2)
            }
        }
    }
}
