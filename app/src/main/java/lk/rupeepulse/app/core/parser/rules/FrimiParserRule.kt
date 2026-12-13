package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object FrimiParserRule : BankParserRule {
    override val bankCode: String = BankCodes.FRIMI

    private val currencyAmount =
        """(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

    private val walletMovement =
        Regex(
            """frimi:\s*you\s+(?<direction>paid|received)\s+$currencyAmount\s+(?:to|from)\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    private val qrPayment =
        Regex(
            """frimi\s+qr:\s*paid\s+$currencyAmount\s+to\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? {
        qrPayment.find(body)?.let { match ->
            return paid(match, body, rawBody, timestamp)
        }
        walletMovement.find(body)?.let { match ->
            return assembleTransaction(
                bankCode = bankCode,
                accountSuffix = MAIN_ACCOUNT_SUFFIX,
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
        return null
    }

    private fun paid(
        match: MatchResult,
        body: String,
        rawBody: String,
        timestamp: Long,
    ): ParsedTransaction =
        assembleTransaction(
            bankCode = bankCode,
            accountSuffix = MAIN_ACCOUNT_SUFFIX,
            isCard = false,
            direction = "paid",
            merchantRaw = match.capture("merchant"),
            currencyToken = match.capture("currency"),
            amountToken = match.capture("amount"),
            body = body,
            rawBody = rawBody,
            timestamp = timestamp,
        )
}
