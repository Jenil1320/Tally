package com.tally.ui.screens.settings

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.time.Clock
import com.tally.data.backup.BackupDocuments
import com.tally.data.backup.DataBackup
import com.tally.data.backup.ImportResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.io.IOException
import javax.inject.Inject

/** [message] is the result of the last export or import, null before the first. */
data class BackupUiState(
    val busy: Boolean = false,
    val message: String? = null,
)

/** Backs the export and import buttons in Settings. */
@HiltViewModel
class BackupViewModel
    @Inject
    constructor(
        private val dataBackup: DataBackup,
        private val documents: BackupDocuments,
        private val clock: Clock,
    ) : ViewModel() {
        private val state = MutableStateFlow(BackupUiState())
        val uiState: StateFlow<BackupUiState> = state.asStateFlow()

        /** The name the file picker offers, e.g. `spendwise-2026-12-22.json`. */
        fun suggestedFileName(): String = "spendwise-${clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date}.json"

        fun exportTo(uri: String) =
            run {
                val export = dataBackup.export()
                if (documents.write(uri, export.json)) {
                    "Saved ${payments(export.payments)}."
                } else {
                    "The file could not be saved. Try a different folder."
                }
            }

        fun importFrom(uri: String) =
            run {
                when (val result = documents.read(uri)?.let { dataBackup.import(it) }) {
                    null -> "The file could not be read. Nothing changed."
                    ImportResult.InvalidFile -> "This is not a complete Spendwise export. Nothing changed."
                    ImportResult.FileTooNew -> "This file is from a newer Spendwise. Update the app first. Nothing changed."
                    is ImportResult.Done -> describe(result)
                }
            }

        private fun run(action: suspend () -> String) {
            if (state.value.busy) return
            state.value = BackupUiState(busy = true)
            viewModelScope.launch {
                val message =
                    try {
                        action()
                    } catch (_: SQLException) {
                        INTERRUPTED
                    } catch (_: IOException) {
                        INTERRUPTED
                    }
                state.value = BackupUiState(message = message)
            }
        }

        private fun describe(result: ImportResult.Done): String =
            buildList {
                add("Added ${payments(result.added)}.")
                if (result.alreadyHere > 0) add("${result.alreadyHere} already in the app.")
                if (result.keptDeleted > 0) add("${result.keptDeleted} deleted earlier, not added again.")
            }.joinToString(" ")

        private fun payments(count: Int): String = if (count == 1) "1 payment" else "$count payments"

        private companion object {
            const val INTERRUPTED = "That did not finish. The payments in the app are safe. Try again."
        }
    }
