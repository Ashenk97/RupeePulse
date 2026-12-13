package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object ComBankParserRule : BankParserRule {
    override val bankCode: String = BankCodes.COMBANK

    private val currencyAmount =
        """(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

    private val accountMovement =
        Regex(
            """your\s+a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+has\s+been\s+(?<direction>debited|credited)\s+(?:by|with)\s+$currencyAmount\s+(?:on\s+\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\s+)?(?:for|from)\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    private val cardPurchase =
        Regex(
            """purchase\s+of\s+$currencyAmount(?:\s*\([^)]*\))?\s+at\s+(?<merchant>.+?)\s+on\s+card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})""",
            RegexOption.IGNORE_CASE,
        )

    private val cardCredit =
        Regex(
            """(?<![A-Za-z])card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+credited\s+with\s+$currencyAmount""",
            RegexOption.IGNORE_CASE,
        )

    private val cardReversal =
        Regex(
            """reversal\s+of\s+$currencyAmount\s+credited\s+to\s+card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})""",
            RegexOption.IGNORE_CASE,
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? {
        accountMovement.find(body)?.let { match ->
            return assembleTransaction(
                bankCode = bankCode,
                accountSuffix = match.capture("suffix"),
                isCard = false,
                direction = match.capture("direction"),
                merchantRaw = match.capture("merchant"),
                currencyToken = match.capture("currency"),
                amountToken = match.capture("amount"),
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
            )
        }
        cardReversal.find(body)?.let { match ->
            return assembleTransaction(
                bankCode = bankCode,
                accountSuffix = match.capture("suffix"),
                isCard = true,
                direction = "credited",
                merchantRaw = "Reversal",
                currencyToken = match.capture("currency"),
                amountToken = match.capture("amount"),
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
            )
        }
        cardPurchase.find(body)?.let { match ->
            return assembleTransaction(
                bankCode = bankCode,
                accountSuffix = match.capture("suffix"),
                isCard = true,
                direction = "debited",
                merchantRaw = match.capture("merchant"),
                currencyToken = match.capture("currency"),
                amountToken = match.capture("amount"),
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
            )
        }
        cardCredit.find(body)?.let { match ->
            return assembleTransaction(
                bankCode = bankCode,
                accountSuffix = match.capture("suffix"),
                isCard = true,
                direction = "credited",
                merchantRaw = "Card Settlement",
                currencyToken = match.capture("currency"),
                amountToken = match.capture("amount"),
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
            )
        }
        return null
    }
}
