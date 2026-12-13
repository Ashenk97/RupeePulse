package lk.rupeepulse.app.core.parser.model

import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionType

data class ParsedTransaction(
    val bankCode: String,
    val accountSuffix: String,
    val accountTypeHint: AccountType,
    val type: TransactionType,
    val amountCents: Long,
    val currency: String = "LKR",
    val merchantRaw: String,
    val reportedBalanceCents: Long?,
    val smsHash: String,
    val rawBody: String,
    val timestamp: Long,
)
