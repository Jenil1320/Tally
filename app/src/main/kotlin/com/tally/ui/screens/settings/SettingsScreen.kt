package com.tally.ui.screens.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.core.money.Pence
import com.tally.data.backup.AutoBackupStatus
import com.tally.ui.components.TAmountInput
import com.tally.ui.components.TButton
import com.tally.ui.components.TButtonKind
import com.tally.ui.components.TCard
import com.tally.ui.components.TCategoryTile
import com.tally.ui.components.TGroup
import com.tally.ui.components.TIconButton
import com.tally.ui.components.TIcons
import com.tally.ui.components.TKeypad
import com.tally.ui.components.TPick
import com.tally.ui.components.TRow
import com.tally.ui.components.TScreen
import com.tally.ui.components.TScreenTitle
import com.tally.ui.components.TSheet
import com.tally.ui.components.TSwitchRow
import com.tally.ui.components.TText
import com.tally.ui.model.AmountKey
import com.tally.ui.model.AmountTyping
import com.tally.ui.model.inWords
import com.tally.ui.model.label
import com.tally.ui.theme.TallyTheme
import com.tally.ui.theme.ThemeChoice
import kotlinx.coroutines.launch

/** What the Settings screen can ask for, so [SettingsContent] can be drawn without a ViewModel. */
internal data class SettingsActions(
    val onBack: () -> Unit = {},
    val onReminderToggle: (Boolean) -> Unit = {},
    val onCaptureToggle: (Boolean) -> Unit = {},
    val onLimitChange: (String, Pence?) -> Unit = { _, _ -> },
    val onThemeChange: (ThemeChoice) -> Unit = {},
)

/** Settings: the two switches, the monthly limits, the theme, the automatic backup, and export or import. Opens from Home and goes back there. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val accessGranted = rememberNotificationAccess()

    // The reminder is a notification, so ask for the permission when the user turns it on.
    val reminderPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.setReminderEnabled(true)
        }

    fun onReminderToggle(enabled: Boolean) {
        if (enabled && needsPostPermission(context)) {
            reminderPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setReminderEnabled(enabled)
        }
    }
    SettingsContent(
        state = state,
        accessGranted = accessGranted,
        actions =
            SettingsActions(
                onBack = onBack,
                onReminderToggle = ::onReminderToggle,
                onCaptureToggle = rememberRecordingSwitch(accessGranted, viewModel::setCaptureEnabled),
                onLimitChange = viewModel::setCategoryLimit,
                onThemeChange = viewModel::setTheme,
            ),
        modifier = modifier,
        backupSheet = { onDismiss -> BackupSheet(onDismiss = onDismiss) },
        autoBackupSheet = { onDismiss -> AutoBackupSheet(onDismiss = onDismiss) },
    )
}

@Composable
internal fun SettingsContent(
    state: SettingsUiState,
    accessGranted: Boolean,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    backupSheet: @Composable (onDismiss: () -> Unit) -> Unit = {},
    autoBackupSheet: @Composable (onDismiss: () -> Unit) -> Unit = {},
) {
    var limitFor by rememberSaveable { mutableStateOf<String?>(null) }
    var choosingTheme by rememberSaveable { mutableStateOf(false) }
    var movingData by rememberSaveable { mutableStateOf(false) }
    var backingUp by rememberSaveable { mutableStateOf(false) }
    TScreen(modifier = modifier.navigationBarsPadding()) {
        TScreenTitle(
            title = "Settings",
            leading = { TIconButton(icon = TIcons.Back, contentDescription = "Back", onClick = actions.onBack) },
        )
        if (!state.loaded) return@TScreen
        TCard {
            TSwitchRow(
                title = "Record Google Pay payments",
                // Off without the phone's permission, because then nothing is recorded.
                checked = state.captureEnabled && accessGranted,
                onCheckedChange = actions.onCaptureToggle,
            )
            TSwitchRow(
                title = "Daily reminder at ${state.reminderTime}",
                checked = state.reminderEnabled,
                onCheckedChange = actions.onReminderToggle,
            )
        }
        TGroup(title = "Monthly limits") {
            state.limitRows.forEach { row ->
                TRow(
                    title = row.name,
                    tile = { TCategoryTile(row.colorIndex) },
                    chevron = true,
                    onClick = { limitFor = row.categoryId },
                    onClickLabel = "Change the limit",
                ) { SettingValue(text = row.limit?.inWords() ?: "None", set = row.limit != null) }
            }
        }
        TGroup(title = "App") {
            TRow(title = "Theme", chevron = true, onClick = { choosingTheme = true }, onClickLabel = "Change the theme") {
                SettingValue(text = state.theme.label, set = false)
            }
            TRow(title = "Automatic backup", chevron = true, onClick = { backingUp = true }) {
                SettingValue(text = state.autoBackup.label(), set = state.autoBackup is AutoBackupStatus.On)
            }
            TRow(title = "Export or import data", chevron = true, onClick = { movingData = true })
        }
    }
    state.limitRows.find { it.categoryId == limitFor }?.let { row ->
        TSheet(title = "${row.name} limit", onDismiss = { limitFor = null }) { close ->
            LimitEditor(limit = row.limit) {
                actions.onLimitChange(row.categoryId, it)
                close()
            }
        }
    }
    if (movingData) backupSheet { movingData = false }
    if (backingUp) autoBackupSheet { backingUp = false }
    if (choosingTheme) {
        TSheet(title = "Theme", onDismiss = { choosingTheme = false }) { close ->
            ThemeList(selected = state.theme) {
                actions.onThemeChange(it)
                close()
            }
        }
    }
}

private fun AutoBackupStatus.label(): String =
    when (this) {
        AutoBackupStatus.Off -> "Off"
        is AutoBackupStatus.On -> if (late) "Not working" else "On"
    }

@Composable
private fun SettingValue(
    text: String,
    set: Boolean,
) {
    val colors = TallyTheme.colors
    TText(text = text, style = TallyTheme.typography.row, color = if (set) colors.ink else colors.mid)
}

@Composable
internal fun ThemeList(
    selected: ThemeChoice,
    onPick: (ThemeChoice) -> Unit,
) {
    TCard {
        ThemeChoice.entries.forEach { choice ->
            TPick(text = choice.label, selected = choice == selected, onClick = { onPick(choice) })
        }
    }
}

/** Types one monthly limit on the keypad. Nothing is saved until the user says so. */
@Composable
internal fun ColumnScope.LimitEditor(
    limit: Pence?,
    onDone: (Pence?) -> Unit,
) {
    var pence by rememberSaveable { mutableLongStateOf(limit?.value ?: 0L) }
    var typing by remember { mutableStateOf(AmountTyping()) }

    fun press(key: AmountKey) {
        val (amount, position) = typing.press(key, pence)
        pence = amount
        typing = position
    }
    TCard {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = TallyTheme.spacing.inner, vertical = 10.dp)) {
            TAmountInput(amount = Pence(pence), active = typing.part, onSelect = { press(AmountKey.Select(it)) })
            TText(text = "Each month", color = TallyTheme.colors.mid)
        }
    }
    TKeypad(onKey = ::press)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.gap)) {
        if (limit != null) {
            TButton(text = "Remove", onClick = { onDone(null) }, kind = TButtonKind.Soft, modifier = Modifier.weight(1f))
        }
        TButton(text = "Save", onClick = { onDone(Pence(pence)) }, enabled = pence > 0, modifier = Modifier.weight(1f))
    }
}
