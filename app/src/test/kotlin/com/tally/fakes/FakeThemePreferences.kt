package com.tally.fakes

import com.tally.ui.theme.ThemeChoice
import com.tally.ui.theme.ThemePreferences
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [ThemePreferences] for tests. */
class FakeThemePreferences : ThemePreferences {
    override val choice = MutableStateFlow(ThemeChoice.Phone)

    override suspend fun setChoice(choice: ThemeChoice) {
        this.choice.value = choice
    }
}
