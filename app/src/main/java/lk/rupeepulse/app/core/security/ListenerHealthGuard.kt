package lk.rupeepulse.app.core.security

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ListenerHealthGuard
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val settings: SettingsPreferences,
    ) {
        val notes: Flow<DeviceNotes> = settings.deviceNotes

        fun batteryRestricted(): Boolean {
            val power = context.getSystemService(PowerManager::class.java) ?: return true
            return !power.isIgnoringBatteryOptimizations(context.packageName)
        }

        fun batteryIntent(): Intent =
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(Uri.parse("package:${context.packageName}"))
    }
