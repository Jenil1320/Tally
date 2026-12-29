package com.tally.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.ui.components.TButton
import com.tally.ui.components.TButtonKind
import com.tally.ui.components.TCard
import com.tally.ui.components.TRow
import com.tally.ui.components.TSheet
import com.tally.ui.components.TText
import com.tally.ui.components.TTextField
import com.tally.ui.theme.TallyTheme

private const val FILE_NAME = "spendwise-backup.json"

/** What the automatic backup sheet can ask for, so [AutoBackupContent] can be drawn without a ViewModel. */
internal data class AutoBackupActions(
    val onPasswordChange: (String) -> Unit = {},
    val onChoosePlace: () -> Unit = {},
    val onBackUpNow: () -> Unit = {},
    val onTurnOff: () -> Unit = {},
)

/** Turns the daily backup on or off. The user picks the file once, in the system file picker. */
@Composable
internal fun AutoBackupSheet(
    onDismiss: () -> Unit,
    viewModel: AutoBackupViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val placeLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.turnOn(uri.toString())
        }
    TSheet(title = "Automatic backup", onDismiss = onDismiss) {
        AutoBackupContent(
            state = state,
            actions =
                AutoBackupActions(
                    onPasswordChange = viewModel::onPasswordChange,
                    onChoosePlace = { placeLauncher.launch(FILE_NAME) },
                    onBackUpNow = viewModel::backUpNow,
                    onTurnOff = viewModel::turnOff,
                ),
        )
    }
}

@Composable
internal fun AutoBackupContent(
    state: AutoBackupUiState,
    actions: AutoBackupActions,
) {
    if (!state.loaded) return
    val spacing = TallyTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.block)) {
        TText(
            text =
                if (state.lastBackup == null) {
                    "Each night, the app saves an encrypted copy to a place that you choose, such as Google Drive. " +
                        "Write the password down. Without it, nobody can open the backup, and it cannot be reset."
                } else {
                    "The app saves an encrypted copy each night. To restore it, use Import with the backup password."
                },
            color = TallyTheme.colors.mid,
            modifier = Modifier.padding(horizontal = spacing.inner),
        )
        if (state.lastBackup == null) {
            PasswordField(
                password = state.password,
                onChange = actions.onPasswordChange,
                placeholder = "Password, ${AutoBackupUiState.MIN_PASSWORD} characters or more",
            )
        } else {
            TCard {
                TRow(title = "Last backup", note = if (state.late) "Not working since then" else null) {
                    TText(text = state.lastBackup, style = TallyTheme.typography.row)
                }
            }
        }
        state.message?.let { message ->
            TText(
                text = message,
                style = TallyTheme.typography.row,
                modifier = Modifier.padding(horizontal = spacing.inner).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (state.lastBackup == null) {
            TButton(
                text = if (state.busy) "Saving" else "Choose where to save",
                onClick = actions.onChoosePlace,
                enabled = state.canTurnOn,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.gap)) {
                TButton(
                    text = if (state.busy) "Saving" else "Back up now",
                    onClick = actions.onBackUpNow,
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f),
                )
                TButton(
                    text = "Turn off",
                    onClick = actions.onTurnOff,
                    kind = TButtonKind.Soft,
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Shows what is typed, because a hidden typing error would lock the backup for good. */
@Composable
internal fun PasswordField(
    password: String,
    onChange: (String) -> Unit,
    placeholder: String,
) {
    TCard {
        TTextField(
            value = password,
            onValueChange = onChange,
            label = "Backup password",
            placeholder = placeholder,
            modifier = Modifier.fillMaxWidth().padding(horizontal = TallyTheme.spacing.inner),
            // The keyboard does not learn or suggest words from a password.
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        )
    }
}
