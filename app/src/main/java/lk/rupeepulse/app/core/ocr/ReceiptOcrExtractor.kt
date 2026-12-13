package lk.rupeepulse.app.core.ocr

import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class ReceiptScan(
    val amountCents: Long? = null,
    val merchant: String? = null,
)

@Singleton
class ReceiptOcrExtractor
    @Inject
    constructor() {
        suspend fun read(bitmap: Bitmap): ReceiptScan =
            withContext(Dispatchers.Default) {
                bitmap.prepareToDraw()
                ReceiptScan()
            }
    }

internal fun interpretReceipt(text: String): ReceiptScan {
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    return ReceiptScan(
        amountCents = findTotalCents(lines),
        merchant = findMerchant(lines),
    )
}

private fun findTotalCents(lines: List<String>): Long? {
    for (label in TOTAL_LABELS) {
        val hits =
            lines.mapIndexedNotNull { index, line ->
                if (label.containsMatchIn(line) && !SUBTOTAL.containsMatchIn(line)) index else null
            }
        val index = hits.lastOrNull() ?: continue
        val amount = amountOn(lines[index]) ?: lines.getOrNull(index + 1)?.let(::amountOn)
        if (amount != null) return amount
    }
    val currency =
        lines.mapIndexedNotNull { index, line ->
            if (!CURRENCY.containsMatchIn(line)) return@mapIndexedNotNull null
            amountOn(line) ?: lines.getOrNull(index + 1)?.let(::amountOn)
        }
    return currency.lastOrNull()
}

private fun findMerchant(lines: List<String>): String? {
    return lines.take(HEADER_LINES).firstNotNullOfOrNull { line ->
        val cleaned = line.replace(WHITESPACE, " ").trim()
        if (cleaned.count { it.isLetter() } < 3) return@firstNotNullOfOrNull null
        if (HEADER_NOISE.containsMatchIn(cleaned)) return@firstNotNullOfOrNull null
        if (TOTAL_NOISE.containsMatchIn(cleaned) || CURRENCY.containsMatchIn(cleaned)) {
            return@firstNotNullOfOrNull null
        }
        cleaned.take(MERCHANT_LIMIT)
    }
}

private fun amountOn(line: String): Long? {
    val values =
        MONEY.findAll(line).mapNotNull { match ->
            val grouped = match.groupValues[1]
            val rupees = grouped.replace(",", "").toLongOrNull() ?: return@mapNotNull null
            val fraction = match.groupValues[2]
            val looksLikeYear =
                fraction.isEmpty() &&
                    !grouped.contains(',') &&
                    rupees in 1900..2099 &&
                    !CURRENCY.containsMatchIn(line)
            if (looksLikeYear || (fraction.isEmpty() && grouped.replace(",", "").length > 7)) {
                return@mapNotNull null
            }
            val cents = if (fraction.isEmpty()) 0L else fraction.padEnd(2, '0').toLong()
            rupees * 100 + cents
        }
    return values.lastOrNull()
}

private val WHITESPACE = Regex("\\s+")
private val CURRENCY = Regex("""\b(?:LKR|Rs\.?)\b""", RegexOption.IGNORE_CASE)
private val SUBTOTAL = Regex("""sub\s*total""", RegexOption.IGNORE_CASE)
private val TOTAL_LABELS =
    listOf(
        Regex("""grand\s+total""", RegexOption.IGNORE_CASE),
        Regex("""net\s+total""", RegexOption.IGNORE_CASE),
        Regex("""(?<![A-Za-z])total(?![A-Za-z])""", RegexOption.IGNORE_CASE),
    )
private val TOTAL_NOISE = Regex("""grand\s+total|net\s+total|(?<![A-Za-z])total(?![A-Za-z])""", RegexOption.IGNORE_CASE)
private val HEADER_NOISE =
    Regex(
        """^(?:tax\s+invoice|invoice|receipt|cash\s+memo|welcome|thank\s+you|tel|phone|vat|date|time|pos|bill|customer\s+copy)\b""",
        RegexOption.IGNORE_CASE,
    )
private val MONEY =
    Regex(
        """(?<![A-Za-z0-9])(?:LKR|Rs\.?)?\s*([0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\.(\d{1,2}))?(?![0-9])""",
        RegexOption.IGNORE_CASE,
    )
private const val HEADER_LINES = 6
private const val MERCHANT_LIMIT = 48
