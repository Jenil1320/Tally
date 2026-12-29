package com.tally.ui.screens.settings

import com.google.common.truth.Truth.assertThat
import com.tally.core.time.FakeClock
import com.tally.data.backup.FakeBackupDocuments
import com.tally.data.backup.fakeAutoBackup
import com.tally.util.MainDispatcherExtension
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class AutoBackupViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val clock = FakeClock(1_798_000_000_000)
    private val documents = FakeBackupDocuments()

    // Lazy, because the main dispatcher of the test is not there yet when the class is made.
    private val viewModel by lazy { AutoBackupViewModel(fakeAutoBackup(documents = documents, clock = clock), clock) }

    private suspend fun shown(until: (AutoBackupUiState) -> Boolean) = viewModel.uiState.first { it.loaded && !it.busy && until(it) }

    @Test fun `a long password and a place turn it on, and it can be turned off`() =
        runTest {
            viewModel.onPasswordChange("too short")
            assertThat(shown { it.password.isNotEmpty() }.canTurnOn).isFalse()
            viewModel.onPasswordChange("correct horse battery")
            assertThat(shown { it.password.length > 9 }.canTurnOn).isTrue()

            viewModel.turnOn("drive")
            val on = shown { it.lastBackup != null }
            assertThat(on.lastBackup).startsWith("Today, ")
            assertThat(on.password).isEmpty()

            viewModel.turnOff()
            assertThat(shown { it.lastBackup == null }.message).isNull()
        }

    @Test fun `a place that cannot be written keeps the password for a second try`() =
        runTest {
            viewModel.onPasswordChange("correct horse battery")

            viewModel.turnOn("readOnly")

            val state = shown { it.message != null }
            assertThat(state.message).startsWith("The backup could not be saved there.")
            assertThat(state.password).isEqualTo("correct horse battery")
        }

    @Test fun `nothing is saved without a password`() =
        runTest {
            viewModel.turnOn("drive")

            assertThat(shown { it.message != null }.message).isEqualTo("Type the password again.")
            assertThat(documents.saved).isEmpty()
        }
}
