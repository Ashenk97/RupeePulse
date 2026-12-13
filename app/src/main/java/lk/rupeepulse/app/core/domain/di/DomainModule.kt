package lk.rupeepulse.app.core.domain.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import lk.rupeepulse.app.core.database.RupeePulseDatabase
import lk.rupeepulse.app.core.domain.ExchangeRateStore
import lk.rupeepulse.app.core.domain.PreferenceExchangeRateStore
import lk.rupeepulse.app.core.domain.RoomTransactionRunner
import lk.rupeepulse.app.core.domain.TransactionRunner
import lk.rupeepulse.app.core.domain.fxRateDataStore
import lk.rupeepulse.app.core.parser.rules.SriLankanBankParser
import lk.rupeepulse.app.core.security.DatabaseKeyManager
import lk.rupeepulse.app.core.time.AppClock
import lk.rupeepulse.app.core.time.SystemAppClock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DomainModule {
    @Provides
    @Singleton
    fun provideExchangeRateStore(
        @ApplicationContext context: Context,
        keys: DatabaseKeyManager,
    ): ExchangeRateStore = PreferenceExchangeRateStore(context.fxRateDataStore, keys)

    @Provides
    @Singleton
    fun provideParser(): SriLankanBankParser = SriLankanBankParser()

    @Provides
    @Singleton
    fun provideTransactionRunner(database: RupeePulseDatabase): TransactionRunner = RoomTransactionRunner(database)

    @Provides
    @Singleton
    fun provideClock(): AppClock = SystemAppClock()
}
