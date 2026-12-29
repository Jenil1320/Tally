package com.tally.ui.screens.settings

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.time.Clock
import com.tally.data.backup.BackupDocuments
import com.tally.data.backup.DataBackup
import com.tally.data.backup.ImportResult
import com.tally.data.backup.OpenResult
import com.tally.data.backup.isSealed
import com.tally.data.backup.openSealed
import com.tally.di.DefaultDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.io.IOException
import javax.inject.Inject

/**
 * @property message the result of the last export or import, null before the first.
 * @property locked the encrypted backup that the user picked, until its password opens it.
 */
data class BackupUiState(
    val busy: Boolean = false,
    val message: String? = null,
    val locked: String? = null,
)

/** Backs the export and import buttons in Settings. */
@HiltViewModel
class BackupViewModel
    @Inject
    constructor(
        private val dataBackup: DataBackup,
        private val documents: BackupDocuments,
        private val clock: Clock,
        @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val state = MutableStateFlow(BackupUiState())
        val uiState: StateFlow<BackupUiState> = state.asStateFlow()

        /** The name the file picker offers, e.g. `spendwise-2026-12-22.json`. */
        fun suggestedFileName(): String = "spendwise-${clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date}.json"

        fun exportTo(uri: String) =
            run {
                val export = dataBackup.export()
                if (documents.write(uri, export.json)) {
                    BackupUiState(message = "Saved ${payments(export.payments)}.")
                } else {
                    BackupUiState(message = "The file could not be saved. Try a different folder.")
                }
            }

        fun importFrom(uri: String) =
            run {
                val text = documents.read(uri)
                when {
                    text == null -> BackupUiState(message = "The file could not be read. Nothing changed.")
                    isSealed(text) -> BackupUiState(message = "Type the password of this backup.", locked = text)
                    else -> import(text)
                }
            }

        /** Opens the encrypted backup that was picked last, and imports it. */
        fun unlock(password: String) {
            val locked = state.value.locked ?: return
            run {
                when (val opened = withContext(dispatcher) { openSealed(locked, password) }) {
                    is OpenResult.Ok -> import(opened.json)
                    OpenResult.WrongPassword ->
                        BackupUiState(message = "That password does not open this backup. Try again.", locked = locked)
                    OpenResult.Invalid -> BackupUiState(message = INVALID)
                    OpenResult.TooNew -> BackupUiState(message = TOO_NEW)
                }
            }
        }

        private suspend fun import(json: String): BackupUiState =
            BackupUiState(
                message =
                    when (val result = dataBackup.import(json)) {
                        ImportResult.InvalidFile -> INVALID
                        ImportResult.FileTooNew -> TOO_NEW
                        is ImportResult.Done -> describe(result)
                    },
            )

        private fun run(action: suspend () -> BackupUiState) {
            if (state.value.busy) return
            state.value = BackupUiState(busy = true, locked = state.value.locked)
            viewModelScope.launch {
                state.value =
                    try {
                        action()
                    } catch (_: SQLException) {
                        BackupUiState(message = INTERRUPTED)
                    } catch (_: IOException) {
                        BackupUiState(message = INTERRUPTED)
                    }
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
            const val INVALID = "This is not a complete Spendwise export. Nothing changed."
            const val TOO_NEW = "This file is from a newer Spendwise. Update the app first. Nothing changed."
            const val INTERRUPTED = "That did not finish. The payments in the app are safe. Try again."
        }
    }
