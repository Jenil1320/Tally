package com.tally.di

import com.tally.data.backup.BackupDocuments
import com.tally.data.backup.ContentResolverBackupDocuments
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds access to the export file. */
@Module
@InstallIn(SingletonComponent::class)
abstract class BackupModule {
    @Binds
    abstract fun backupDocuments(impl: ContentResolverBackupDocuments): BackupDocuments
}
