package lk.rupeepulse.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.dao.RecurringItemDao
import lk.rupeepulse.app.core.database.dao.SavingsGoalDao
import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import lk.rupeepulse.app.core.database.entity.RecurringItemEntity
import lk.rupeepulse.app.core.database.entity.SavingsGoalEntity
import lk.rupeepulse.app.core.database.entity.SplitEntryEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        MerchantRuleEntity::class,
        RecurringItemEntity::class,
        SplitEntryEntity::class,
        SavingsGoalEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
@TypeConverters(FinanceConverters::class)
abstract class RupeePulseDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao

    abstract fun categoryDao(): CategoryDao

    abstract fun transactionDao(): TransactionDao

    abstract fun merchantRuleDao(): MerchantRuleDao

    abstract fun recurringItemDao(): RecurringItemDao

    abstract fun splitDao(): SplitDao

    abstract fun savingsGoalDao(): SavingsGoalDao
}
