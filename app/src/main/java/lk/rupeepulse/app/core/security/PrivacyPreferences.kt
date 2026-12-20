package lk.rupeepulse.app.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import lk.rupeepulse.app.core.domain.refreshRupeePulseWidget
import javax.inject.Inject
import javax.inject.Singleton

private const val PRIVACY_DATA_STORE = "rupee_pulse_privacy"

val Context.privacyDataStore: DataStore<Preferences> by preferencesDataStore(name = PRIVACY_DATA_STORE)

@Singleton
class PrivacyPreferences
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val store = context.privacyDataStore

        val hideBalances: Flow<Boolean> = store.data.map { prefs -> prefs[HIDE_BALANCES] ?: false }

        val frostedDaylight: Flow<Boolean> = store.data.map { prefs -> prefs[FROSTED_DAYLIGHT] ?: false }

        val biometricLockEnabled: Flow<Boolean> = store.data.map { prefs -> prefs[BIOMETRIC_LOCK] ?: true }

        val lockGraceMinutes: Flow<Int> =
            store.data.map { prefs ->
                clampLockGrace(prefs[LOCK_GRACE_MINUTES] ?: DEFAULT_LOCK_GRACE_MINUTES)
            }

        suspend fun setHideBalances(hidden: Boolean) {
            store.edit { prefs -> prefs[HIDE_BALANCES] = hidden }
            refreshRupeePulseWidget(context)
        }

        suspend fun setFrostedDaylight(enabled: Boolean) {
            store.edit { prefs -> prefs[FROSTED_DAYLIGHT] = enabled }
        }

        suspend fun setBiometricLockEnabled(enabled: Boolean) {
            store.edit { prefs -> prefs[BIOMETRIC_LOCK] = enabled }
        }

        suspend fun setLockGraceMinutes(minutes: Int) {
            store.edit { prefs -> prefs[LOCK_GRACE_MINUTES] = clampLockGrace(minutes) }
        }

        private companion object {
            val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
            val FROSTED_DAYLIGHT = booleanPreferencesKey("frosted_daylight")
            val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
            val LOCK_GRACE_MINUTES = intPreferencesKey("lock_grace_minutes")
        }
    }

internal fun clampLockGrace(minutes: Int): Int =
    when (minutes) {
        LOCK_GRACE_IMMEDIATE_MINUTES,
        LOCK_GRACE_SHORT_MINUTES,
        LOCK_GRACE_LONG_MINUTES,
        -> minutes
        else -> DEFAULT_LOCK_GRACE_MINUTES
    }
