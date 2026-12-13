package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object SeylanParserRule : BankParserRule {
    override val bankCode: String = BankCodes.SEYLAN

    private val currencyAmount =
        """(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

    private val accountMovement =
        Regex(
            """seylan\s+bank:\s*a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+(?<direction>debited|credited)\s+(?:by\s+|with\s+)?$currencyAmount\s+(?:at|for|from)\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    private val qrPayment =
        Regex(
            """seylan:\s*qr\s+payment\s+of\s+$currencyAmount\s+to\s+(?<merchant>.+?)\s+from\s+a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})""",
            RegexOption.IGNORE_CASE,
        )

    private val cardPurchase =
        Regex(
            """seylan\s+card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+purchase\s+of\s+$currencyAmount\s+at\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? {
        cardPurchase.find(body)?.let { match ->
            return fromMatch(match, isCard = true, direction = "debited", body, rawBody, timestamp)
        }
        qrPayment.find(body)?.let { match ->
            return fromMatch(match, isCard = false, direction = "debited", body, rawBody, timestamp)
        }
        accountMovement.find(body)?.let { match ->
            return fromMatch(match, isCard = false, direction = match.capture("direction"), body, rawBody, timestamp)
        }
        return null
    }

    private fun fromMatch(
        match: MatchResult,
        isCard: Boolean,
        direction: String,
        body: String,
        rawBody: String,
        timestamp: Long,
    ): ParsedTransaction =
        assembleTransaction(
            bankCode = bankCode,
            accountSuffix = match.capture("suffix"),
            isCard = isCard,
            direction = direction,
            merchantRaw = match.capture("merchant"),
            currencyToken = match.capture("currency"),
            amountToken = match.capture("amount"),
            body = body,
            rawBody = rawBody,
            timestamp = timestamp,
        )
}
