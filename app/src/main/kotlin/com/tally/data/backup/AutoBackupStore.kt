package com.tally.data.backup

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

/**
 * An automatic backup that is on.
 *
 * @property uri the document that each backup replaces.
 * @property salt what the key was made with, as Base64 text.
 * @property savedAt when the last good backup was made.
 * @property rows how many payments it held, deleted ones included. The app marks
 *   payments as deleted and never removes them, so this number never goes down.
 */
@Serializable
data class AutoBackupState(
    val uri: String,
    val salt: String,
    val savedAt: Long,
    val rows: Int,
)

/** Null while the automatic backup is off. */
interface AutoBackupStore {
    val state: Flow<AutoBackupState?>

    suspend fun set(state: AutoBackupState?)
}

private val Context.autoBackupDataStore by preferencesDataStore(name = "auto_backup")

class DataStoreAutoBackupStore
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : AutoBackupStore {
        override val state: Flow<AutoBackupState?> =
            context.autoBackupDataStore.data.map { prefs -> prefs[STATE]?.let { Json.decodeFromString<AutoBackupState>(it) } }

        override suspend fun set(state: AutoBackupState?) {
            context.autoBackupDataStore.edit { prefs ->
                if (state == null) prefs.remove(STATE) else prefs[STATE] = Json.encodeToString(state)
            }
        }

        private companion object {
            val STATE = stringPreferencesKey("state")
        }
    }
