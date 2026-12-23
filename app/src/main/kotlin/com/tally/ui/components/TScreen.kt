package com.tally.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme

/**
 * The frame of a screen that scrolls: the ground, the side margins and the space
 * between blocks. Give it a [TScreenTitle] first.
 */
@Composable
fun TScreen(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(TallyTheme.colors.ground)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(TallyTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.block),
        content = content,
    )
}

/** The top of a screen: a [title], with room for a button on each side of it. */
@Composable
fun TScreenTitle(
    title: String,
    modifier: Modifier = Modifier,
    centred: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = TallyTheme.spacing.minTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap),
    ) {
        leading?.invoke()
        TText(
            text = title,
            style = TallyTheme.typography.title,
            textAlign = if (centred) TextAlign.Center else null,
            modifier =
                Modifier
                    .weight(1f)
                    .padding(start = if (leading == null) TallyTheme.spacing.inner else 0.dp)
                    .semantics { heading() },
        )
        trailing()
    }
}
