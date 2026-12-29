package com.tally.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.ui.components.TButton
import com.tally.ui.components.TButtonKind
import com.tally.ui.components.TSheet
import com.tally.ui.components.TText
import com.tally.ui.theme.TallyTheme

/** Some file apps give a saved `.json` file one of the other two types. */
private val importTypes = arrayOf("application/json", "application/octet-stream", "text/plain")

/** Export and import, through the system file picker, so no storage permission is needed. */
@Composable
internal fun BackupSheet(
    onDismiss: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.exportTo(uri.toString())
        }
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.importFrom(uri.toString())
        }
    TSheet(title = "Export or import data", onDismiss = onDismiss) {
        BackupContent(
            state = state,
            onExport = { exportLauncher.launch(viewModel.suggestedFileName()) },
            onImport = { importLauncher.launch(importTypes) },
            onUnlock = viewModel::unlock,
        )
    }
}

@Composable
internal fun BackupContent(
    state: BackupUiState,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onUnlock: (String) -> Unit = {},
) {
    val spacing = TallyTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.block)) {
        TText(
            text =
                "Export saves payments, categories, limits and recurring payments to one file. " +
                    "Import adds them back and never deletes anything. " +
                    "Anyone with an export can read it. An automatic backup needs its password.",
            color = TallyTheme.colors.mid,
            modifier = Modifier.padding(horizontal = spacing.inner),
        )
        state.message?.let { message ->
            TText(
                text = message,
                style = TallyTheme.typography.row,
                modifier = Modifier.padding(horizontal = spacing.inner).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (state.locked != null) {
            var password by remember { mutableStateOf("") }
            PasswordField(password = password, onChange = { password = it }, placeholder = "Backup password")
            TButton(
                text = "Open backup",
                onClick = { onUnlock(password) },
                enabled = !state.busy && password.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.gap)) {
            TButton(text = "Export", onClick = onExport, enabled = !state.busy, modifier = Modifier.weight(1f))
            TButton(
                text = "Import",
                onClick = onImport,
                kind = TButtonKind.Soft,
                enabled = !state.busy,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
