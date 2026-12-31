package lk.rupeepulse.app.core.fx

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class LankaRatesParserTest {
    @Test
    fun `reads ntb telegraphic transfer buying rates`() {
        val rates = LankaRatesParser.ntbBuyingRates(samplePage())
        assertEquals(BigDecimal("328.87"), rates.getValue("USD"))
        assertEquals(BigDecimal("343.58"), rates.getValue("EUR"))
        assertEquals(BigDecimal("415.49"), rates.getValue("GBP"))
        assertEquals(BigDecimal("251.08"), rates.getValue("SGD"))
        assertEquals(BigDecimal("210.93"), rates.getValue("AUD"))
    }

    @Test
    fun `ignores selling rates and other banks`() {
        val rates = LankaRatesParser.ntbBuyingRates(samplePage())
        assertEquals(BigDecimal("328.87"), rates.getValue("USD"))
    }

    @Test
    fun `fails when a tracked ntb buying rate is missing`() {
        assertThrows(LankaRatesParseException::class.java) {
            LankaRatesParser.ntbBuyingRates(samplePage(includeAud = false))
        }
    }
}

private fun samplePage(includeAud: Boolean = true): String {
    val rows =
        buildList {
            add(rateRow("combank", "USD", "telegraphic_transfer", "330.00", "338.00"))
            add(rateRow("ntb", "USD", "currency_notes", "326.40", "339.63"))
            add(rateRow("ntb", "USD", "telegraphic_transfer", "328.87", "339.63"))
            add(rateRow("ntb", "EUR", "telegraphic_transfer", "343.58", "364.93"))
            add(rateRow("ntb", "GBP", "telegraphic_transfer", "415.49", "433.50"))
            add(rateRow("ntb", "SGD", "telegraphic_transfer", "251.08", "262.58"))
            if (includeAud) {
                add(rateRow("ntb", "AUD", "telegraphic_transfer", "210.93", "223.16"))
            }
        }
    val props =
        """{"rates":[1,[${rows.joinToString(",") { "[0,$it]" }}]]}"""
            .replace("\"", "&quot;")
    return """<astro-island component-url="/_astro/ExchangeRatesTable.test.js" props="$props"></astro-island>"""
}

private fun rateRow(
    bank: String,
    currency: String,
    type: String,
    buying: String,
    selling: String,
): String =
    """{"institution":[0,{"code":[0,"$bank"]}],"pair":[0,{"currency":[0,"$currency"],"quoteCurrency":[0,"LKR"]}],"transactionType":[0,"$type"],"buyingRate":[0,$buying],"sellingRate":[0,$selling]}"""
