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
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tally.ui.components.TButton
import com.tally.ui.components.TCard
import com.tally.ui.components.TKicker
import com.tally.ui.components.TText
import com.tally.ui.theme.TallyTheme

/** Some file apps give a saved `.json` file one of the other two types. */
private val importTypes = arrayOf("application/json", "application/octet-stream", "text/plain")

/** Export and import, through the system file picker, so no storage permission is needed. */
@Composable
internal fun BackupSection(viewModel: BackupViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.exportTo(uri.toString())
        }
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.importFrom(uri.toString())
        }
    BackupContent(
        state = state,
        onExport = { exportLauncher.launch(viewModel.suggestedFileName()) },
        onImport = { importLauncher.launch(importTypes) },
    )
}

@Composable
internal fun BackupContent(
    state: BackupUiState,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    val colors = TallyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(TallyTheme.spacing.md)) {
        TKicker("Your data", modifier = Modifier.padding(top = TallyTheme.spacing.sm))
        TCard {
            TText(
                text =
                    "Export saves payments, categories and limits to one file. Import adds them back and never deletes anything. " +
                        "Anyone with the file can read it.",
                style = TallyTheme.typography.caption,
                color = colors.textLo,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = TallyTheme.spacing.md),
                horizontalArrangement = Arrangement.spacedBy(TallyTheme.spacing.md),
            ) {
                TButton(text = "Export", onClick = onExport, enabled = !state.busy, modifier = Modifier.weight(1f))
                TButton(text = "Import", onClick = onImport, enabled = !state.busy, modifier = Modifier.weight(1f))
            }
            state.message?.let { message ->
                TText(
                    text = message,
                    style = TallyTheme.typography.caption,
                    color = colors.textHi,
                    modifier =
                        Modifier
                            .padding(top = TallyTheme.spacing.md)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}
