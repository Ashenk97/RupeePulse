package lk.rupeepulse.app.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import lk.rupeepulse.app.core.domain.BudgetCycleHolder
import lk.rupeepulse.app.core.domain.DEFAULT_CYCLE_DAY
import lk.rupeepulse.app.core.domain.clampCycleDay
import javax.inject.Inject
import javax.inject.Singleton

private const val SETTINGS_DATA_STORE = "rupee_pulse_settings"

data class DeviceNotes(
    val listenerConnectedAt: Long? = null,
    val notificationSeenAt: Long? = null,
    val lastBackupAt: Long? = null,
    val lastBackupStatus: String? = null,
    val lastCaptureIssue: String? = null,
)

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = SETTINGS_DATA_STORE)

/**
 * Salary-cycle day, sealed with the same Keystore key that wraps the database passphrase.
 */
@Singleton
class SettingsPreferences
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val keys: DatabaseKeyManager,
    ) {
        private val store = context.settingsDataStore

        val budgetCycleStartDay: Flow<Int> =
            store.data
                .map { prefs ->
                    val opened = prefs[CYCLE_DAY]?.let(keys::openString)?.toIntOrNull()
                    clampCycleDay(opened ?: DEFAULT_CYCLE_DAY)
                }.onEach(BudgetCycleHolder::select)

        suspend fun setBudgetCycleStartDay(day: Int) {
            val clamped = clampCycleDay(day)
            store.edit { prefs -> prefs[CYCLE_DAY] = keys.sealString(clamped.toString()) }
            BudgetCycleHolder.select(clamped)
        }

        val deviceNotes: Flow<DeviceNotes> =
            store.data.map { prefs ->
                DeviceNotes(
                    listenerConnectedAt = prefs[LISTENER_CONNECTED]?.let(keys::openString)?.toLongOrNull(),
                    notificationSeenAt = prefs[NOTIFICATION_SEEN]?.let(keys::openString)?.toLongOrNull(),
                    lastBackupAt = prefs[BACKUP_AT]?.let(keys::openString)?.toLongOrNull(),
                    lastBackupStatus = prefs[BACKUP_STATUS]?.let(keys::openString),
                    lastCaptureIssue = prefs[CAPTURE_ISSUE]?.let(keys::openString),
                )
            }

        suspend fun markListenerConnected(at: Long) {
            store.edit { prefs -> prefs[LISTENER_CONNECTED] = keys.sealString(at.toString()) }
        }

        suspend fun markNotificationSeen(at: Long) {
            store.edit { prefs -> prefs[NOTIFICATION_SEEN] = keys.sealString(at.toString()) }
        }

        suspend fun markCaptureIssue(reason: String) {
            store.edit { prefs -> prefs[CAPTURE_ISSUE] = keys.sealString(reason) }
        }

        suspend fun clearCaptureIssue() {
            store.edit { prefs -> prefs.remove(CAPTURE_ISSUE) }
        }

        suspend fun recordBackup(
            at: Long,
            status: String,
        ) {
            store.edit { prefs ->
                prefs[BACKUP_AT] = keys.sealString(at.toString())
                prefs[BACKUP_STATUS] = keys.sealString(status)
            }
        }

        private companion object {
            val CYCLE_DAY = stringPreferencesKey("budget_cycle_start_day")
            val LISTENER_CONNECTED = stringPreferencesKey("last_listener_connected_at")
            val NOTIFICATION_SEEN = stringPreferencesKey("last_notification_seen_at")
            val BACKUP_AT = stringPreferencesKey("last_backup_timestamp")
            val BACKUP_STATUS = stringPreferencesKey("last_backup_status")
            val CAPTURE_ISSUE = stringPreferencesKey("last_capture_issue")
        }
    }

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SettingsEntryPoint {
    fun settings(): SettingsPreferences
}
