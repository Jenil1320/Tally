package com.tally.ui.screens.settings

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.tally.core.money.Pence
import com.tally.data.backup.fakeAutoBackup
import com.tally.domain.model.Category
import com.tally.domain.reminder.ReminderState
import com.tally.fakes.FakeCategoryLimitStore
import com.tally.fakes.FakeCategoryRepository
import com.tally.fakes.FakeNotificationIngestPreferences
import com.tally.fakes.FakeReminderPreferences
import com.tally.fakes.FakeReminderScheduler
import com.tally.fakes.FakeThemePreferences
import com.tally.ui.theme.ThemeChoice
import com.tally.util.MainDispatcherExtension
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class SettingsViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private fun viewModel(
        reminder: ReminderState = ReminderState(enabled = false, hour = 22, minute = 0),
        scheduler: FakeReminderScheduler = FakeReminderScheduler(),
        capture: FakeNotificationIngestPreferences = FakeNotificationIngestPreferences(),
    ) = SettingsViewModel(
        FakeReminderPreferences(reminder),
        scheduler,
        capture,
        FakeCategoryLimitStore(),
        FakeThemePreferences(),
        FakeCategoryRepository(),
        fakeAutoBackup(),
    )

    @Test fun `enabling schedules and persists, disabling cancels`() =
        runTest {
            val prefs = FakeReminderPreferences(ReminderState(enabled = false, hour = 22, minute = 0))
            val scheduler = FakeReminderScheduler()
            val viewModel =
                SettingsViewModel(
                    prefs,
                    scheduler,
                    FakeNotificationIngestPreferences(),
                    FakeCategoryLimitStore(),
                    FakeThemePreferences(),
                    FakeCategoryRepository(),
                    fakeAutoBackup(),
                )

            viewModel.setReminderEnabled(true)
            assertThat(scheduler.scheduledAt).isEqualTo(22 to 0)
            assertThat(prefs.state.first().enabled).isTrue()

            viewModel.setReminderEnabled(false)
            assertThat(scheduler.cancelled).isTrue()
            assertThat(prefs.state.first().enabled).isFalse()
        }

    @Test fun `uiState formats the configured time`() =
        runTest {
            val viewModel =
                SettingsViewModel(
                    FakeReminderPreferences(ReminderState(enabled = true, hour = 22, minute = 0)),
                    FakeReminderScheduler(),
                    FakeNotificationIngestPreferences(),
                    FakeCategoryLimitStore(),
                    FakeThemePreferences(),
                    FakeCategoryRepository(),
                    fakeAutoBackup(),
                )
            viewModel.uiState.test {
                var state = awaitItem()
                while (!state.loaded) state = awaitItem()
                assertThat(state.reminderEnabled).isTrue()
                assertThat(state.reminderTime).isEqualTo("22:00")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test fun `capture toggle persists and surfaces in uiState`() =
        runTest {
            val capture = FakeNotificationIngestPreferences(initial = false)
            val viewModel = viewModel(capture = capture)

            viewModel.setCaptureEnabled(true)
            assertThat(capture.enabled.first()).isTrue()

            viewModel.uiState.test {
                var state = awaitItem()
                while (!state.loaded || !state.captureEnabled) state = awaitItem()
                assertThat(state.captureEnabled).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test fun `a limit is shown on its category, and null clears it`() =
        runTest {
            val viewModel =
                SettingsViewModel(
                    FakeReminderPreferences(ReminderState(enabled = false, hour = 22, minute = 0)),
                    FakeReminderScheduler(),
                    FakeNotificationIngestPreferences(),
                    FakeCategoryLimitStore(mapOf("a" to Pence(30_000))),
                    FakeThemePreferences(),
                    FakeCategoryRepository(listOf(Category("a", "Eating out", 1, true, 0), Category("b", "Bills", 4, true, 1))),
                    fakeAutoBackup(),
                )
            viewModel.uiState.test {
                suspend fun until(limits: List<Pence?>) {
                    var state = awaitItem()
                    while (state.limitRows.map { it.limit } != limits) state = awaitItem()
                }
                until(listOf(Pence(30_000), null))
                viewModel.setCategoryLimit("b", Pence(1_250))
                until(listOf(Pence(30_000), Pence(1_250)))
                viewModel.setCategoryLimit("a", null)
                until(listOf(null, Pence(1_250)))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test fun `the theme choice is saved and shown`() =
        runTest {
            val theme = FakeThemePreferences()
            val viewModel =
                SettingsViewModel(
                    FakeReminderPreferences(),
                    FakeReminderScheduler(),
                    FakeNotificationIngestPreferences(),
                    FakeCategoryLimitStore(),
                    theme,
                    FakeCategoryRepository(),
                    fakeAutoBackup(),
                )
            viewModel.setTheme(ThemeChoice.Dark)
            assertThat(theme.choice.value).isEqualTo(ThemeChoice.Dark)
            viewModel.uiState.test {
                var state = awaitItem()
                while (state.theme != ThemeChoice.Dark) state = awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
        }
}
