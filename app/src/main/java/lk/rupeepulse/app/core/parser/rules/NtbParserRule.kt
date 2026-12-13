package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object NtbParserRule : BankParserRule {
    override val bankCode: String = BankCodes.NTB

    private val currencyAmount =
        """(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

    private val accountMovement =
        Regex(
            """ntb:\s*a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+(?<direction>debited|credited)\s+(?:by\s+|with\s+)?$currencyAmount\s+(?:for|at|from)\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    private val cardPurchase =
        Regex(
            """ntb\s+card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+purchase\s+$currencyAmount\s+at\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? {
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
        return null
    }
}
