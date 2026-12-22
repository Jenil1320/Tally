package com.tally.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.TallyMotion
import com.tally.ui.theme.TallyTheme

/** A setting that is on or off. The whole row is the switch, so it is easy to hit. */
@Composable
fun TSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    TRow(
        title = title,
        modifier = modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    ) { Switch(checked = checked) }
}

@Composable
private fun Switch(checked: Boolean) {
    val colors = TallyTheme.colors
    val track by animateColorAsState(if (checked) colors.gauge else colors.line, TallyMotion.standard(), label = "track")
    val thumb by animateColorAsState(if (checked) colors.card else colors.mid, TallyMotion.standard(), label = "thumb")
    val position by animateDpAsState(if (checked) 24.dp else 4.dp, TallyMotion.standard(), label = "position")
    Box(
        modifier = Modifier.size(width = 52.dp, height = 32.dp).clip(CircleShape).background(track),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(modifier = Modifier.offset(x = position).size(24.dp).clip(CircleShape).background(thumb))
    }
}
