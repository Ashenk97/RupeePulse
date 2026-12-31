package lk.rupeepulse.app.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat

object NotificationAccessHelper {
    private val SMS_APP_LABELS =
        mapOf(
            "com.google.android.apps.messaging" to "Google Messages",
            "com.samsung.android.messaging" to "Samsung Messages",
            "com.android.mms" to "Messages",
        )

    fun isAccessGranted(context: Context): Boolean {
        if (NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)) {
            return true
        }
        val enabledListeners =
            Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners",
            )
        val enabled = enabledListeners.orEmpty()
        return enabled.split(':').any { component ->
            component.substringBefore('/') == context.packageName
        }
    }

    fun settingsIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun defaultSmsPackage(context: Context): String? = Telephony.Sms.getDefaultSmsPackage(context)

    fun defaultSmsIsMonitored(context: Context): Boolean {
        val smsPackage = defaultSmsPackage(context) ?: return true
        return smsPackage in MONITORED_NOTIFICATION_PACKAGES
    }

    fun defaultSmsLabel(context: Context): String {
        val smsPackage = defaultSmsPackage(context) ?: return "Unknown"
        return SMS_APP_LABELS[smsPackage] ?: smsPackage
    }

    fun rebindIfGranted(context: Context) {
        if (!isAccessGranted(context)) return
        NotificationListenerService.requestRebind(
            ComponentName(context, PulseNotificationListener::class.java),
        )
    }
}
