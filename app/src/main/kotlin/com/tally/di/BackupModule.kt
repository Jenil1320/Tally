package com.tally.di

import com.tally.data.backup.AndroidBackupKeyStore
import com.tally.data.backup.AutoBackupStore
import com.tally.data.backup.BackupDocuments
import com.tally.data.backup.BackupKeyStore
import com.tally.data.backup.ContentResolverBackupDocuments
import com.tally.data.backup.DataStoreAutoBackupStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Binds access to the export file, and what the automatic backup keeps on the phone. */
@Module
@InstallIn(SingletonComponent::class)
abstract class BackupModule {
    @Binds
    abstract fun backupDocuments(impl: ContentResolverBackupDocuments): BackupDocuments

    @Binds
    @Singleton
    abstract fun autoBackupStore(impl: DataStoreAutoBackupStore): AutoBackupStore

    @Binds
    abstract fun backupKeyStore(impl: AndroidBackupKeyStore): BackupKeyStore
}
