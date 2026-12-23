package com.tally.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextAlign
import com.tally.ui.theme.TallyTheme

/** One fact on a form. With no [value], [prompt] offers to give one. */
@Composable
fun TDetailLine(
    label: String,
    value: String?,
    onClick: (() -> Unit)?,
    prompt: String = "Add",
) {
    val colors = TallyTheme.colors
    TRow(
        title = label,
        titleColor = colors.mid,
        // Null keeps the chevron's space, so every value ends on the same line.
        chevron = if (onClick != null) true else null,
        onClick = onClick,
        onClickLabel = "Change",
    ) {
        TText(
            text = value ?: prompt,
            style = TallyTheme.typography.row,
            color = if (value != null) colors.ink else colors.onTint,
            textAlign = TextAlign.End,
            maxLines = 2,
        )
    }
}

/** A fact that the user types, so the line is a field. A tap anywhere on it starts typing. */
@Composable
fun TTypeLine(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    fieldModifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(interactionSource = null, indication = null) { focus.requestFocus() }
                .heightIn(min = TallyTheme.spacing.rowHeight)
                .padding(horizontal = TallyTheme.spacing.inner),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap),
    ) {
        TText(text = label, style = TallyTheme.typography.row, color = TallyTheme.colors.mid)
        TTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            placeholder = placeholder,
            alignEnd = true,
            modifier = fieldModifier.weight(1f).focusRequester(focus),
        )
        TChevron()
    }
}
