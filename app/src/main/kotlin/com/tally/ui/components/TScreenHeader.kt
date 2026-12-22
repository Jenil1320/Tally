package com.tally.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme

/** The top of a screen: a [title], with room for icon buttons on each side of it. */
@Composable
fun TScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = TallyTheme.spacing.minTouchTarget)
                // Icon buttons have a 10 dp margin inside, so they sit closer to the edge.
                .padding(start = if (leading == null) TallyTheme.spacing.screenPadding else 10.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        TText(
            text = title,
            style = TallyTheme.typography.headline,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing()
    }
}

/** The quiet title of a group of rows, with room for a total or a [TTextAction] on the right. */
@Composable
fun TSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = TallyTheme.spacing.screenPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TText(
            text = title,
            style = TallyTheme.typography.label,
            color = TallyTheme.colors.textMid,
            modifier = Modifier.weight(1f).padding(vertical = 4.dp).semantics { heading() },
        )
        trailing()
    }
}

/** A word that acts: "See all". It keeps a 44 dp tall hit area. */
@Composable
fun TTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TText(
        text = text,
        style = TallyTheme.typography.label,
        color = TallyTheme.colors.textMid,
        modifier =
            modifier
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = TallyTheme.spacing.minTouchTarget)
                .padding(start = 12.dp)
                .padding(vertical = 12.dp),
    )
}
