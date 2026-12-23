package com.tally.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyMotion
import com.tally.ui.theme.TallyTheme

/** One question with a few short answers, in a row. The chosen one is filled. */
@Composable
fun TChoiceBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(TallyTheme.shapes.choice)
                .background(TallyTheme.colors.line)
                .selectableGroup()
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            Option(text = option, selected = index == selectedIndex, onClick = { onSelect(index) })
        }
    }
}

@Composable
private fun RowScope.Option(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = TallyTheme.colors
    val background by animateColorAsState(
        targetValue = if (selected) colors.gauge else colors.line,
        animationSpec = TallyMotion.standard(),
        label = "choice",
    )
    Box(
        modifier =
            Modifier
                .weight(1f)
                .clip(TallyTheme.shapes.choiceOption)
                .background(background)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = TallyTheme.spacing.minTouchTarget),
        contentAlignment = Alignment.Center,
    ) {
        CapFontScale(max = 1.6f) {
            TText(
                text = text,
                style = TallyTheme.typography.row,
                color = if (selected) colors.onGauge else colors.mid,
                maxLines = 1,
            )
        }
    }
}
