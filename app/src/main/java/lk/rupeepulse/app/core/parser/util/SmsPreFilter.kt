package lk.rupeepulse.app.core.parser.util

object SmsPreFilter {
    const val SECURITY_REASON: String = "Security or OTP message"
    const val FAILURE_REASON: String = "Declined or failed transaction"
    const val NO_AMOUNT_REASON: String = "No currency amount"

    private val otpIssuance =
        Regex(
            """(?i)(?:\botp\b\s*(?:is|for|:)|(?:your|the)\s+otp\b|\bis your otp\b|\botp\s+\d|\d+\s+is your otp|one[-\s]time password|verification code|\bcvv\b|pin is)""",
        )

    private val failureKeywords =
        listOf(
            "declined",
            "failed",
            "unsuccessful",
            "insufficient",
        )

    private val nonLedgerPhrases =
        listOf(
            "statement outstanding",
            "billing summary",
            "total outstanding",
            "will be debited",
            "balance dropped",
            "min payment",
            "min. payment",
            "minimum payment",
            "daily limit",
            "transfer limit",
        )

    private val currencyAmount =
        Regex(
            """(?i)(?:(?:lkr|usd|eur|gbp|sgd|aud)|rs\.?)\s*\d|\d[\d,]*(?:\.\d+)?\s*(?:lkr|usd|eur|gbp|sgd|aud|rs\.?)""",
        )

    fun rejectionReason(body: String): String? {
        val normalized = body.lowercase()
        if (otpIssuance.containsMatchIn(normalized)) {
            return SECURITY_REASON
        }
        if (failureKeywords.any { it in normalized }) {
            return FAILURE_REASON
        }
        if (nonLedgerPhrases.any { it in normalized }) {
            return NO_AMOUNT_REASON
        }
        if (!currencyAmount.containsMatchIn(normalized)) {
            return NO_AMOUNT_REASON
        }
        return null
    }
}
