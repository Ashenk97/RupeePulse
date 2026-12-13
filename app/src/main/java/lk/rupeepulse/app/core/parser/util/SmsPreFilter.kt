package lk.rupeepulse.app.core.parser.util

object SmsPreFilter {
    const val SECURITY_REASON: String = "Security or OTP message"
    const val FAILURE_REASON: String = "Declined or failed transaction"
    const val NO_AMOUNT_REASON: String = "No currency amount"

    private val securityKeywords =
        listOf(
            "otp",
            "one time password",
            "verification code",
            "cvv",
            "pin is",
        )

    private val failureKeywords =
        listOf(
            "declined",
            "failed",
            "unsuccessful",
            "insufficient",
        )

    private val currencyAmount =
        Regex(
            """(?i)(?:\b(?:lkr|usd|eur|gbp|sgd|aud)\b|\brs\.?)\s*\d|\d[\d,]*(?:\.\d+)?\s*(?:\b(?:lkr|usd|eur|gbp|sgd|aud)\b|\brs\.?)""",
        )

    fun rejectionReason(body: String): String? {
        val normalized = body.lowercase()
        if (securityKeywords.any { it in normalized }) {
            return SECURITY_REASON
        }
        if (failureKeywords.any { it in normalized }) {
            return FAILURE_REASON
        }
        if (!currencyAmount.containsMatchIn(normalized)) {
            return NO_AMOUNT_REASON
        }
        return null
    }
}
