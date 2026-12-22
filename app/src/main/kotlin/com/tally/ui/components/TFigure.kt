package com.tally.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tally.core.money.Pence
import com.tally.ui.theme.TallyTheme

/** The one main number of a screen, and the one sentence that explains it. */
@Composable
fun TFigure(
    amount: Pence,
    sentence: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = TallyTheme.spacing.screenPadding)) {
        TNum(amount = amount, size = TNumSize.Hero, animate = true)
        TText(text = sentence, color = TallyTheme.colors.textMid, modifier = Modifier.padding(top = 12.dp))
    }
}
