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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tally.ui.model.AmountKey
import com.tally.ui.theme.TallyTheme

/**
 * The amount keypad. It types the pounds, and "." moves to the pence (see
 * [com.tally.ui.model.AmountTyping]). The last key deletes a digit. The caller owns the value.
 */
@Composable
fun TKeypad(
    onKey: (AmountKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KEY_GAP)) {
        for (row in listOf(1..3, 4..6, 7..9)) {
            Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
                row.forEach { digit -> Key(onClick = { onKey(AmountKey.Digit(digit)) }) { KeyText(digit.toString()) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
            Key(onClick = { onKey(AmountKey.Point) }, spoken = "Pence") { KeyText(".") }
            Key(onClick = { onKey(AmountKey.Digit(0)) }) { KeyText("0") }
            Key(onClick = { onKey(AmountKey.Backspace) }) {
                TIcon(icon = TIcons.Backspace, tint = TallyTheme.colors.ink, size = 24.dp, contentDescription = "Delete the last digit")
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
    spoken: String? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .weight(1f)
                .height(60.dp)
                .clip(TallyTheme.shapes.button)
                .background(TallyTheme.colors.card)
                .clickable(role = Role.Button, onClick = onClick)
                .then(if (spoken == null) Modifier else Modifier.semantics { contentDescription = spoken }),
        contentAlignment = Alignment.Center,
    ) { content() }
}
