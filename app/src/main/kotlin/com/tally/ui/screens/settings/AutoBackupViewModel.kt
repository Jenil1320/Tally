package com.tally.ui.screens.settings

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.time.Clock
import com.tally.data.backup.AutoBackup
import com.tally.data.backup.AutoBackupStatus
import com.tally.ui.model.dayLabel
import com.tally.ui.model.timeLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.io.IOException
import javax.inject.Inject

/**
 * @property lastBackup when the last good backup was made, or null while the backup is off.
 * @property message what went wrong with the last action, or null.
 */
data class AutoBackupUiState(
    val loaded: Boolean = false,
    val lastBackup: String? = null,
    val late: Boolean = false,
    val password: String = "",
    val busy: Boolean = false,
    val message: String? = null,
) {
    /** Guessing a short password is quick, whatever the encryption. */
    val canTurnOn: Boolean get() = !busy && password.length >= MIN_PASSWORD

    companion object {
        const val MIN_PASSWORD = 12
    }
}

/** Backs the automatic backup sheet: off with a password to type, or on with the time of the last backup. */
@HiltViewModel
class AutoBackupViewModel
    @Inject
    constructor(
        private val autoBackup: AutoBackup,
        private val clock: Clock,
    ) : ViewModel() {
        // The password stays here while the file picker is open over the app.
        private val form = MutableStateFlow(AutoBackupUiState())

        val uiState: StateFlow<AutoBackupUiState> =
            combine(form, autoBackup.status) { form, status ->
                when (status) {
                    AutoBackupStatus.Off -> form.copy(loaded = true)
                    is AutoBackupStatus.On -> form.copy(loaded = true, lastBackup = timeText(status.savedAt), late = status.late)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AutoBackupUiState())

        fun onPasswordChange(text: String) = form.update { it.copy(password = text, message = null) }

        fun turnOn(uri: String) {
            val password = form.value.password
            if (password.length < AutoBackupUiState.MIN_PASSWORD) {
                // Android closed the app while the file picker was open.
                form.update { it.copy(message = "Type the password again.") }
                return
            }
            run("The backup could not be saved there. Try a different folder.") { autoBackup.turnOn(uri, password) }
        }

        fun backUpNow() = run("The backup did not work. Check the connection, or turn it off and on again.") { autoBackup.run() }

        fun turnOff() =
            run(problem = "") {
                autoBackup.turnOff()
                true
            }

        private fun run(
            problem: String,
            action: suspend () -> Boolean,
        ) {
            if (form.value.busy) return
            form.update { it.copy(busy = true, message = null) }
            viewModelScope.launch {
                val worked =
                    try {
                        action()
                    } catch (_: SQLException) {
                        false
                    } catch (_: IOException) {
                        false
                    }
                form.update { if (worked) AutoBackupUiState() else it.copy(busy = false, message = problem) }
            }
        }

        private fun timeText(millis: Long): String {
            val zone = TimeZone.currentSystemDefault()
            val at = Instant.fromEpochMilliseconds(millis)
            val day = dayLabel(at.toLocalDateTime(zone).date, clock.now().toLocalDateTime(zone).date)
            return "$day, ${at.timeLabel(zone)}"
        }
    }
