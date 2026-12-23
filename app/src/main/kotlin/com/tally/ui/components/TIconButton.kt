package com.tally.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import com.tally.ui.theme.TallyTheme

/** A round 44 dp button with an icon. [contentDescription] says what it does, because there is no label. */
@Composable
fun TIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = TallyTheme.colors
    Box(
        modifier =
            modifier
                .alpha(if (enabled) 1f else 0.4f)
                .size(TallyTheme.spacing.minTouchTarget)
                .clip(CircleShape)
                .background(colors.card)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        TIcon(icon = icon, tint = colors.ink, contentDescription = contentDescription)
    }
}

/** Opens Settings. It is in the same corner of every tab. */
@Composable
fun TSettingsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TIconButton(icon = TIcons.Settings, contentDescription = "Settings", onClick = onClick, modifier = modifier)
}
