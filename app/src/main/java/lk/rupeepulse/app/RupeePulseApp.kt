package lk.rupeepulse.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.domain.BudgetCycleHolder
import lk.rupeepulse.app.core.security.SettingsEntryPoint
import lk.rupeepulse.app.service.AutoBackupScheduler
import lk.rupeepulse.app.service.BillReminderScheduler
import lk.rupeepulse.app.service.NotificationAccessHelper

@HiltAndroidApp
class RupeePulseApp :
    Application(),
    SingletonImageLoader.Factory {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        NotificationAccessHelper.rebindIfGranted(this)
        BillReminderScheduler.schedule(this)
        AutoBackupScheduler.schedule(this)
        val settings = EntryPointAccessors.fromApplication(this, SettingsEntryPoint::class.java).settings()
        appScope.launch {
            settings.budgetCycleStartDay.collect { day -> BudgetCycleHolder.select(day) }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context).build()
}
