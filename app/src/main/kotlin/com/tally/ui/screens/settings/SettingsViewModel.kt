package com.tally.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.core.money.Pence
import com.tally.data.backup.AutoBackup
import com.tally.data.backup.AutoBackupStatus
import com.tally.domain.insight.CategoryLimitStore
import com.tally.domain.notify.NotificationIngestPreferences
import com.tally.domain.reminder.ReminderPreferences
import com.tally.domain.reminder.ReminderScheduler
import com.tally.domain.repo.CategoryRepository
import com.tally.ui.theme.ThemeChoice
import com.tally.ui.theme.ThemePreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One category and its monthly limit, or null when it has none. */
data class CategoryLimitRow(
    val categoryId: String,
    val name: String,
    val colorIndex: Int,
    val limit: Pence?,
)

data class SettingsUiState(
    val reminderEnabled: Boolean = true,
    val reminderTime: String = "22:00",
    val captureEnabled: Boolean = false,
    val theme: ThemeChoice = ThemeChoice.Phone,
    val limitRows: List<CategoryLimitRow> = emptyList(),
    val autoBackup: AutoBackupStatus = AutoBackupStatus.Off,
    val loaded: Boolean = false,
)

/**
 * Backs the Settings screen. `captureEnabled` is the app's own switch for Google Pay
 * payments; the screen separately checks the phone's "Notification access" grant.
 */
@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val reminderPreferences: ReminderPreferences,
        private val reminderScheduler: ReminderScheduler,
        private val notificationIngestPreferences: NotificationIngestPreferences,
        private val categoryLimitStore: CategoryLimitStore,
        private val themePreferences: ThemePreferences,
        categoryRepository: CategoryRepository,
        autoBackup: AutoBackup,
    ) : ViewModel() {
        val uiState: StateFlow<SettingsUiState> =
            combine(
                reminderPreferences.state,
                notificationIngestPreferences.enabled,
                categoryRepository.observeAll(),
                categoryLimitStore.limits,
                themePreferences.choice,
            ) { reminder, captureEnabled, categories, limits, theme ->
                SettingsUiState(
                    reminderEnabled = reminder.enabled,
                    reminderTime = "%02d:%02d".format(reminder.hour, reminder.minute),
                    captureEnabled = captureEnabled,
                    theme = theme,
                    limitRows =
                        categories.map { category ->
                            CategoryLimitRow(
                                categoryId = category.id,
                                name = category.name,
                                colorIndex = category.colorIndex,
                                limit = limits[category.id],
                            )
                        },
                    loaded = true,
                )
            }.combine(autoBackup.status) { state, backup -> state.copy(autoBackup = backup) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

        /** Sets the monthly limit for [categoryId]. Null clears it. */
        fun setCategoryLimit(
            categoryId: String,
            limit: Pence?,
        ) {
            viewModelScope.launch { categoryLimitStore.setLimit(categoryId, limit) }
        }

        fun setTheme(choice: ThemeChoice) {
            viewModelScope.launch { themePreferences.setChoice(choice) }
        }

        fun setReminderEnabled(enabled: Boolean) {
            viewModelScope.launch {
                reminderPreferences.setEnabled(enabled)
                val state = reminderPreferences.state.first()
                if (enabled) {
                    reminderScheduler.schedule(state.hour, state.minute)
                } else {
                    reminderScheduler.cancel()
                }
            }
        }

        fun setCaptureEnabled(enabled: Boolean) {
            viewModelScope.launch {
                notificationIngestPreferences.setEnabled(enabled)
            }
        }
    }
