package com.tally.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import com.tally.ui.theme.TallyTheme

/**
 * The text-input atom: a single line with no box, so it reads as part of the row
 * it sits in. The [placeholder] says what to type and [label] names the field for
 * TalkBack. Set [alignEnd] when the field is the value on the right of a row.
 */
@Composable
fun TTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    style: TextStyle = TallyTheme.typography.bodyStrong,
    alignEnd: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val colors = TallyTheme.colors
    val aligned = style.copy(textAlign = if (alignEnd) TextAlign.End else TextAlign.Start)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.semantics { contentDescription = label },
        singleLine = true,
        textStyle = aligned.copy(color = colors.textHi),
        cursorBrush = SolidColor(colors.textHi),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        decorationBox = { field ->
            Box(
                modifier = Modifier.heightIn(min = TallyTheme.spacing.minTouchTarget),
                contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    TText(text = placeholder, style = aligned, color = colors.textLo, maxLines = 1, modifier = Modifier.fillMaxWidth())
                }
                field()
            }
        },
    )
}
