package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object HnbParserRule : BankParserRule {
    override val bankCode: String = BankCodes.HNB

    private val currencyAmount =
        """(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

    private val goldenSpecs =
        listOf(
            HitSpec(
                Regex(
                    """hnb\s+card\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+auth\s+$currencyAmount\s+at\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
            ),
            HitSpec(
                Regex(
                    """hnb\s+alert:\s*a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+(?<direction>debited|credited)\s+$currencyAmount\s+at\s+(?<merchant>.+?)\.""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
            ),
            HitSpec(
                Regex(
                    """hnb\s+sms\s+alert\s+vc\s*:\s*\*+(?<suffix>\d{4})\s*:\s*(?<merchant>.+?)\s+\(apprx\)\s+$CURRENCY_AMOUNT""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = true,
                direction = "debited",
            ),
            HitSpec(
                Regex(
                    """$CURRENCY_AMOUNT\s+(?<direction>credited|debited)\s+to\s+ac\s+no:(?<account>\S+)\s+.+?reason:(?<merchant>.+?)(?:\s+bal:|$)""",
                    RegexOption.IGNORE_CASE,
                ),
                isCard = false,
            ),
        )

    private val liveCharge =
        Regex(
            """transaction\s+for\s+$CURRENCY_AMOUNT\s+has\s+been\s+(?<direction>debit(?:ed|\s+ed)|credit(?:ed|\s+ed))\s+to\s+ac\s+no:(?<account>\S+)\s+.+?remarks\s*:\s*(?<merchant>.+?)(?:\.Bal:|initiated|$)""",
            RegexOption.IGNORE_CASE,
        )

    private val livePurchaseAlert =
        Regex(
            """(?:hnb\s+sms\s+alert:\s*|transaction\s+)(?<kind>[^,]+),?\s*(?:debit\s+|credit\s+)?account:(?<account>[^,]+),location:(?<merchant>.+?),.*?amount(?:\(approx\.?\))?:(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?<currency>lkr|usd|eur|gbp)""",
            RegexOption.IGNORE_CASE,
        )

    private val livePosReceipt =
        Regex(
            """(?:hnb\s+pos\s+e-receipt|card\s+sale).+?(?:amount\s*-\s*|for\s+)$CURRENCY_AMOUNT""",
            RegexOption.IGNORE_CASE,
        )

    private val receiptAccount =
        Regex(
            """(?:ending with\)?\s+|card\s+)(?<account>[0-9x*]{4,})""",
            RegexOption.IGNORE_CASE,
        )

    private val liveReceived =
        Regex(
            """you\s+received\s+$CURRENCY_AMOUNT\s+from\s+(?<merchant>.+?)(?:\s+Do not|\s+Hot|$)""",
            RegexOption.IGNORE_CASE,
        )

    private val liveAtmWithdrawal =
        Regex(
            """hnb\s+atm\s+withdrawal\s+.+?amt\(approx\.?\):\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?<currency>lkr|rs\.?)\s+a/c:\s*(?<account>\S+)\s+.+?location:\s*(?<merchant>.+?)(?:\s+term|\s+date|$)""",
            RegexOption.IGNORE_CASE,
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? =
        parseHits(bankCode, body, rawBody, timestamp, goldenSpecs)
            ?: liveCharge(body, timestamp, rawBody)
            ?: livePurchase(body, timestamp, rawBody)
            ?: liveReceived(body, timestamp, senderId, rawBody)
            ?: liveReceipt(body, timestamp, rawBody)
            ?: parseHits(
                bankCode,
                body,
                rawBody,
                timestamp,
                listOf(
                    HitSpec(
                        liveAtmWithdrawal,
                        isCard = true,
                        direction = "debited",
                        merchantPrefix = "ATM WITHDRAWAL ",
                    ),
                ),
            )

    private fun liveCharge(
        body: String,
        timestamp: Long,
        rawBody: String,
    ): ParsedTransaction? {
        val match = liveCharge.find(body) ?: return null
        val credited = match.capture("direction").startsWith("credit", ignoreCase = true)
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

    private fun livePurchase(
        body: String,
        timestamp: Long,
        rawBody: String,
    ): ParsedTransaction? {
        val match = livePurchaseAlert.find(body) ?: return null
        val reversal = match.capture("kind").contains("REVERSAL", ignoreCase = true)
        val incoming =
            match.capture("kind").contains("TRANSFER", ignoreCase = true) &&
                body.contains("Credit account", ignoreCase = true)
        return parsedFromMatch(
            ParseCall(
                bankCode = bankCode,
                match = match,
                isCard = true,
                direction = if (reversal || incoming) "credited" else "debited",
                merchantRaw = match.capture("merchant"),
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
            ),
        )
    }

    private fun liveReceived(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? {
        val hnbSender =
            !body.contains("frimi", ignoreCase = true) &&
                (senderId.isBlank() || BankCodes.fromContext(senderId, body) == BankCodes.HNB)
        if (!hnbSender) {
            return null
        }
        return parseHits(
            bankCode,
            body,
            rawBody,
            timestamp,
            listOf(
                HitSpec(
                    liveReceived,
                    isCard = false,
                    direction = "credited",
                    accountSuffix = MAIN_ACCOUNT_SUFFIX,
                ),
            ),
        )
    }

    private fun liveReceipt(
        body: String,
        timestamp: Long,
        rawBody: String,
    ): ParsedTransaction? {
        val match = livePosReceipt.find(body) ?: return null
        return parsedFromMatch(
            ParseCall(
                bankCode = bankCode,
                match = match,
                isCard = true,
                direction = "debited",
                merchantRaw = "Card Purchase",
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
                accountSuffix = suffixFromAccount(receiptAccount.find(body)?.groupValues?.get(1)),
            ),
        )
    }
}
