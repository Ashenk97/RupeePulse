package lk.rupeepulse.app.core.fx

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

private const val RATES_URL = "https://lankarates.com/exchange-rates"
private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 20_000
private const val USER_AGENT = "RupeePulse/1.0 (NTB buying rates)"
private const val HTTP_OK_MIN = 200
private const val HTTP_OK_MAX = 299

fun interface ExchangeRatePageClient {
    fun fetchExchangeRatesHtml(): String
}

@Singleton
class LankaRatesClient
    @Inject
    constructor() : ExchangeRatePageClient {
        override fun fetchExchangeRatesHtml(): String {
            val connection = URI(RATES_URL).toURL().openConnection() as HttpURLConnection
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "text/html")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            try {
                val code = connection.responseCode
                if (code !in HTTP_OK_MIN..HTTP_OK_MAX) {
                    throw IOException("LankaRates returned HTTP $code")
                }
                return connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
    }
