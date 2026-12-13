package lk.rupeepulse.app.core.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Parses a keypad or grouped amount such as `1234.50` or `12,450.75` into cents.
 * Rejects more than two decimal places. Uses [BigDecimal], never binary floating point.
 */
fun parseAmountCents(raw: String): Long? {
    var text = raw.trim().replace(",", "").replace(" ", "")
    if (text.isEmpty() || text == ".") return null
    if (text.endsWith('.')) text = text.dropLast(1)
    if (text.isEmpty() || text.count { it == '.' } > 1) return null
    if (text.any { !it.isDigit() && it != '.' }) return null
    val decimal = text.toBigDecimalOrNull() ?: return null
    if (decimal.signum() < 0 || decimal.scale() > 2) return null
    return try {
        decimal.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact()
    } catch (_: ArithmeticException) {
        null
    }
}
