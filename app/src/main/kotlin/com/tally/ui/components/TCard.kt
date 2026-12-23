package com.tally.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tally.core.money.Pence
import com.tally.ui.theme.TallyTheme

/** The surface that holds rows. It has the small space above the first row and below the last. */
@Composable
fun TCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(TallyTheme.shapes.card)
                .background(TallyTheme.colors.card)
                .padding(vertical = 6.dp),
        content = content,
    )
}

/** A title with its card below it. [trailing] holds a total or a [TTextAction]. */
@Composable
fun TGroup(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        TGroupTitle(title = title, trailing = trailing)
        TCard(content = content)
    }
}

/** The title row of a [TGroup], for a group whose content is not a card. */
@Composable
fun TGroupTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = TallyTheme.spacing.minTouchTarget)
                .padding(horizontal = TallyTheme.spacing.inner),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap),
    ) {
        TText(
            text = title,
            style = TallyTheme.typography.group,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing()
    }
}

/** A word that acts, on the right of a group title: "See all". It keeps a 44 dp hit area. */
@Composable
fun TTextAction(
    text: String,
    onClick: () -> Unit,
    onClickLabel: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                .sizeIn(minWidth = TallyTheme.spacing.minTouchTarget, minHeight = TallyTheme.spacing.minTouchTarget),
        contentAlignment = Alignment.CenterEnd,
    ) {
        TText(text = text, style = TallyTheme.typography.row, color = TallyTheme.colors.onTint, maxLines = 1)
    }
}

/** The main figure of a screen: the amount first, then what it is, and one sentence about it. */
@Composable
fun THero(
    label: String,
    amount: Pence,
    sentence: String?,
    modifier: Modifier = Modifier,
) {
    val colors = TallyTheme.colors
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(TallyTheme.shapes.card)
                .background(colors.brand)
                .padding(horizontal = TallyTheme.spacing.inner, vertical = 20.dp)
                .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TNum(amount = amount, size = TNumSize.Large, color = colors.onBrand, animate = true)
        TText(text = label, style = TallyTheme.typography.row, color = colors.onBrand)
        if (sentence != null) TText(text = sentence, color = colors.onBrand)
    }
}
