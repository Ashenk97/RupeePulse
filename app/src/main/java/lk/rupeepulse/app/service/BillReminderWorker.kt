package lk.rupeepulse.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import lk.rupeepulse.app.MainActivity
import lk.rupeepulse.app.R
import lk.rupeepulse.app.core.database.dao.RecurringItemDao
import lk.rupeepulse.app.core.database.entity.RecurringItemEntity
import lk.rupeepulse.app.core.domain.REMINDER_WINDOW_MILLIS
import lk.rupeepulse.app.core.domain.dueInLabel
import lk.rupeepulse.app.core.security.PrivacyPreferences
import lk.rupeepulse.app.core.time.AppClock
import lk.rupeepulse.app.ui.format.formatLkr
import java.util.concurrent.TimeUnit

private const val WORK_NAME = "rupee_pulse_bill_reminder"
private const val CHANNEL_ID = "rupee_pulse_bills"
private const val CHANNEL_NAME = "Bill reminders"

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BillReminderEntryPoint {
    fun recurringItemDao(): RecurringItemDao

    fun clock(): AppClock

    fun privacyPreferences(): PrivacyPreferences
}

object BillReminderScheduler {
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<BillReminderWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}

class BillReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val entry =
            EntryPointAccessors.fromApplication(
                applicationContext,
                BillReminderEntryPoint::class.java,
            )
        val now = entry.clock().now()
        val due = entry.recurringItemDao().dueBetween(now, now + REMINDER_WINDOW_MILLIS)
        val hidden = entry.privacyPreferences().hideBalances.first()
        due.forEach { item -> postReminder(item, now, hidden) }
        return Result.success()
    }

    private fun postReminder(
        item: RecurringItemEntity,
        now: Long,
        hidden: Boolean,
    ) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel()
        val open =
            PendingIntent.getActivity(
                applicationContext,
                item.id.toInt(),
                Intent(applicationContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val text =
            "${item.merchantClean} · ${dueInLabel(now, item.nextDueTimestamp)} · " +
                formatLkr(item.expectedAmountCents, hidden = hidden)
        val notification =
            NotificationCompat
                .Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_pulse)
                .setContentTitle("Bill due soon")
                .setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open)
                .build()
        NotificationManagerCompat.from(applicationContext).notify(item.id.toInt(), notification)
    }

    private fun ensureChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A reminder two days before a recurring bill"
            },
        )
    }
}
