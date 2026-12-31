package lk.rupeepulse.app.core.fx

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.math.BigDecimal

private const val TABLE_MARKER = "ExchangeRatesTable"
private const val PROPS_ATTR = "props=\""
private const val NTB_CODE = "ntb"
private const val TT_TYPE = "telegraphic_transfer"
private const val QUOTE_LKR = "LKR"
private val TRACKED_CURRENCIES = setOf("USD", "EUR", "GBP", "SGD", "AUD")
private val JSON = Json { ignoreUnknownKeys = true }

class LankaRatesParseException(
    message: String,
) : IllegalArgumentException(message)

/**
 * Reads Nations Trust Bank telegraphic-transfer buying rates from a LankaRates
 * exchange-rates HTML page. Rates stay [BigDecimal] LKR per one foreign unit.
 */
object LankaRatesParser {
    fun ntbBuyingRates(html: String): Map<String, BigDecimal> {
        val props = decodeAstro(JSON.parseToJsonElement(unescapeHtml(extractTableProps(html))))
        val rates =
            props.jsonObject["rates"]?.jsonArray
                ?: throw LankaRatesParseException("LankaRates page is missing the rates table")
        val found = linkedMapOf<String, BigDecimal>()
        for (row in rates) {
            val parsed = ntbBuyingRate(row) ?: continue
            found.putIfAbsent(parsed.first, parsed.second)
        }
        val missing = TRACKED_CURRENCIES.filter { it !in found }
        if (missing.isNotEmpty()) {
            throw LankaRatesParseException("NTB buying rate missing for ${missing.joinToString()}")
        }
        return TRACKED_CURRENCIES.associateWith { found.getValue(it) }
    }

    private fun ntbBuyingRate(row: JsonElement): Pair<String, BigDecimal>? {
        val obj = row as? JsonObject
        val institution = obj?.get("institution") as? JsonObject
        val pair = obj?.get("pair") as? JsonObject
        val currency = pair?.string("currency")?.uppercase()
        val rate = obj?.decimal("buyingRate")
        val matchesNtbTt =
            institution?.string("code")?.lowercase() == NTB_CODE &&
                obj?.string("transactionType") == TT_TYPE &&
                pair?.string("quoteCurrency") == QUOTE_LKR
        val usableRate = rate?.takeIf { it.signum() > 0 }
        val trackedCurrency = currency?.takeIf { it in TRACKED_CURRENCIES }
        return if (matchesNtbTt && trackedCurrency != null && usableRate != null) {
            trackedCurrency to usableRate
        } else {
            null
        }
    }

    private fun extractTableProps(html: String): String {
        val markerAt = html.indexOf(TABLE_MARKER)
        val propsAt = if (markerAt >= 0) html.indexOf(PROPS_ATTR, markerAt) else -1
        val valueStart = propsAt + PROPS_ATTR.length
        val valueEnd = if (propsAt >= 0) html.indexOf('"', valueStart) else -1
        if (markerAt < 0 || propsAt < 0 || valueEnd < 0) {
            throw LankaRatesParseException("LankaRates page is missing the rates table")
        }
        return html.substring(valueStart, valueEnd)
    }
}

internal fun unescapeHtml(raw: String): String =
    raw
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")

internal fun decodeAstro(node: JsonElement): JsonElement =
    when (node) {
        is JsonObject -> JsonObject(node.mapValues { decodeAstro(it.value) })
        is JsonArray -> decodeAstroArray(node)
        else -> node
    }

private fun decodeAstroArray(node: JsonArray): JsonElement {
    val tag = (node.getOrNull(0) as? JsonPrimitive)?.contentOrNull
    val payload = node.getOrNull(1)
    return when {
        node.size == 2 && tag == "0" && payload != null -> decodeAstro(payload)
        node.size == 2 && tag == "1" && payload is JsonArray ->
            JsonArray(payload.map { decodeAstro(it) })
        else -> JsonArray(node.map { decodeAstro(it) })
    }
}

private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.decimal(key: String): BigDecimal? {
    val raw = (this[key] as? JsonPrimitive)?.contentOrNull ?: return null
    return try {
        BigDecimal(raw)
    } catch (_: NumberFormatException) {
        null
    }
}
