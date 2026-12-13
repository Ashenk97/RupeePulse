package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object BocParserRule : BankParserRule {
    override val bankCode: String = BankCodes.BOC

    private val accountMovement =
        Regex(
            """boc:\s*a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+(?<direction>debited|credited)\s+with\s+(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)\s+on\s+\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? {
        val match = accountMovement.find(body) ?: return null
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
}
