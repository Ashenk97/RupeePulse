package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object GenericSlBankParserRule : BankParserRule {
    override val bankCode: String = BankCodes.UNKNOWN

    private val standardAccount =
        Regex(
            """a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+(?<direction>debited|credited)\s+(?:by\s+|with\s+)?(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)\s+(?:for|at|from)\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    override fun tryParse(
        body: String,
        timestamp: Long,
        senderId: String,
        rawBody: String,
    ): ParsedTransaction? {
        val resolvedBank = BankCodes.fromContext(senderId, body)
        if (resolvedBank in BankCodes.specificRuleBanks) {
            return null
        }
        val match = standardAccount.find(body) ?: return null
        val merchant = match.capture("merchant")
        return assembleTransaction(
            bankCode = resolvedBank,
            accountSuffix = match.capture("suffix"),
            isCard = mentionsCard(body),
            direction = match.capture("direction"),
            merchantRaw = merchant,
            currencyToken = match.capture("currency"),
            amountToken = match.capture("amount"),
            body = body,
            rawBody = rawBody,
            timestamp = timestamp,
        )
    }

    private fun mentionsCard(body: String): Boolean = Regex("""(?i)credit\s+card|\bcard\b""").containsMatchIn(body)
}
