package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object FrimiParserRule : BankParserRule {
    override val bankCode: String = BankCodes.FRIMI

    private val currencyAmount =
        """(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

    private val specs =
        listOf(
            HitSpec(
                Regex(
                    """frimi\s+qr:\s*paid\s+$currencyAmount\s+to\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "paid",
                accountSuffix = MAIN_ACCOUNT_SUFFIX,
            ),
            HitSpec(
                Regex(
                    """frimi:\s*you\s+(?<direction>paid|received)\s+$currencyAmount\s+(?:to|from)\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                accountSuffix = MAIN_ACCOUNT_SUFFIX,
            ),
            HitSpec(
                Regex(
                    """fund\s+transfer\s+of\s+$CURRENCY_AMOUNT\s+was\s+successfully\s+done\s+from\s+(?<account>\S+)\s+to\s+(?<merchant>\S+)""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "paid",
                merchantPrefix = "Fund Transfer ",
            ),
            HitSpec(
                Regex(
                    """debit\s+card\s+transaction\s+of\s+$CURRENCY_AMOUNT\s+to\s+(?<merchant>.+?)\s+done\s+on""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
                accountSuffix = MAIN_ACCOUNT_SUFFIX,
            ),
            HitSpec(
                Regex(
                    """withdrawal\s+of\s+$CURRENCY_AMOUNT\s+from\s+frimi\s+account\s+(?<account>\S+)\s+at\s+(?:the\s+)?(?<merchant>.+?)\s+was\s+successful""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "debited",
                merchantPrefix = "ATM WITHDRAWAL ",
            ),
            HitSpec(
                Regex(
                    """$CURRENCY_AMOUNT\s+has\s+been\s+deposited\s+to\s+your\s+frimi\s+account\s+(?<account>\S+)""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "credited",
                merchant = "CRM Deposit",
            ),
        )

    private val liveCardPayment =
        Regex(
            """credit\s+card\s+payment\s+of\s+$CURRENCY_AMOUNT\s+for\s+card\s+ending\s+with\s+(?<account>\S+)""",
            RegexOption.IGNORE_CASE,
        )

    private val livePerformed =
        Regex(
            """(?<merchant>.+?)\s+was\s+performed\s+on\s+your\s+frimi\s+id\s+(?<account>\S+)\s+for\s+$CURRENCY_AMOUNT""",
            RegexOption.IGNORE_CASE,
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? =
        parseHits(bankCode, body, rawBody, timestamp, specs)
            ?: livePayment(body, timestamp, rawBody)
            ?: livePerformed(body, timestamp, rawBody)

    private fun livePayment(
        body: String,
        timestamp: Long,
        rawBody: String,
    ): ParsedTransaction? {
        val match = liveCardPayment.find(body) ?: return null
        return parsedFromMatch(
            ParseCall(
                bankCode = bankCode,
                match = match,
                isCard = false,
                direction = "paid",
                merchantRaw = "Card Settlement ${suffixFromAccount(match.capture("account"))}",
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
                accountSuffix = MAIN_ACCOUNT_SUFFIX,
            ),
        )
    }

    private fun livePerformed(
        body: String,
        timestamp: Long,
        rawBody: String,
    ): ParsedTransaction? {
        val match = livePerformed.find(body) ?: return null
        val merchant = match.capture("merchant")
        val incoming =
            merchant.contains("to frimi", ignoreCase = true) ||
                merchant.startsWith("money from", ignoreCase = true)
        return parsedFromMatch(
            ParseCall(
                bankCode = bankCode,
                match = match,
                isCard = false,
                direction = if (incoming) "credited" else "debited",
                merchantRaw = merchant,
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
            ),
        )
    }
}
