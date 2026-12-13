package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.parser.model.ParsedTransaction
import lk.rupeepulse.app.core.parser.util.MoneyParser
import lk.rupeepulse.app.core.parser.util.SmsHasher

internal const val MAIN_ACCOUNT_SUFFIX: String = "MAIN"

private val reportedBalancePattern =
    Regex(
        """(?i)\b(?:(?:avl|avail(?:able)?)\s+limit|avail(?:able)?\s+bal(?:ance)?|avl\.?\s+bal(?:ance)?|bal(?:ance)?)\s*:?\s*(?:lkr|rs\.?)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
    )

private val purchaseNarrative = Regex("""(?i)\b(?:pos|purchase|atm|qr)\b""")

internal fun MatchResult.capture(name: String): String = groups[name]?.value ?: error("Missing regex group $name")

internal fun normalizeCurrency(token: String): String {
    val letters = token.uppercase().filter { it.isLetter() }
    return if (letters == "RS") "LKR" else letters
}

internal fun reportedBalanceCents(body: String): Long? {
    val amount = reportedBalancePattern.find(body)?.groupValues?.get(1) ?: return null
    return MoneyParser.toCents(amount)
}

internal fun resolveTransactionType(
    direction: String,
    narrative: String,
): TransactionType {
    val narrativeLower = narrative.lowercase()
    val directionLower = direction.lowercase()
    val purchase = purchaseNarrative.containsMatchIn(narrativeLower)
    val transfer = listOf("transfer", "ceft", "vishwa").any { it in narrativeLower }
    if (transfer && !purchase) {
        return TransactionType.TRANSFER
    }
    val incoming = directionLower == "received" || directionLower.startsWith("credit")
    return if (incoming) TransactionType.CREDIT else TransactionType.DEBIT
}

internal fun assembleTransaction(
    bankCode: String,
    accountSuffix: String,
    isCard: Boolean,
    direction: String,
    merchantRaw: String,
    currencyToken: String,
    amountToken: String,
    body: String,
    rawBody: String,
    timestamp: Long,
): ParsedTransaction {
    val merchant = merchantRaw.trim()
    val type = resolveTransactionType(direction, merchant)
    val amountCents = MoneyParser.toCents(amountToken)
    return ParsedTransaction(
        bankCode = bankCode,
        accountSuffix = accountSuffix,
        accountTypeHint = if (isCard) AccountType.CREDIT_CARD else AccountType.SAVINGS,
        type = type,
        amountCents = amountCents,
        currency = normalizeCurrency(currencyToken),
        merchantRaw = merchant,
        reportedBalanceCents = reportedBalanceCents(body),
        smsHash = SmsHasher.hash(bankCode, accountSuffix, type, amountCents, timestamp),
        rawBody = rawBody,
        timestamp = timestamp,
    )
}
