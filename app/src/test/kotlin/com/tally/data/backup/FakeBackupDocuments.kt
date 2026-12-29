package com.tally.data.backup

/** Documents by address. An address that is missing can't be read; `readOnly` can't be written. */
class FakeBackupDocuments : BackupDocuments {
    val saved = mutableMapOf<String, String>()
    val kept = mutableSetOf<String>()

    /** Set to lose the end of each file, as a full or broken storage can. */
    var cutsOffAt: Int? = null

    override suspend fun read(uri: String): String? = saved[uri]

    override suspend fun write(
        uri: String,
        text: String,
    ): Boolean {
        if (uri == "readOnly") return false
        saved[uri] = text.take(cutsOffAt ?: text.length)
        return true
    }

    override suspend fun keepAccess(uri: String): Boolean = kept.add(uri)

    override suspend fun releaseAccess(uri: String) {
        kept.remove(uri)
    }
}
