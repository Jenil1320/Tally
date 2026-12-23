package com.tally.ui.theme

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.NightMode
import com.google.common.truth.Truth.assertThat
import com.tally.fakes.FakeThemePreferences
import org.junit.Rule
import org.junit.Test

/** The choice in Settings must reach the colours on screen, whatever the phone itself uses. */
class ChosenThemeTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6.copy(nightMode = NightMode.NIGHT))

    private fun shownInDark(choice: ThemeChoice): Boolean? {
        val preferences = FakeThemePreferences().apply { this.choice.value = choice }
        var dark: Boolean? = null
        paparazzi.snapshot(name = choice.name.lowercase()) {
            ChosenTheme(preferences = preferences) { dark = TallyTheme.colors.isDark }
        }
        return dark
    }

    @Test
    fun `light stays light on a dark phone`() {
        assertThat(shownInDark(ThemeChoice.Light)).isFalse()
        assertThat(shownInDark(ThemeChoice.Dark)).isTrue()
        assertThat(shownInDark(ThemeChoice.Phone)).isTrue()
    }
}
