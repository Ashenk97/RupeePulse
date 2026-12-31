package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object DfccParserRule : BankParserRule {
    override val bankCode: String = BankCodes.DFCC

    private val specs =
        listOf(
            HitSpec(
                Regex(
                    """(?:a/c(?:\s+no)?|account):?\s*(?<account>\S+)\s+is\s+(?<direction>debited|credited)\s+with\s+$CURRENCY_AMOUNT\s+on\s+.+?\s+ref:?\s*(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
            ),
            HitSpec(
                Regex(
                    """alert\s+cr\s+card:\s*(?<merchant>.+?)\s+card\s*\*+(?<suffix>\d{4})\s+(?<direction>debited|credited)\s+$CURRENCY_AMOUNT""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
            ),
            HitSpec(
                Regex(
                    """successfully\s+transferred\s+$CURRENCY_AMOUNT\s+from\s+.+?\s+to\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "debited",
                merchantPrefix = "Transfer ",
                accountSuffix = MAIN_ACCOUNT_SUFFIX,
            ),
            HitSpec(
                Regex(
                    """successfully\s+made\s+a\s+payment\s+of\s+$CURRENCY_AMOUNT\s+to\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "debited",
                accountSuffix = MAIN_ACCOUNT_SUFFIX,
            ),
            HitSpec(
                Regex(
                    """transaction\s+with\s+card\s+(?<account>\S+)\s+for\s+$CURRENCY_AMOUNT\s+credited\s+at\s+(?<merchant>.+?)\s+has\s+been\s+settled""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "credited",
            ),
            HitSpec(
                Regex(
                    """reversal\s+alert\s+cr\s+card:\s*(?<merchant>.+?)\s+card\s*\*+(?<suffix>\d{4})\s+$CURRENCY_AMOUNT\s+has\s+been\s+reversed""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "credited",
                merchantPrefix = "Reversal ",
            ),
            HitSpec(
                Regex(
                    """a/c\s+no\s+(?<account>\S+)\s+is\s+successfully\s+credited\s+with\s+$CURRENCY_AMOUNT""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "credited",
                merchant = "CEFT CREDIT",
            ),
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? = parseHits(bankCode, body, rawBody, timestamp, specs)
}
