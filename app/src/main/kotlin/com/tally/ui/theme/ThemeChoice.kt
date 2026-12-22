package com.tally.ui.theme

import kotlinx.coroutines.flow.Flow

/** Which colours the app uses. [Phone] follows the phone's own setting. */
enum class ThemeChoice(val label: String) {
    Phone("Same as phone"),
    Light("Light"),
    Dark("Dark"),
    ;

    fun isDark(phoneIsDark: Boolean): Boolean =
        when (this) {
            Phone -> phoneIsDark
            Light -> false
            Dark -> true
        }
}

/** Persistent store for the user's [ThemeChoice]. */
interface ThemePreferences {
    val choice: Flow<ThemeChoice>

    suspend fun setChoice(choice: ThemeChoice)
}
