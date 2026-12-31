package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object PeoplesParserRule : BankParserRule {
    override val bankCode: String = BankCodes.PEOPLES

    private val specs =
        listOf(
            HitSpec(
                Regex(
                    """your\s+a/c\s+\(?(?<account>[0-9*\-x]+)\)?\s+has\s+been\s+(?<direction>debited|credited)(?:\s+\(reversal\))?\s+by\s+$CURRENCY_AMOUNT\s*\((?<merchant>.+?)\)""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
            ),
            HitSpec(
                Regex(
                    """fund\s+transfer\s+successful\.\s+$CURRENCY_AMOUNT\s+to\s+(?<merchant>.+?)\s+account\s+\S+""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "debited",
                merchantPrefix = "Fund Transfer ",
                accountSuffix = MAIN_ACCOUNT_SUFFIX,
            ),
            HitSpec(
                Regex(
                    """peoples\s+card:\s*\[(?<account>[^\]]+)\]\s+your\s+payment\s+received\.\s+$CURRENCY_AMOUNT""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "credited",
                merchant = "Card Settlement",
            ),
            HitSpec(
                Regex(
                    """lankapay\s+transfer\s+of\s+$CURRENCY_AMOUNT\s+to\s+your\s+a/c\s+(?<account>\S+)""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "credited",
                merchant = "LankaPay Transfer",
            ),
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? = parseHits(bankCode, body, rawBody, timestamp, specs)
}
