package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object ComBankParserRule : BankParserRule {
    override val bankCode: String = BankCodes.COMBANK

    private val currencyAmount =
        """(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

    private val specs =
        listOf(
            HitSpec(
                Regex(
                    """your\s+a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+has\s+been\s+(?<direction>debited|credited)\s+(?:by|with)\s+$currencyAmount\s+(?:on\s+\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\s+)?(?:for|from)\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
            ),
            HitSpec(
                Regex(
                    """reversal\s+of\s+$currencyAmount\s+credited\s+to\s+card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "credited",
                merchant = "Reversal",
            ),
            HitSpec(
                Regex(
                    """purchase\s+of\s+$currencyAmount(?:\s*\([^)]*\))?\s+at\s+(?<merchant>.+?)\s+on\s+card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
            ),
            HitSpec(
                Regex(
                    """(?<![A-Za-z])card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+credited\s+with\s+$currencyAmount""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "credited",
                merchant = "Card Settlement",
            ),
            HitSpec(
                Regex(
                    """purchase\s+at\s+(?<merchant>.+?)\s+for\s+$CURRENCY_AMOUNT\s+on\s+.+?card\s+(?:ending\s+(?:with\s+)?)?#?(?<suffix>\d{4})""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
            ),
            HitSpec(
                Regex(
                    """withdrawal\s+at\s+(?<merchant>.+?)\s+for\s+$CURRENCY_AMOUNT\s+on\s+.+?card\s+(?:ending\s+)?#?(?<suffix>\d{4})""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
                merchantPrefix = "ATM WITHDRAWAL ",
            ),
            HitSpec(
                Regex(
                    """transaction\s+made\s+via\s+"?justpay"?\s+for\s+$CURRENCY_AMOUNT\s+has\s+been\s+approved""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "debited",
                merchant = "JustPay Transfer",
                accountSuffix = MAIN_ACCOUNT_SUFFIX,
            ),
            HitSpec(
                Regex(
                    """payment\s+made\s+via\s+.+?\s+for\s+$CURRENCY_AMOUNT\s+.+?card\s+ending\s+with\s+(?<suffix>\d{4})""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "credited",
                merchant = "Card Settlement",
            ),
            HitSpec(
                Regex(
                    """(?:crm|cdm)\s+deposit.+?for\s+$CURRENCY_AMOUNT.+?to(?:\s+your\s+account)?\s+(?<account>\S+)""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "credited",
                merchant = "CRM Deposit",
            ),
            HitSpec(
                Regex(
                    """debit\s+for\s+$CURRENCY_AMOUNT\s+from\s+(?<account>\d+)\s+at\s+\S+\s+at\s+(?<merchant>.+)$""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "debited",
            ),
            HitSpec(
                Regex(
                    """(?:credit|crc\s+deposit)\s+for\s+$CURRENCY_AMOUNT\s+to\s+(?<account>\d+)""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
                direction = "credited",
                merchant = "Account Credit",
            ),
            HitSpec(
                Regex(
                    """annual\s+service\s+fee\s+of\s+$CURRENCY_AMOUNT/-?\s+has\s+been\s+deducted\s+.+?card\s+ending\s+(?<suffix>\d{4})""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
                merchant = "Debit Card Annual Fee",
            ),
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? = parseHits(bankCode, body, rawBody, timestamp, specs)
}
