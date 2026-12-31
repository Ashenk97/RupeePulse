package lk.rupeepulse.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lk.rupeepulse.app.MainActivity
import lk.rupeepulse.app.R
import lk.rupeepulse.app.core.domain.IngestionOutcome
import lk.rupeepulse.app.core.domain.TransactionIngestionRepository
import lk.rupeepulse.app.core.security.PrivacyPreferences
import lk.rupeepulse.app.core.security.SettingsPreferences
import lk.rupeepulse.app.core.time.AppClock
import java.util.Locale
import javax.inject.Inject

internal val MONITORED_NOTIFICATION_PACKAGES: Set<String> =
    setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.mms",
        "com.oneplus.mms",
        "com.miui.mms",
        "com.frimi",
        "lk.combank.digital",
        "com.sampath.vishwa",
    )

fun formatLoggedNotification(
    amountCents: Long,
    merchant: String,
    hidden: Boolean = false,
): String {
    if (hidden) {
        val name = merchant.trim().ifEmpty { "Unknown" }
        return "Logged LKR •••••• at $name"
    }
    val absolute = if (amountCents < 0) -amountCents else amountCents
    val rupees = absolute / 100
    val fraction = (absolute % 100).toInt()
    val amount =
        if (fraction == 0) {
            String.format(Locale.US, "%,d", rupees)
        } else {
            String.format(Locale.US, "%,d.%02d", rupees, fraction)
        }
    val name = merchant.trim().ifEmpty { "Unknown" }
    return "Logged LKR $amount at $name"
}

@AndroidEntryPoint
class PulseNotificationListener : NotificationListenerService() {
    @Inject lateinit var ingestionRepository: TransactionIngestionRepository

    @Inject lateinit var settingsPreferences: SettingsPreferences

    @Inject lateinit var privacyPreferences: PrivacyPreferences

    @Inject lateinit var appClock: AppClock

    private val ingestScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var unlockRegistered = false
    private val unlockReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context?,
                intent: Intent?,
            ) {
                scanActiveNotifications()
            }
        }

    override fun onCreate() {
        super.onCreate()
        ensureLoggedChannel()
    }

    override fun onDestroy() {
        setUnlockListening(false)
        ingestScope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        setUnlockListening(true)
        ingestScope.launch { settingsPreferences.markListenerConnected(appClock.now()) }
        scanActiveNotifications()
    }

    override fun onListenerDisconnected() {
        setUnlockListening(false)
        NotificationAccessHelper.rebindIfGranted(this)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in MONITORED_NOTIFICATION_PACKAGES) return
        val slice = sbn.toSmsSlice()
        if (slice.isGroupSummary) {
            scanActiveNotifications(sbn.packageName)
            return
        }
        ingestAlerts(SmsNotificationExtractor.extract(slice))
    }

    private fun scanActiveNotifications(packageName: String? = null) {
        val active =
            try {
                activeNotifications
            } catch (error: SecurityException) {
                Log.e(TAG, "Active notifications are unavailable", error)
                return
            } ?: return
        active
            .filter { notification ->
                notification.packageName in MONITORED_NOTIFICATION_PACKAGES &&
                    (packageName == null || notification.packageName == packageName)
            }.forEach { notification ->
                if (notification.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) {
                    return@forEach
                }
                ingestAlerts(SmsNotificationExtractor.extract(notification.toSmsSlice()))
            }
    }

    private fun ingestAlerts(alerts: List<ExtractedSmsAlert>) {
        alerts.forEach { alert ->
            if (alert.redacted) {
                ingestScope.launch {
                    settingsPreferences.markCaptureIssue(SmsNotificationExtractor.REDACTED_REASON)
                }
                return@forEach
            }
            if (alert.body.isEmpty()) return@forEach
            ingestScope.launch {
                try {
                    settingsPreferences.markNotificationSeen(alert.timestamp)
                    settingsPreferences.clearCaptureIssue()
                    val outcome =
                        ingestionRepository.ingestSms(
                            alert.sender,
                            alert.body,
                            alert.timestamp,
                        )
                    if (outcome is IngestionOutcome.Recorded) {
                        postLoggedNotification(outcome, privacyPreferences.hideBalances.first())
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.e(TAG, "Failed to ingest an SMS notification", error)
                }
            }
        }
    }

    private fun setUnlockListening(enabled: Boolean) {
        if (enabled == unlockRegistered) return
        if (enabled) {
            val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(unlockReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(unlockReceiver, filter)
            }
        } else {
            unregisterReceiver(unlockReceiver)
        }
        unlockRegistered = enabled
    }

    private fun postLoggedNotification(
        recorded: IngestionOutcome.Recorded,
        hidden: Boolean,
    ) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureLoggedChannel()
        val pendingIntent =
            PendingIntent.getActivity(
                this,
                recorded.transactionId.toInt(),
                Intent(this, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    data = TransactionDeepLink.detailUri(recorded.transactionId)
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_pulse)
                .setContentTitle(CHANNEL_NAME)
                .setContentText(formatLoggedNotification(recorded.amountCents, recorded.merchantClean, hidden))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pendingIntent)
                .build()
        NotificationManagerCompat.from(this).notify(recorded.transactionId.toInt(), notification)
    }

    private fun ensureLoggedChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Confirms a bank SMS was added to the ledger"
                setShowBadge(false)
            }
        manager.createNotificationChannel(channel)
    }

    private companion object {
        const val TAG = "PulseNotificationListener"
        const val CHANNEL_ID = "rupee_pulse_logged"
        const val CHANNEL_NAME = "RupeePulse Logged"
    }
}
