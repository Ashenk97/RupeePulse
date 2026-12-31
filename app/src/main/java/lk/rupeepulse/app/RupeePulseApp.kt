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
import lk.rupeepulse.app.core.fx.LankaRatesParseException
import lk.rupeepulse.app.core.fx.NtbRateUpdater
import lk.rupeepulse.app.core.security.SettingsEntryPoint
import lk.rupeepulse.app.service.AutoBackupScheduler
import lk.rupeepulse.app.service.BillReminderScheduler
import lk.rupeepulse.app.service.FxRateEntryPoint
import lk.rupeepulse.app.service.FxRateScheduler
import lk.rupeepulse.app.service.NotificationAccessHelper
import java.io.IOException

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
        FxRateScheduler.schedule(this)
        val settings = EntryPointAccessors.fromApplication(this, SettingsEntryPoint::class.java).settings()
        appScope.launch {
            settings.budgetCycleStartDay.collect { day -> BudgetCycleHolder.select(day) }
        }
        appScope.launch(Dispatchers.IO) {
            val updater =
                EntryPointAccessors
                    .fromApplication(this@RupeePulseApp, FxRateEntryPoint::class.java)
                    .ntbRateUpdater()
            catchUpRates(updater)
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context).build()
}

private suspend fun catchUpRates(updater: NtbRateUpdater) {
    if (!updater.shouldCatchUp()) return
    try {
        updater.refresh()
    } catch (_: IOException) {
        // Keep the last saved rates when LankaRates is unreachable.
    } catch (_: LankaRatesParseException) {
        // Keep the last saved rates when the LankaRates page cannot be parsed.
    }
}
