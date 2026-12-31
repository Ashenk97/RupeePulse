package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object SeylanParserRule : BankParserRule {
    override val bankCode: String = BankCodes.SEYLAN

    private val currencyAmount =
        """(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

    private val specs =
        listOf(
            HitSpec(
                Regex(
                    """seylan\s+card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+purchase\s+of\s+$currencyAmount\s+at\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
            ),
            HitSpec(
                Regex(
                    """seylan:\s*qr\s+payment\s+of\s+$currencyAmount\s+to\s+(?<merchant>.+?)\s+from\s+a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "debited",
            ),
            HitSpec(
                Regex(
                    """seylan\s+bank:\s*a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+(?<direction>debited|credited)\s+(?:by\s+|with\s+)?$currencyAmount\s+(?:at|for|from)\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
            ),
            HitSpec(
                Regex(
                    """seylan\s+card\s*\.{2,}(?<suffix>\d{4})\s+debit\s+txn\s+\d+\s+of\s+$CURRENCY_AMOUNT\s+(?:done\s+)?on\s+.+?\s+at\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
            ),
            HitSpec(
                Regex(
                    """seylan\s+card\s+\.{2,}(?<suffix>\d{4})\s+was\s+credited\s+$CURRENCY_AMOUNT\s+on\s+.+?\s+at\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "credited",
            ),
            HitSpec(
                Regex(
                    """your\s+account\s+(?<account>\S+)\s+was\s+(?<direction>credited|debited)\s+(?:by\s+)?$CURRENCY_AMOUNT\s+(?<merchant>.+?)\s+on\s+""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
            ),
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? = parseHits(bankCode, body, rawBody, timestamp, specs)
}
