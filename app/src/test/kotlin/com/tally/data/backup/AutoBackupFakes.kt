package com.tally.data.backup

import com.tally.core.time.FakeClock
import com.tally.fakes.FakeCategoryLimitStore
import com.tally.fakes.FakeMerchantRuleStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import javax.crypto.SecretKey

/** In-memory [AutoBackupStore]. */
class FakeAutoBackupStore : AutoBackupStore {
    override val state = MutableStateFlow<AutoBackupState?>(null)

    override suspend fun set(state: AutoBackupState?) {
        this.state.value = state
    }
}

/** In-memory [BackupKeyStore]. */
class FakeBackupKeyStore : BackupKeyStore {
    private var key: SecretKey? = null

    override fun save(key: SecretKey) {
        this.key = key
    }

    override fun load(): SecretKey? = key

    override fun clear() {
        key = null
    }
}

/** An [AutoBackup] over in-memory parts. It is off until a test turns it on. */
fun fakeAutoBackup(
    dao: FakeBackupDao = FakeBackupDao(),
    documents: FakeBackupDocuments = FakeBackupDocuments(),
    keys: FakeBackupKeyStore = FakeBackupKeyStore(),
    clock: FakeClock = FakeClock(),
): AutoBackup {
    val dataBackup = DataBackup(dao, FakeCategoryLimitStore(), FakeMerchantRuleStore(), clock, Dispatchers.Unconfined)
    return AutoBackup(dataBackup, documents, FakeAutoBackupStore(), keys, clock, Dispatchers.Unconfined)
}
