package lk.rupeepulse.app

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import lk.rupeepulse.app.core.database.DatabaseSeeder
import lk.rupeepulse.app.core.database.RupeePulseDatabase
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.dao.RecurringItemDao
import lk.rupeepulse.app.core.database.dao.SavingsGoalDao
import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.di.DatabaseModule
import javax.inject.Singleton

@Module
@TestInstallIn(
    components = [SingletonComponent::class],
    replaces = [DatabaseModule::class],
)
object InMemoryDatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): RupeePulseDatabase =
        Room
            .inMemoryDatabaseBuilder(context, RupeePulseDatabase::class.java)
            .addCallback(DatabaseSeeder.callback)
            .allowMainThreadQueries()
            .build()

    @Provides
    fun provideAccountDao(database: RupeePulseDatabase): AccountDao = database.accountDao()

    @Provides
    fun provideCategoryDao(database: RupeePulseDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideTransactionDao(database: RupeePulseDatabase): TransactionDao = database.transactionDao()

    @Provides
    fun provideMerchantRuleDao(database: RupeePulseDatabase): MerchantRuleDao = database.merchantRuleDao()

    @Provides
    fun provideRecurringItemDao(database: RupeePulseDatabase): RecurringItemDao = database.recurringItemDao()

    @Provides
    fun provideSplitDao(database: RupeePulseDatabase): SplitDao = database.splitDao()

    @Provides
    fun provideSavingsGoalDao(database: RupeePulseDatabase): SavingsGoalDao = database.savingsGoalDao()
}
