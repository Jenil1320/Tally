package com.tally.di

import com.tally.data.prefs.DataStoreThemePreferences
import com.tally.ui.theme.ThemePreferences
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Binds the theme preference store to its interface. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ThemeModule {
    @Binds
    @Singleton
    abstract fun themePreferences(impl: DataStoreThemePreferences): ThemePreferences
}
