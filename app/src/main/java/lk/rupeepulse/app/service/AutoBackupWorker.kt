package lk.rupeepulse.app.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import lk.rupeepulse.app.core.security.BackupCryptoManager
import lk.rupeepulse.app.core.security.BackupExportManager
import lk.rupeepulse.app.core.security.SettingsPreferences
import lk.rupeepulse.app.core.time.AppClock
import java.util.concurrent.TimeUnit

private const val WORK_NAME = "rupee_pulse_auto_backup"
private const val WEEK_DAYS = 7

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AutoBackupEntryPoint {
    fun backupCrypto(): BackupCryptoManager

    fun backupExport(): BackupExportManager

    fun settings(): SettingsPreferences

    fun clock(): AppClock
}

object AutoBackupScheduler {
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(WEEK_DAYS.toLong(), TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}

class AutoBackupWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val entry =
            EntryPointAccessors.fromApplication(
                applicationContext,
                AutoBackupEntryPoint::class.java,
            )
        val status =
            runEncryptedBackup(
                applicationContext,
                entry.backupCrypto(),
                entry.backupExport(),
                entry.clock(),
            )
        entry.settings().recordBackup(entry.clock().now(), status)
        return Result.success()
    }
}
