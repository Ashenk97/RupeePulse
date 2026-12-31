package lk.rupeepulse.app.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import lk.rupeepulse.app.core.database.DatabaseSeeder
import lk.rupeepulse.app.core.database.PlaintextDatabaseMigrator
import lk.rupeepulse.app.core.database.RupeePulseDatabase
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.dao.RecurringItemDao
import lk.rupeepulse.app.core.database.dao.SavingsGoalDao
import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.security.DatabaseKeyManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.util.Arrays
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keys: DatabaseKeyManager,
    ): RupeePulseDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = runBlocking(Dispatchers.IO) { keys.passphrase() }
        try {
            PlaintextDatabaseMigrator.encryptIfNeeded(context, DB_NAME, passphrase)
            val heldBySqlCipher = passphrase.copyOf()
            val database =
                Room
                    .databaseBuilder(context, RupeePulseDatabase::class.java, DB_NAME)
                    .openHelperFactory(SupportOpenHelperFactory(heldBySqlCipher))
                    .addCallback(DatabaseSeeder.callback)
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                    ).build()
            val writable = database.openHelper.writableDatabase
            DatabaseSeeder.ensureCashWallet(writable)
            Arrays.fill(passphrase, 0)
            return database
        } finally {
            Arrays.fill(passphrase, 0)
        }
    }

    @Provides
    @Singleton
    fun provideAccountDao(database: RupeePulseDatabase): AccountDao = database.accountDao()

    @Provides
    @Singleton
    fun provideCategoryDao(database: RupeePulseDatabase): CategoryDao = database.categoryDao()

    @Provides
    @Singleton
    fun provideTransactionDao(database: RupeePulseDatabase): TransactionDao = database.transactionDao()

    @Provides
    @Singleton
    fun provideMerchantRuleDao(database: RupeePulseDatabase): MerchantRuleDao = database.merchantRuleDao()

    @Provides
    fun provideRecurringItemDao(database: RupeePulseDatabase): RecurringItemDao = database.recurringItemDao()

    @Provides
    fun provideSplitDao(database: RupeePulseDatabase): SplitDao = database.splitDao()

    @Provides
    fun provideSavingsGoalDao(database: RupeePulseDatabase): SavingsGoalDao = database.savingsGoalDao()

    private const val DB_NAME = "rupee_pulse.db"
}

val MIGRATION_1_2: Migration =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN rawBody TEXT")
            db.execSQL("ALTER TABLE transactions ADD COLUMN counterAccountId INTEGER")
        }
    }

val MIGRATION_2_3: Migration =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `recurring_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `merchantClean` TEXT NOT NULL, `merchantKeyword` TEXT NOT NULL, `accountId` INTEGER NOT NULL, `categoryId` INTEGER, `expectedAmountCents` INTEGER NOT NULL, `billingCycleDays` INTEGER NOT NULL, `lastPaidTimestamp` INTEGER NOT NULL, `nextDueTimestamp` INTEGER NOT NULL, `isAutoDetected` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_recurring_items_merchantKeyword` ON `recurring_items` (`merchantKeyword`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_recurring_items_accountId` ON `recurring_items` (`accountId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_recurring_items_categoryId` ON `recurring_items` (`categoryId`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_recurring_items_nextDueTimestamp` ON `recurring_items` (`nextDueTimestamp`)",
            )
        }
    }

val MIGRATION_3_4: Migration =
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `split_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `transactionId` INTEGER NOT NULL, `personName` TEXT NOT NULL, `owedAmountCents` INTEGER NOT NULL, `isSettled` INTEGER NOT NULL, `settledTransactionId` INTEGER, `settledAt` INTEGER, FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_split_entries_transactionId` ON `split_entries` (`transactionId`)",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_split_entries_transactionId_personName` ON `split_entries` (`transactionId`, `personName`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_split_entries_settledTransactionId` ON `split_entries` (`settledTransactionId`)",
            )
        }
    }

val MIGRATION_4_5: Migration =
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE accounts ADD COLUMN statementDayOfMonth INTEGER")
            db.execSQL("ALTER TABLE accounts ADD COLUMN dueDayOfMonth INTEGER")
        }
    }

val MIGRATION_5_6: Migration =
    object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN receiptImagePath TEXT")
        }
    }

val MIGRATION_6_7: Migration =
    object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `savings_goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `iconName` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `targetAmountCents` INTEGER NOT NULL, `savedAmountCents` INTEGER NOT NULL, `targetDateMillis` INTEGER, `linkedAccountId` INTEGER, FOREIGN KEY(`linkedAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_savings_goals_linkedAccountId` ON `savings_goals` (`linkedAccountId`)",
            )
        }
    }

val MIGRATION_7_8: Migration =
    object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN linkedTransferId INTEGER")
            db.execSQL("ALTER TABLE transactions ADD COLUMN tagsCsv TEXT")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_linkedTransferId` ON `transactions` (`linkedTransferId`)",
            )
            db.execSQL("ALTER TABLE recurring_items ADD COLUMN remainingInstallments INTEGER")
        }
    }

val MIGRATION_8_9: Migration =
    object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN excludedFromBudget INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE categories ADD COLUMN isPaused INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE recurring_items ADD COLUMN reminderLeadDays INTEGER NOT NULL DEFAULT 2")
            db.execSQL("ALTER TABLE recurring_items ADD COLUMN trialEndsAt INTEGER")
        }
    }
