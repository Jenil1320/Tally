package com.tally.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyTheme
import kotlinx.coroutines.launch

/**
 * A sheet for one small choice or value, over the screen that asked. [content] gets
 * a `close` function that slides the sheet away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    fun close() {
        scope.launch { state.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = TallyTheme.colors.ground,
        contentColor = TallyTheme.colors.ink,
    ) { TSheetBody(title = title) { content(::close) } }
}

/** What a [TSheet] shows, apart from the sheet itself, so a screenshot test can draw it. */
@Composable
internal fun TSheetBody(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TallyTheme.spacing.screen)
                .padding(bottom = TallyTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.block),
    ) {
        TScreenTitle(title = title)
        content()
    }
}

/** One option in a sheet's list. The chosen one has a tick. */
@Composable
fun TPick(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tile: (@Composable () -> Unit)? = null,
) {
    TRow(
        title = text,
        tile = tile,
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        if (selected) {
            Icon(imageVector = TIcons.Check, contentDescription = null, tint = TallyTheme.colors.onTint, modifier = Modifier.size(20.dp))
        }
    }
}
