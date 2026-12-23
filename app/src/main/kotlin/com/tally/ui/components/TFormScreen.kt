package com.tally.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import com.tally.ui.theme.TallyTheme

/** A window lower than this cannot hold a form and the keypad one above the other. */
private const val LOW_WINDOW_DP = 600

/**
 * A full-screen form: a title, lines that scroll, and below them the keypad and Save.
 * On a phone on its side, those two move to the right, because they would cover the form.
 *
 * @param loading true shows only the title.
 * @param keypad null while it is closed.
 * @param onSave null when there is nothing to save.
 */
@Composable
fun TFormScreen(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    keypad: (@Composable () -> Unit)? = null,
    onSave: (() -> Unit)? = null,
    canSave: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = TallyTheme.spacing
    val window = LocalConfiguration.current
    val sideBySide = window.orientation == Configuration.ORIENTATION_LANDSCAPE && window.screenHeightDp < LOW_WINDOW_DP
    val hasMore = !loading && (keypad != null || onSave != null)
    val gaps = Arrangement.spacedBy(spacing.block)
    val whole =
        modifier
            .fillMaxSize()
            .background(TallyTheme.colors.ground)
            .navigationBarsPadding()
            .displayCutoutPadding()
            .imePadding()
            .padding(spacing.screen)

    @Composable
    fun ColumnScope.Lines() {
        TScreenTitle(title = title) { TIconButton(icon = TIcons.Close, contentDescription = "Close", onClick = onClose) }
        Column(
            modifier = Modifier.weight(1f).clip(TallyTheme.shapes.card).verticalScroll(rememberScrollState()),
            verticalArrangement = gaps,
        ) { if (!loading) content() }
    }

    @Composable
    fun KeypadAndSave() {
        keypad?.invoke()
        if (onSave != null) TButton(text = "Save", onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth())
    }

    if (sideBySide) {
        Row(modifier = whole, horizontalArrangement = gaps) {
            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = gaps) { Lines() }
            if (hasMore) {
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = gaps) { KeypadAndSave() }
            }
        }
    } else {
        Column(modifier = whole, verticalArrangement = gaps) {
            Lines()
            if (hasMore) KeypadAndSave()
        }
    }
}
