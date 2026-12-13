package lk.rupeepulse.app.core.database.model

data class AccountBalance(
    val accountId: Long,
    val displayName: String,
    val bankCode: String,
    val accountSuffix: String,
    val accountType: AccountType,
    val currency: String,
    val balanceCents: Long,
    val creditLimitCents: Long?,
)

data class MonthlyCashflow(
    val incomeCents: Long,
    val expenseCents: Long,
)

data class MonthlyDebit(
    val timestamp: Long,
    val amountCents: Long,
    val merchantClean: String,
    val categoryId: Long?,
    val transactionId: Long = 0,
)

data class CategorySpendSummary(
    val categoryId: Long?,
    val categoryName: String?,
    val colorHex: String?,
    val iconName: String?,
    val totalCents: Long,
)
