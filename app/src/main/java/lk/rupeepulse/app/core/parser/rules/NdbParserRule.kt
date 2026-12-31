package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object NdbParserRule : BankParserRule {
    override val bankCode: String = BankCodes.NDB

    private val specs =
        listOf(
            HitSpec(
                Regex(
                    """card\s+(?<account>\S+)\s+(?<direction>debited|credited)\s+$CURRENCY_AMOUNT\s+(?<merchant>.+?)\s+\d{4}-\d{2}-\d{2}""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
            ),
            HitSpec(
                Regex(
                    """payment\s+of\s+$CURRENCY_AMOUNT\s+made\s+to\s+card\s+ending\s+with\s+(?<suffix>\d{4})""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "credited",
                merchant = "Card Settlement",
            ),
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? = parseHits(bankCode, body, rawBody, timestamp, specs)
}
