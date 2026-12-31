package lk.rupeepulse.app.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import lk.rupeepulse.app.core.fx.LankaRatesParseException
import lk.rupeepulse.app.core.fx.NtbRateUpdater
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val DAILY_WORK = "rupee_pulse_fx_daily"
private const val NOW_WORK = "rupee_pulse_fx_now"

@EntryPoint
@InstallIn(SingletonComponent::class)
interface FxRateEntryPoint {
    fun ntbRateUpdater(): NtbRateUpdater
}

object FxRateScheduler {
    fun schedule(context: Context) {
        enqueueDaily(context, ExistingWorkPolicy.KEEP)
    }

    fun enqueueNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<FxRateWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW_WORK, ExistingWorkPolicy.KEEP, request)
    }

    fun enqueueDaily(
        context: Context,
        policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE,
    ) {
        val updater =
            EntryPointAccessors.fromApplication(context, FxRateEntryPoint::class.java).ntbRateUpdater()
        val request =
            OneTimeWorkRequestBuilder<FxRateWorker>()
                .setInitialDelay(updater.millisUntilNextUpdate(), TimeUnit.MILLISECONDS)
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork(DAILY_WORK, policy, request)
    }
}

class FxRateWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val updater =
            EntryPointAccessors
                .fromApplication(
                    applicationContext,
                    FxRateEntryPoint::class.java,
                ).ntbRateUpdater()
        return try {
            updater.refresh()
            Result.success()
        } catch (_: IOException) {
            Result.retry()
        } catch (_: LankaRatesParseException) {
            Result.failure()
        } finally {
            FxRateScheduler.enqueueDaily(applicationContext)
        }
    }
}
