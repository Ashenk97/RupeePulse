package lk.rupeepulse.app.core.fx

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import lk.rupeepulse.app.core.domain.ExchangeRateStore
import lk.rupeepulse.app.core.domain.fxRateDataStore
import lk.rupeepulse.app.core.time.AppClock
import javax.inject.Inject
import javax.inject.Singleton

const val FX_ZONE_ID: String = "Asia/Colombo"
const val FX_UPDATE_HOUR: Int = 10
private val UPDATED_AT_KEY = longPreferencesKey("fx_ntb_updated_at")

data class NtbRateUpdate(
    val rates: Map<String, String>,
    val updatedAt: Long,
)

@Singleton
class FxUpdateStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val dataStore: DataStore<Preferences> = context.fxRateDataStore

        suspend fun lastUpdatedAt(): Long? = dataStore.data.first()[UPDATED_AT_KEY]

        suspend fun markUpdated(at: Long) {
            dataStore.edit { prefs -> prefs[UPDATED_AT_KEY] = at }
        }
    }

@Singleton
class NtbRateUpdater
    @Inject
    constructor(
        private val client: LankaRatesClient,
        private val rates: ExchangeRateStore,
        private val updates: FxUpdateStore,
        private val clock: AppClock,
    ) {
        suspend fun lastUpdatedAt(): Long? = updates.lastUpdatedAt()

        suspend fun shouldCatchUp(): Boolean = shouldCatchUpRates(clock.now(), updates.lastUpdatedAt())

        suspend fun refresh(): NtbRateUpdate =
            withContext(Dispatchers.IO) {
                val html = client.fetchExchangeRatesHtml()
                val buying = LankaRatesParser.ntbBuyingRates(html)
                buying.forEach { (currency, rate) -> rates.updateRate(currency, rate) }
                val now = clock.now()
                updates.markUpdated(now)
                NtbRateUpdate(
                    rates = buying.mapValues { it.value.toPlainString() },
                    updatedAt = now,
                )
            }

        fun millisUntilNextUpdate(now: Long = clock.now()): Long = millisUntilNextRateUpdate(now)
    }
