package com.tally.di

import com.tally.data.fx.FrankfurterExchangeRates
import com.tally.domain.fx.ExchangeRates
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Binds the exchange-rate source to its interface. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ExchangeRateModule {
    @Binds
    @Singleton
    abstract fun exchangeRates(impl: FrankfurterExchangeRates): ExchangeRates
}
