package com.tally.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tally.ui.theme.ThemeChoice
import com.tally.ui.theme.ThemePreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.themeDataStore by preferencesDataStore(name = "theme")

/** DataStore-backed [ThemePreferences]. The default follows the phone. */
@Singleton
class DataStoreThemePreferences
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : ThemePreferences {
        override val choice: Flow<ThemeChoice> =
            context.themeDataStore.data.map { prefs ->
                ThemeChoice.entries.find { it.name == prefs[CHOICE] } ?: ThemeChoice.Phone
            }

        override suspend fun setChoice(choice: ThemeChoice) {
            context.themeDataStore.edit { it[CHOICE] = choice.name }
        }

        private companion object {
            val CHOICE = stringPreferencesKey("theme_choice")
        }
    }
