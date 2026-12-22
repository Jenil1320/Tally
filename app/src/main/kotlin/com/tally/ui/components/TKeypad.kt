package com.tally.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme

/**
 * The amount keypad. Digits fill in from the right as pence (tap 4, 8, 5 →
 * £4.85), so there is no decimal key and no invalid intermediate state. `00` is
 * a convenience for round amounts; the arrow deletes the last digit.
 *
 * Callbacks are intentionally low-level (the ViewModel owns the running pence
 * value) so the keypad stays a dumb, testable component. Keys are large figures
 * with no box around them.
 */
@Composable
fun TKeypad(
    onDigit: (Int) -> Unit,
    onDoubleZero: () -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.xs),
    ) {
        for (row in listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))) {
            Row(horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.xs)) {
                row.forEach { digit ->
                    Key(label = digit.toString(), onClick = { onDigit(digit) })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.xs)) {
            Key(label = "00", onClick = onDoubleZero)
            Key(label = "0", onClick = { onDigit(0) })
            Key(label = null, contentDescription = "Delete last digit", onClick = onBackspace) {
                Icon(
                    imageVector = TIcons.Backspace,
                    contentDescription = null,
                    tint = TallyTheme.colors.textHi,
                )
            }
        }
    }
}

@Composable
private fun RowScope.Key(
    label: String?,
    onClick: () -> Unit,
    contentDescription: String? = label,
    content: @Composable () -> Unit = {
        if (label != null) {
            TText(text = label, style = TallyTheme.typography.numericKey)
        }
    },
) {
    val shape = TallyTheme.shapes.row
    Box(
        modifier =
            Modifier
                .weight(1f)
                .height(58.dp)
                .clip(shape)
                .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
