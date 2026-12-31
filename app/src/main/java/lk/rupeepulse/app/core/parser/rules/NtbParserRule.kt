package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object NtbParserRule : BankParserRule {
    override val bankCode: String = BankCodes.NTB

    private val currencyAmount =
        """(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

    private val specs =
        listOf(
            HitSpec(
                Regex(
                    """ntb\s+card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+purchase\s+$currencyAmount\s+at\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
            ),
            HitSpec(
                Regex(
                    """ntb:\s*a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+(?<direction>debited|credited)\s+(?:by\s+|with\s+)?$currencyAmount\s+(?:for|at|from)\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
            ),
            HitSpec(
                Regex(
                    """transaction\s+approved\s+on\s+your\s+card\s+(?<account>[0-9*x]+)\s+for\s+$CURRENCY_AMOUNT\s+at\s+(?<merchant>.+?)(?:\s+available\s+bal|\s+call|$)""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
            ),
        )

    private val liveAccountMovement =
        Regex(
            """(?<merchant>.+?)\s+was\s+performed\s+on\s+your\s+account\s+no\.\s+(?<account>\S+)\s+for\s+$CURRENCY_AMOUNT\s*(?<direction>dr|cr)""",
            RegexOption.IGNORE_CASE,
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? =
        parseHits(bankCode, body, rawBody, timestamp, specs)
            ?: liveAccount(body, timestamp, rawBody)
            ?: parseHits(
                bankCode,
                body,
                rawBody,
                timestamp,
                listOf(
                    HitSpec(
                        Regex(
                            """fund\s+transfer\s+from\s+(?<account>\S+)\s+to\s+(?<merchant>\S+)\s+for\s+$CURRENCY_AMOUNT""",
                            RegexOption.IGNORE_CASE,
                        ),
                        isCard = false,
                        direction = "debited",
                        merchantPrefix = "Fund Transfer ",
                    ),
                    HitSpec(
                        Regex(
                            """funds\s+successfully\s+transferred!\s+(?<account>\S+)\s+to\s+(?<merchant>.+?)\s+for\s+$CURRENCY_AMOUNT""",
                            RegexOption.IGNORE_CASE,
                        ),
                        isCard = false,
                        direction = "debited",
                        merchantPrefix = "Fund Transfer ",
                    ),
                ),
            )

    private fun liveAccount(
        body: String,
        timestamp: Long,
        rawBody: String,
    ): ParsedTransaction? {
        val match = liveAccountMovement.find(body) ?: return null
        val credited = match.capture("direction").equals("cr", ignoreCase = true)
        return parsedFromMatch(
            ParseCall(
                bankCode = bankCode,
                match = match,
                isCard = false,
                direction = if (credited) "credited" else "debited",
                merchantRaw = match.capture("merchant"),
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
            ),
        )
    }
}
