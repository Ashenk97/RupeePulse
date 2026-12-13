package lk.rupeepulse.app.core.parser.util

import java.math.BigDecimal
import java.math.RoundingMode

object MoneyParser {
    fun toCents(amount: String): Long {
        val normalized = amount.trim().replace(",", "").replace(" ", "")
        require(normalized.isNotEmpty()) { "Amount is blank" }
        val decimal =
            try {
                BigDecimal(normalized)
            } catch (error: NumberFormatException) {
                throw IllegalArgumentException("Amount is not numeric: $amount", error)
            }
        require(decimal.signum() >= 0) { "Amount must not be negative" }
        return decimal
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }
}
