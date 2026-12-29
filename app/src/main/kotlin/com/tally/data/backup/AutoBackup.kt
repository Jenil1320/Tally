package com.tally.data.backup

import com.tally.core.time.Clock
import com.tally.di.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.security.ProviderException
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.days

/** What the user sees about the automatic backup. */
sealed interface AutoBackupStatus {
    data object Off : AutoBackupStatus

    /** @property late true when the last good backup is so old that the user must look at it. */
    data class On(val savedAt: Long, val late: Boolean) : AutoBackupStatus
}

/**
 * Saves an encrypted export over the same document each day (ADR-0016). The user
 * picks the document once, for example in Google Drive.
 */
@Singleton
class AutoBackup
    @Inject
    constructor(
        private val dataBackup: DataBackup,
        private val documents: BackupDocuments,
        private val store: AutoBackupStore,
        private val keys: BackupKeyStore,
        private val clock: Clock,
        @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        private val oneAtATime = Mutex()

        val status: Flow<AutoBackupStatus> = store.state.map { it.toStatus() }

        /** Makes the first backup. The automatic backup is on only if that one is good. */
        suspend fun turnOn(
            uri: String,
            password: String,
        ): Boolean =
            exclusive {
                val salt = newSalt()
                val key = backupKey(password, salt)
                val rows = if (documents.keepAccess(uri)) save(uri, key, salt, atLeastRows = 0) else null
                if (rows != null && keep(key)) {
                    store.set(AutoBackupState(uri, salt.toBase64(), clock.nowMillis(), rows))
                    true
                } else {
                    documents.releaseAccess(uri)
                    false
                }
            }

        /** Makes a backup now. False when it is on but did not work; the last good time then stays. */
        suspend fun run(): Boolean =
            exclusive {
                val state = store.state.first() ?: return@exclusive true
                val key = storedKey() ?: return@exclusive false
                val rows = save(state.uri, key, state.salt.fromBase64(), atLeastRows = state.rows)
                if (rows != null) store.set(state.copy(savedAt = clock.nowMillis(), rows = rows))
                rows != null
            }

        /** Stops the backups. The saved file stays where it is. */
        suspend fun turnOff() =
            exclusive {
                store.state.first()?.let { documents.releaseAccess(it.uri) }
                store.set(null)
                keys.clear()
            }

        /**
         * Returns the number of payments saved, or null when there is no good copy in the
         * document. With fewer payments than last time, something is wrong with the data
         * in the app, so the older copy must stay.
         */
        private suspend fun save(
            uri: String,
            key: SecretKey,
            salt: ByteArray,
            atLeastRows: Int,
        ): Int? {
            val export = dataBackup.export()
            if (export.rows < atLeastRows) return null
            val sealed =
                try {
                    seal(export.json, key, salt)
                } catch (_: GeneralSecurityException) {
                    return null
                } catch (_: ProviderException) {
                    // The phone's key store reports its own faults with this one.
                    return null
                }
            return export.rows.takeIf { documents.write(uri, sealed) && documents.read(uri) == sealed }
        }

        private fun keep(key: SecretKey): Boolean =
            try {
                keys.save(key)
                true
            } catch (_: GeneralSecurityException) {
                false
            } catch (_: ProviderException) {
                false
            }

        private fun storedKey(): SecretKey? =
            try {
                keys.load()
            } catch (_: GeneralSecurityException) {
                null
            }

        private fun AutoBackupState?.toStatus(): AutoBackupStatus =
            if (this == null) {
                AutoBackupStatus.Off
            } else {
                AutoBackupStatus.On(savedAt, late = clock.nowMillis() - savedAt > LATE_AFTER.inWholeMilliseconds)
            }

        private suspend fun <T> exclusive(block: suspend () -> T): T = withContext(dispatcher) { oneAtATime.withLock { block() } }

        private companion object {
            val LATE_AFTER = 3.days
        }
    }
