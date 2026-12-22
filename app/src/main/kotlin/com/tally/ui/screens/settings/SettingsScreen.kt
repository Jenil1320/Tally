package com.tally.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TRow
import com.tally.ui.components.TScreenHeader
import com.tally.ui.components.TSectionHeader
import com.tally.ui.components.TTextField
import com.tally.ui.theme.TallyTheme

/** What the Settings screen can ask for, so [SettingsContent] can be drawn without a ViewModel. */
internal data class SettingsActions(
    val onBack: () -> Unit = {},
    val onReminderToggle: (Boolean) -> Unit = {},
    val onCaptureToggle: (Boolean) -> Unit = {},
    val onOpenAccessSettings: () -> Unit = {},
    val onLimitChange: (String, String) -> Unit = { _, _ -> },
)

/** Settings: the two switches and the monthly limits. Opens from Home and goes back there. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val accessGranted = rememberNotificationAccess()

    // On Android 13+ the reminder needs POST_NOTIFICATIONS; ask only when the
    // user turns the reminder on (contextual permission per the constitution).
    val reminderPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.setReminderEnabled(true)
        }

    fun onReminderToggle(enabled: Boolean) {
        if (!enabled) {
            viewModel.setReminderEnabled(false)
            return
        }
        val needsPermission =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            reminderPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setReminderEnabled(true)
        }
    }

    // Capture also posts confirmation notifications, so ensure POST_NOTIFICATIONS
    // first; once that resolves, send the user to grant the separate, essential
    // "Notification access" (which lets Tally read Google Pay's notifications).
    val capturePermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (!accessGranted) openNotificationAccessSettings(context)
        }

    fun onCaptureToggle(enabled: Boolean) {
        viewModel.setCaptureEnabled(enabled)
        if (!enabled) return
        val needsPost =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        when {
            needsPost -> capturePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            !accessGranted -> openNotificationAccessSettings(context)
        }
    }

    SettingsContent(
        state = state,
        accessGranted = accessGranted,
        actions =
            SettingsActions(
                onBack = onBack,
                onReminderToggle = ::onReminderToggle,
                onCaptureToggle = ::onCaptureToggle,
                onOpenAccessSettings = { openNotificationAccessSettings(context) },
                onLimitChange = viewModel::setCategoryLimit,
            ),
        modifier = modifier,
    )
}

@Composable
internal fun SettingsContent(
    state: SettingsUiState,
    accessGranted: Boolean,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    val colors = TallyTheme.colors
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.bg0)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(vertical = TallyTheme.spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.group),
    ) {
        TScreenHeader(
            title = "Settings",
            leading = { TIconButton(icon = TIcons.Back, contentDescription = "Back", onClick = actions.onBack) },
        )
        Column {
            val blocked = state.captureEnabled && !accessGranted
            SwitchRow(
                title = "Record Google Pay payments",
                subtitle = if (blocked) "Needs notification access. Tap to allow it." else "Adds each payment straight away",
                subtitleColor = if (blocked) colors.warning else colors.textLo,
                checked = state.captureEnabled,
                onCheckedChange = actions.onCaptureToggle,
                onClick = if (blocked) actions.onOpenAccessSettings else null,
            )
            SwitchRow(
                title = "Daily reminder",
                subtitle = "Every day at ${state.reminderTime}",
                checked = state.reminderEnabled,
                onCheckedChange = actions.onReminderToggle,
            )
        }
        if (state.limitRows.isNotEmpty()) {
            Column {
                TSectionHeader(title = "Monthly limits")
                state.limitRows.forEach { row -> LimitRow(row = row, onLimitChange = actions.onLimitChange) }
            }
        }
    }
}

/**
 * One category's limit field. The typed text is held here and is not replaced by
 * the saved value, so "2" does not turn into "2.00" while the user types "250".
 * It commits on every valid edit (blank clears).
 */
@Composable
private fun LimitRow(
    row: CategoryLimitRow,
    onLimitChange: (String, String) -> Unit,
) {
    var text by remember(row.categoryId) { mutableStateOf(row.limitText) }
    TRow(title = row.name, dot = TallyTheme.colors.category(row.colorIndex)) {
        TTextField(
            value = text,
            onValueChange = {
                text = it
                onLimitChange(row.categoryId, it)
            },
            label = "${row.name} limit in pounds",
            placeholder = "No limit",
            style = TallyTheme.typography.numericMedium,
            alignEnd = true,
            keyboardType = KeyboardType.Decimal,
            visualTransformation = PoundPrefix,
            modifier = Modifier.width(120.dp),
        )
    }
}

/** Shows "£" before what the user typed, without storing it. */
private object PoundPrefix : VisualTransformation {
    private val afterSymbol =
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset + 1

            override fun transformedToOriginal(offset: Int) = (offset - 1).coerceAtLeast(0)
        }

    override fun filter(text: AnnotatedString): TransformedText =
        if (text.isEmpty()) TransformedText(text, OffsetMapping.Identity) else TransformedText(AnnotatedString("£") + text, afterSymbol)
}

/** A setting that is on or off. [onClick] is for a row that needs the user to do something first. */
@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitleColor: Color = TallyTheme.colors.textLo,
    onClick: (() -> Unit)? = null,
) {
    val colors = TallyTheme.colors
    TRow(title = title, subtitle = subtitle, subtitleColor = subtitleColor, onClick = onClick) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = title },
            // White, not green: green is only for the main action of a screen.
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = colors.bg0,
                    checkedTrackColor = colors.textHi,
                    uncheckedThumbColor = colors.textMid,
                    uncheckedTrackColor = colors.bg2,
                    uncheckedBorderColor = colors.bg2,
                ),
        )
    }
}
