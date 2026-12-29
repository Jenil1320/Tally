package com.tally.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.tally.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** Reads and writes the document that the user picked in the system file picker. */
interface BackupDocuments {
    /** The text of the document, or null when it can't be read. */
    suspend fun read(uri: String): String?

    /** Replaces the document's content. Returns false when it could not be saved. */
    suspend fun write(
        uri: String,
        text: String,
    ): Boolean

    /** Keeps the access to the document after a restart. False when its app does not allow that. */
    suspend fun keepAccess(uri: String): Boolean

    suspend fun releaseAccess(uri: String)
}

class ContentResolverBackupDocuments
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : BackupDocuments {
        override suspend fun read(uri: String): String? =
            attempt {
                val target = Uri.parse(uri)
                val size = context.contentResolver.openAssetFileDescriptor(target, "r")?.use { it.length } ?: 0
                if (size > MAX_BYTES) throw IOException("The document is too large to be an export")
                context.contentResolver.openInputStream(target)?.use { it.readBytes().decodeToString() }
            }

        override suspend fun write(
            uri: String,
            text: String,
        ): Boolean =
            attempt {
                // "wt" cuts off the rest of a longer file that is saved over.
                context.contentResolver.openOutputStream(Uri.parse(uri), "wt")?.use { it.write(text.encodeToByteArray()) }
            } != null

        override suspend fun keepAccess(uri: String): Boolean =
            attempt { context.contentResolver.takePersistableUriPermission(Uri.parse(uri), READ_AND_WRITE) } != null

        override suspend fun releaseAccess(uri: String) {
            // There is nothing to release when the access was never kept, and that is a SecurityException.
            attempt { context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), READ_AND_WRITE) }
        }

        /** Null when the app that holds the document reports a fault or refuses access. */
        private suspend fun <T> attempt(block: () -> T?): T? =
            withContext(ioDispatcher) {
                try {
                    block()
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            }

        private companion object {
            const val MAX_BYTES = 32L * 1024 * 1024
            const val READ_AND_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        }
    }
