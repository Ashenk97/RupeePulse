package lk.rupeepulse.app.core.domain

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class PaydayPrompt(
    val transactionId: Long,
    val amountCents: Long,
)

interface PaydayPromptStore {
    val prompt: Flow<PaydayPrompt?>

    suspend fun publish(
        transactionId: Long,
        amountCents: Long,
    )

    suspend fun dismiss()
}

private const val PAYDAY_DATA_STORE = "rupee_pulse_payday"

val Context.paydayDataStore: DataStore<Preferences> by preferencesDataStore(name = PAYDAY_DATA_STORE)

@Singleton
class DataStorePaydayPromptStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : PaydayPromptStore {
        private val store = context.paydayDataStore

        override val prompt: Flow<PaydayPrompt?> =
            store.data.map { prefs ->
                val id = prefs[TRANSACTION_ID] ?: 0L
                val dismissed = prefs[DISMISSED_ID] ?: 0L
                val amount = prefs[AMOUNT_CENTS] ?: 0L
                if (id == 0L || id == dismissed || amount <= 0L) null else PaydayPrompt(id, amount)
            }

        override suspend fun publish(
            transactionId: Long,
            amountCents: Long,
        ) {
            if (transactionId <= 0L || amountCents <= 0L) return
            store.edit { prefs ->
                prefs[TRANSACTION_ID] = transactionId
                prefs[AMOUNT_CENTS] = amountCents
                if (prefs[DISMISSED_ID] == transactionId) prefs.remove(DISMISSED_ID)
            }
        }

        override suspend fun dismiss() {
            store.edit { prefs ->
                val id = prefs[TRANSACTION_ID] ?: return@edit
                prefs[DISMISSED_ID] = id
            }
        }

        private companion object {
            val TRANSACTION_ID = longPreferencesKey("payday_transaction_id")
            val AMOUNT_CENTS = longPreferencesKey("payday_amount_cents")
            val DISMISSED_ID = longPreferencesKey("payday_dismissed_id")
        }
    }

@Module
@InstallIn(SingletonComponent::class)
abstract class PaydayStoreModule {
    @Binds
    abstract fun bindPaydayStore(store: DataStorePaydayPromptStore): PaydayPromptStore
}
