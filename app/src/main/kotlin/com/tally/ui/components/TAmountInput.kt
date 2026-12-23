package com.tally.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tally.core.money.MoneyFormat
import com.tally.core.money.Pence
import com.tally.ui.model.AmountPart
import com.tally.ui.theme.TallyTheme

/**
 * An amount that the user types in two halves. A tap on "£12" or on ".50" chooses that
 * half, and a tint behind it shows where the keypad types. Everything right of the
 * point belongs to the pence, so that half is easy to hit.
 *
 * @param active the half that the keypad types into, or null while the keypad is closed.
 */
@Composable
fun TAmountInput(
    amount: Pence,
    active: AmountPart?,
    onSelect: (AmountPart) -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = MoneyFormat.format(amount)
    val point = text.indexOf('.')
    val colors = TallyTheme.colors
    BoxWithConstraints(modifier = modifier) {
        val style = fittedStyle(text, TallyTheme.typography.amountLarge, constraints.maxWidth)

        @Composable
        fun Half(
            part: AmountPart,
            shown: String,
            spoken: String,
            color: Color,
            halfModifier: Modifier = Modifier,
        ) {
            Box(
                modifier =
                    halfModifier
                        .heightIn(min = 48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            // The tint answers the tap.
                            indication = null,
                            role = Role.Button,
                            onClickLabel = "Change the ${part.name.lowercase()}",
                            onClick = { onSelect(part) },
                        ).semantics {
                            selected = part == active
                            contentDescription = spoken
                        },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = shown,
                    style = style,
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                    modifier = if (part == active) Modifier.tintBehind(colors.tint, part) else Modifier,
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Half(AmountPart.Pounds, text.take(point), "${text.take(point)}, pounds", colors.ink)
            Half(
                part = AmountPart.Pence,
                shown = text.drop(point),
                spoken = "${text.drop(point + 1)} pence",
                // Pence that nobody typed step back, so the pounds read first.
                color = if (amount.value % 100 == 0L && active == AmountPart.Pounds) colors.mid else colors.ink,
                halfModifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Reaches a little past the outer edge of the text, so the text itself does not move when
 * the tint comes and goes. It stops at the point, so it never touches the other half.
 */
private fun Modifier.tintBehind(
    color: Color,
    part: AmountPart,
): Modifier =
    drawBehind {
        val reach = 4.dp.toPx()
        val start = if (part == AmountPart.Pounds) reach else 0f
        drawRoundRect(
            color = color,
            topLeft = Offset(-start, 0f),
            size = Size(size.width + reach, size.height),
            cornerRadius = CornerRadius(8.dp.toPx()),
        )
    }
