package com.tally.data.backup

import android.security.keystore.KeyProperties
import android.security.keystore.KeyProtection
import java.security.KeyStore
import javax.crypto.SecretKey
import javax.inject.Inject

/** Holds the key of the automatic backup, so that the password itself is never stored. */
interface BackupKeyStore {
    fun save(key: SecretKey)

    /** Null when there is no key. */
    fun load(): SecretKey?

    fun clear()
}

/** Keeps the key in the phone's own key store. It can encrypt there, but no app can read it out. */
class AndroidBackupKeyStore
    @Inject
    constructor() : BackupKeyStore {
        private val store get() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

        override fun save(key: SecretKey) {
            val use =
                KeyProtection.Builder(KeyProperties.PURPOSE_ENCRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            store.setEntry(ALIAS, KeyStore.SecretKeyEntry(key), use)
        }

        override fun load(): SecretKey? = store.getKey(ALIAS, null) as SecretKey?

        override fun clear() = store.deleteEntry(ALIAS)

        private companion object {
            const val ALIAS = "spendwise-auto-backup"
        }
    }
