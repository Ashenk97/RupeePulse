package lk.rupeepulse.app.core.domain

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import lk.rupeepulse.app.core.parser.model.ParsedTransaction
import lk.rupeepulse.app.core.security.DatabaseKeyManager
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import javax.inject.Inject

private const val FX_DATA_STORE_NAME = "rupee_pulse_fx_rates"

val Context.fxRateDataStore: DataStore<Preferences> by preferencesDataStore(name = FX_DATA_STORE_NAME)

/** LKR cents produced from a parsed amount, plus the amount the SMS actually stated. */
data class ConvertedAmount(
    val amountCents: Long,
    val originalCurrency: String,
    val originalAmountCents: Long,
)

/**
 * LKR per one unit of a foreign currency. Saved rates are Keystore-encrypted
 * inside DataStore. Defaults apply until a rate is saved.
 */
interface ExchangeRateStore {
    suspend fun lkrPerUnit(currency: String): BigDecimal

    suspend fun updateRate(
        currency: String,
        lkrPerUnit: BigDecimal,
    )

    suspend fun snapshot(): Map<String, String> =
        FxDefaults.rates.keys.associateWith { code -> lkrPerUnit(code).toPlainString() }
}

object FxDefaults {
    val rates: Map<String, BigDecimal> =
        mapOf(
            "USD" to BigDecimal("300.0"),
            "EUR" to BigDecimal("325.0"),
            "GBP" to BigDecimal("385.0"),
            "SGD" to BigDecimal("225.0"),
            "AUD" to BigDecimal("195.0"),
        )

    fun normalize(currency: String): String {
        val code = currency.trim().uppercase(Locale.US).filter { it.isLetter() }
        return if (code == "RS") "LKR" else code
    }
}

class PreferenceExchangeRateStore(
    private val dataStore: DataStore<Preferences>,
    private val keys: DatabaseKeyManager,
) : ExchangeRateStore {
    override suspend fun lkrPerUnit(currency: String): BigDecimal {
        val code = FxDefaults.normalize(currency)
        if (code == "LKR") return BigDecimal.ONE
        val stored = dataStore.data.first()[rateKey(code)]
        val parsed = decodeRate(code, stored)
        if (parsed != null && parsed.signum() > 0) return parsed
        return FxDefaults.rates[code]
            ?: throw IllegalArgumentException("No LKR exchange rate for $code")
    }

    override suspend fun updateRate(
        currency: String,
        lkrPerUnit: BigDecimal,
    ) {
        val code = FxDefaults.normalize(currency)
        require(code.isNotEmpty() && code != "LKR") { "LKR is the ledger currency" }
        require(lkrPerUnit.signum() > 0) { "Exchange rate must be positive" }
        dataStore.edit { prefs ->
            prefs[rateKey(code)] = ENCRYPTED_PREFIX + keys.sealString(lkrPerUnit.toPlainString())
        }
    }

    private suspend fun decodeRate(
        code: String,
        stored: String?,
    ): BigDecimal? {
        if (stored == null) return null
        if (stored.startsWith(ENCRYPTED_PREFIX)) {
            return keys.openString(stored.removePrefix(ENCRYPTED_PREFIX))?.toBigDecimalOrNull()
        }
        val plain = stored.toBigDecimalOrNull() ?: return null
        if (plain.signum() > 0) {
            dataStore.edit { prefs ->
                prefs[rateKey(code)] = ENCRYPTED_PREFIX + keys.sealString(plain.toPlainString())
            }
        }
        return plain
    }

    private fun rateKey(currency: String) = stringPreferencesKey("fx_rate_$currency")

    private companion object {
        const val ENCRYPTED_PREFIX = "enc:"
    }
}

/** In-memory rates for tests and for a session that has not opened DataStore. */
class InMemoryExchangeRateStore(
    initial: Map<String, BigDecimal> = FxDefaults.rates,
) : ExchangeRateStore {
    private val rates =
        initial
            .mapKeys { FxDefaults.normalize(it.key) }
            .toMutableMap()

    override suspend fun lkrPerUnit(currency: String): BigDecimal {
        val code = FxDefaults.normalize(currency)
        if (code == "LKR") return BigDecimal.ONE
        return rates[code] ?: throw IllegalArgumentException("No LKR exchange rate for $code")
    }

    override suspend fun updateRate(
        currency: String,
        lkrPerUnit: BigDecimal,
    ) {
        val code = FxDefaults.normalize(currency)
        require(code.isNotEmpty() && code != "LKR") { "LKR is the ledger currency" }
        require(lkrPerUnit.signum() > 0) { "Exchange rate must be positive" }
        rates[code] = lkrPerUnit
    }
}

class CurrencyConverter
    @Inject
    constructor(
        private val rates: ExchangeRateStore,
    ) {
        suspend fun convert(parsed: ParsedTransaction): ConvertedAmount {
            val currency = FxDefaults.normalize(parsed.currency)
            val lkrCents =
                BigDecimal
                    .valueOf(parsed.amountCents)
                    .movePointLeft(2)
                    .multiply(rates.lkrPerUnit(currency))
                    .movePointRight(2)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact()
            return ConvertedAmount(
                amountCents = lkrCents,
                originalCurrency = currency,
                originalAmountCents = parsed.amountCents,
            )
        }
    }
