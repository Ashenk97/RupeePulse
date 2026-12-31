package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.parser.model.ParsedTransaction

object GenericSlBankParserRule : BankParserRule {
    override val bankCode: String = BankCodes.UNKNOWN

    private val standardAccount =
        Regex(
            """a/c\s+(?:\*{2,}|x{2,})(?<suffix>\d{4})\s+(?<direction>debited|credited)\s+(?:by\s+|with\s+)?(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)\s+(?:for|at|from)\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    private val looseDebit =
        Regex(
            """(?<direction>debited|credited)\s+(?:by\s+|with\s+)?(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)\s+(?:for|at|from)\s+(?<merchant>.+?)\.""",
            RegexOption.IGNORE_CASE,
        )

    private val extraBanks =
        setOf(
            BankCodes.CARGILLS,
            BankCodes.GENIE,
            BankCodes.HSBC,
            BankCodes.UNION,
            BankCodes.AMANA,
            BankCodes.PANASIA,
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
        val match = standardAccount.find(body)
        if (match != null) {
            return assembleTransaction(
                bankCode = resolvedBank,
                accountSuffix = match.capture("suffix"),
                isCard = mentionsCard(body),
                direction = match.capture("direction"),
                merchantRaw = match.capture("merchant"),
                currencyToken = match.capture("currency"),
                amountToken = match.capture("amount"),
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
            )
        }
        if (resolvedBank !in extraBanks) return null
        val loose = looseDebit.find(body) ?: return null
        return assembleTransaction(
            bankCode = resolvedBank,
            accountSuffix = MAIN_ACCOUNT_SUFFIX,
            isCard = mentionsCard(body),
            direction = loose.capture("direction"),
            merchantRaw = loose.capture("merchant"),
            currencyToken = loose.capture("currency"),
            amountToken = loose.capture("amount"),
            body = body,
            rawBody = rawBody,
            timestamp = timestamp,
        )
    }

    private fun mentionsCard(body: String): Boolean = Regex("""(?i)credit\s+card|\bcard\b""").containsMatchIn(body)
}
