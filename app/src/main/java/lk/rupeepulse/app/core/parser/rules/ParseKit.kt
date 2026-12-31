package lk.rupeepulse.app.core.parser.rules

import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.parser.model.ParsedTransaction
import lk.rupeepulse.app.core.parser.util.MoneyParser
import lk.rupeepulse.app.core.parser.util.SmsFingerprint
import lk.rupeepulse.app.core.parser.util.SmsHasher

internal const val MAIN_ACCOUNT_SUFFIX: String = "MAIN"
internal const val ACCOUNT_SUFFIX_DIGITS: Int = 4
internal const val CURRENCY_AMOUNT: String =
    """(?<currency>lkr|rs\.?|usd|eur|gbp|sgd|aud)\s*(?<amount>[0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

private val labeledBalancePattern =
    Regex(
        """(?i)(?:(?:avl|avail(?:able)?|av)\.?\s*bal(?:ance)?|avlbal|avbal|av_bal|(?:your\s+)?bal(?:ance)?(?:\s+is)?|current\s+bal(?:ance)?)\s*:?\s*(?:lkr|rs\.?)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
    )

private val unlabeledLkrBalancePattern =
    Regex(
        """(?i)(?:(?:avl|avail(?:able)?|av)\.?\s*bal(?:ance)?|avlbal|avbal)\s*:?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?:\s*(?:lkr|rs\.?))?""",
    )

private val trailingBalanceCurrency =
    Regex(
        """(?i)(?:avl|avail(?:able)?)\s+bal(?:ance)?\s*:?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:lkr|rs\.?)""",
    )

private val purchaseNarrative = Regex("""(?i)\b(?:pos|purchase|atm|qr)\b""")

private val debitCardNarrative = Regex("""(?i)\bdebit\s+card\b""")

private val transferNarrative =
    listOf("transfer", "ceft", "vishwa", "justpay", "lpay", "tfr")

internal fun MatchResult.capture(name: String): String = groups[name]?.value ?: error("Missing regex group $name")

internal fun MatchResult.optional(name: String): String? =
    try {
        groups[name]?.value
    } catch (_: IllegalArgumentException) {
        null
    }

internal fun normalizeCurrency(token: String): String {
    val letters = token.uppercase().filter { it.isLetter() }
    return if (letters == "RS") "LKR" else letters
}

internal fun suffixFromAccount(raw: String?): String {
    val source = raw?.takeIf { it.isNotBlank() } ?: return MAIN_ACCOUNT_SUFFIX
    val trailingDigits = source.takeLastWhile { it.isDigit() }
    val chosen =
        when {
            trailingDigits.length >= ACCOUNT_SUFFIX_DIGITS -> trailingDigits.takeLast(ACCOUNT_SUFFIX_DIGITS)
            trailingDigits.isNotEmpty() -> trailingDigits
            else -> source.filter { it.isDigit() }
        }
    return when {
        chosen.length >= ACCOUNT_SUFFIX_DIGITS -> chosen.takeLast(ACCOUNT_SUFFIX_DIGITS)
        chosen.isNotEmpty() -> chosen
        else -> MAIN_ACCOUNT_SUFFIX
    }
}

internal fun reportedBalanceCents(body: String): Long? {
    val amount =
        labeledBalancePattern.find(body)?.groupValues?.get(1)
            ?: trailingBalanceCurrency.find(body)?.groupValues?.get(1)
            ?: unlabeledLkrBalancePattern.find(body)?.groupValues?.get(1)
            ?: return null
    return MoneyParser.toCents(amount)
}

internal fun resolveTransactionType(
    direction: String,
    narrative: String,
): TransactionType {
    val narrativeLower = narrative.lowercase()
    val directionLower = direction.lowercase()
    val purchase = purchaseNarrative.containsMatchIn(narrativeLower)
    val transfer = transferNarrative.any { it in narrativeLower }
    val fee = "fee" in narrativeLower
    if (transfer && !purchase && !fee) {
        return TransactionType.TRANSFER
    }
    val incoming =
        directionLower == "received" ||
            directionLower.startsWith("credit") ||
            directionLower == "cr"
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
    val merchant = merchantRaw.trim().trimEnd('.', ',')
    val type = resolveTransactionType(direction, merchant)
    val amountCents = MoneyParser.toCents(amountToken)
    val suffix = accountSuffix.ifBlank { MAIN_ACCOUNT_SUFFIX }
    val debitCard = debitCardNarrative.containsMatchIn(rawBody) || debitCardNarrative.containsMatchIn(body)
    return ParsedTransaction(
        bankCode = bankCode,
        accountSuffix = suffix,
        accountTypeHint = if (isCard && !debitCard) AccountType.CREDIT_CARD else AccountType.SAVINGS,
        type = type,
        amountCents = amountCents,
        currency = normalizeCurrency(currencyToken),
        merchantRaw = merchant,
        reportedBalanceCents = reportedBalanceCents(body),
        smsHash =
            SmsHasher.hash(
                SmsFingerprint(bankCode, suffix, type, amountCents, timestamp, merchant),
            ),
        rawBody = rawBody,
        timestamp = timestamp,
    )
}

internal data class ParseCall(
    val bankCode: String,
    val match: MatchResult,
    val isCard: Boolean,
    val direction: String,
    val merchantRaw: String,
    val body: String,
    val rawBody: String,
    val timestamp: Long,
    val accountSuffix: String =
        match.optional("suffix")
            ?: suffixFromAccount(match.optional("account")),
    val currencyToken: String = match.optional("currency") ?: "LKR",
)

internal data class HitSpec(
    val regex: Regex,
    val isCard: Boolean,
    val direction: String? = null,
    val merchant: String? = null,
    val merchantPrefix: String = "",
    val accountSuffix: String? = null,
)

internal fun parsedFromMatch(call: ParseCall): ParsedTransaction =
    assembleTransaction(
        bankCode = call.bankCode,
        accountSuffix = call.accountSuffix,
        isCard = call.isCard,
        direction = call.direction,
        merchantRaw = call.merchantRaw,
        currencyToken = call.currencyToken,
        amountToken = call.match.capture("amount"),
        body = call.body,
        rawBody = call.rawBody,
        timestamp = call.timestamp,
    )

internal fun parseHits(
    bankCode: String,
    body: String,
    rawBody: String,
    timestamp: Long,
    specs: List<HitSpec>,
): ParsedTransaction? {
    for (spec in specs) {
        val match = spec.regex.find(body) ?: continue
        val captured = match.optional("merchant").orEmpty()
        val merchant = spec.merchant ?: spec.merchantPrefix + captured
        val direction = spec.direction ?: match.optional("direction") ?: "debited"
        return parsedFromMatch(
            ParseCall(
                bankCode = bankCode,
                match = match,
                isCard = spec.isCard,
                direction = direction,
                merchantRaw = merchant.trim(),
                body = body,
                rawBody = rawBody,
                timestamp = timestamp,
                accountSuffix =
                    spec.accountSuffix
                        ?: match.optional("suffix")
                        ?: suffixFromAccount(match.optional("account")),
            ),
        )
    }
    return null
}
