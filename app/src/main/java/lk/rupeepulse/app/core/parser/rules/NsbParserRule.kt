package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object NsbParserRule : BankParserRule {
    override val bankCode: String = BankCodes.NSB

    private val specs =
        listOf(
            HitSpec(
                Regex(
                    """$CURRENCY_AMOUNT\s+(?<direction>debited|credited)\s+from\s+your\s+(?:a/c|account)\s+(?<account>\S+)\s+on\s+.+?avlbal\s+lkr\s+[0-9,.]+\.(?<merchant>.+?)(?:\.|$)""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
            ),
            HitSpec(
                Regex(
                    """$CURRENCY_AMOUNT\s+(?<direction>debited|credited)\s+from\s+your\s+(?:a/c|account)\s+(?<account>\S+)\s+on\s+.+?\.(?<merchant>.+?)(?:\.|$)""",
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
