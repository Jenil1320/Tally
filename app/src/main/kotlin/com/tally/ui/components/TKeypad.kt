package com.tally.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme

/**
 * The amount keypad. Digits fill in from the right as pence (tap 4, 8, 5 for
 * £4.85), so there is no decimal key and no invalid state in between. `00` is for
 * round amounts; the last key deletes a digit. The caller owns the value.
 */
@Composable
fun TKeypad(
    onDigit: (Int) -> Unit,
    onDoubleZero: () -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KEY_GAP)) {
        for (row in listOf(1..3, 4..6, 7..9)) {
            Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
                row.forEach { digit -> Key(onClick = { onDigit(digit) }) { KeyText(digit.toString()) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
            Key(onClick = onDoubleZero) { KeyText("00") }
            Key(onClick = { onDigit(0) }) { KeyText("0") }
            Key(onClick = onBackspace) {
                Icon(
                    imageVector = TIcons.Backspace,
                    contentDescription = "Delete the last digit",
                    tint = TallyTheme.colors.ink,
                )
            }
        }
    }
}

private val KEY_GAP = 8.dp

@Composable
private fun KeyText(text: String) {
    CapFontScale(max = 1.3f) { TText(text = text, style = TallyTheme.typography.amountKey) }
}

@Composable
private fun RowScope.Key(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .weight(1f)
                .height(60.dp)
                .clip(TallyTheme.shapes.button)
                .background(TallyTheme.colors.card)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}
