package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object StanChartParserRule : BankParserRule {
    override val bankCode: String = BankCodes.STANCHART

    private val specs =
        listOf(
            HitSpec(
                Regex(
                    """credit\s+card\s+payment\s+of\s+$CURRENCY_AMOUNT""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "credited",
                merchant = "Card Settlement",
                accountSuffix = MAIN_ACCOUNT_SUFFIX,
            ),
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? = parseHits(bankCode, body, rawBody, timestamp, specs)
}
