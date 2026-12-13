package lk.rupeepulse.app.ui.widget

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.security.PrivacyPreferences
import lk.rupeepulse.app.core.time.AppClock

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun accountDao(): AccountDao

    fun categoryDao(): CategoryDao

    fun transactionDao(): TransactionDao

    fun splitDao(): SplitDao

    fun clock(): AppClock

    fun privacyPreferences(): PrivacyPreferences
}
