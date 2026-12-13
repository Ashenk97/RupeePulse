package lk.rupeepulse.app.core.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.MonthlyCashflow
import lk.rupeepulse.app.core.database.model.TransactionType

sealed interface AccountScope {
    data object All : AccountScope

    data object Liquid : AccountScope

    data class Account(
        val id: Long,
    ) : AccountScope
}

/** Shared by the dashboard hub and the transaction feed. */
object AccountScopeHolder {
    private val selection = MutableStateFlow<AccountScope>(AccountScope.All)
    val current: StateFlow<AccountScope> = selection.asStateFlow()

    fun select(scope: AccountScope) {
        selection.value = scope
    }
}

data class ScopeChoice(
    val scope: AccountScope,
    val label: String,
)

data class CategoryMonthTotal(
    val categoryId: Long,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val income: Boolean,
    val expenseCents: Long,
    val incomeCents: Long,
)

data class MonthCategoryQuery(
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val accounts: List<AccountEntity>,
    val scope: AccountScope,
    val startInclusive: Long,
    val endExclusive: Long,
)

fun scopeChoices(accounts: List<AccountEntity>): List<ScopeChoice> =
    listOf(
        ScopeChoice(AccountScope.All, "All Accounts"),
        ScopeChoice(AccountScope.Liquid, "Liquid Cash Only"),
    ) + accounts.map { account -> ScopeChoice(AccountScope.Account(account.id), account.displayName) }

fun scopeLabel(
    scope: AccountScope,
    accounts: List<AccountEntity>,
): String =
    when (scope) {
        AccountScope.All -> "All Accounts"
        AccountScope.Liquid -> "Liquid Cash Only"
        is AccountScope.Account -> accounts.find { it.id == scope.id }?.displayName ?: "Account"
    }

fun hubBalanceCents(
    scope: AccountScope,
    accounts: List<AccountEntity>,
    liquidCents: Long,
): Long =
    when (scope) {
        AccountScope.All, AccountScope.Liquid -> liquidCents
        is AccountScope.Account -> accounts.find { it.id == scope.id }?.balanceCents ?: 0L
    }

fun AccountEntity.inScope(scope: AccountScope): Boolean =
    when (scope) {
        AccountScope.All -> true
        AccountScope.Liquid -> accountType != AccountType.CREDIT_CARD
        is AccountScope.Account -> id == scope.id
    }

fun transactionsInScope(
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    scope: AccountScope,
): List<TransactionEntity> {
    if (scope is AccountScope.All) return transactions
    val allowed = accounts.filter { it.inScope(scope) }.map { it.id }.toSet()
    return transactions.filter { transaction ->
        transaction.accountId in allowed || transaction.counterAccountId in allowed
    }
}

fun monthCashflow(
    transactions: List<TransactionEntity>,
    startInclusive: Long,
    endExclusive: Long,
): MonthlyCashflow {
    val month = transactions.filter { it.timestamp in startInclusive until endExclusive }
    return MonthlyCashflow(
        incomeCents = month.filter { it.type == TransactionType.CREDIT }.sumOf { it.amountCents },
        expenseCents = month.filter { it.type == TransactionType.DEBIT }.sumOf { it.amountCents },
    )
}

fun categoryMonthTotals(query: MonthCategoryQuery): List<CategoryMonthTotal> {
    val month =
        transactionsInScope(query.transactions, query.accounts, query.scope)
            .filter { it.timestamp in query.startInclusive until query.endExclusive }
    return query.categories.map { category ->
        val rows = month.filter { it.categoryId == category.id }
        CategoryMonthTotal(
            categoryId = category.id,
            name = category.name,
            iconName = category.iconName,
            colorHex = category.colorHex,
            income = category.isIncomeCategory,
            expenseCents = rows.filter { it.type == TransactionType.DEBIT }.sumOf { it.amountCents },
            incomeCents = rows.filter { it.type == TransactionType.CREDIT }.sumOf { it.amountCents },
        )
    }
}

data class PulseQuery(
    val scope: AccountScope,
    val accounts: List<AccountEntity>,
    val transactions: List<TransactionEntity>,
    val nowMillis: Long,
    val zone: java.time.ZoneId,
    val liquidNowCents: Long,
)

fun scopedPulse(query: PulseQuery): List<Long> {
    val scope = query.scope
    val accounts = query.accounts
    val transactions = query.transactions
    val nowMillis = query.nowMillis
    val zone = query.zone
    val liquidNowCents = query.liquidNowCents
    val balance =
        when (scope) {
            is AccountScope.Account -> accounts.find { it.id == scope.id }?.balanceCents ?: 0L
            else -> liquidNowCents
        }
    val movements =
        when (scope) {
            is AccountScope.Account -> accountDeltas(transactions, scope.id)
            else ->
                liquidDeltas(
                    transactionsInScope(transactions, accounts, scope),
                    accounts.associate { it.id to it.accountType },
                )
        }
    return liquidRibbon(nowMillis, zone, balance, movements)
}

private fun accountDeltas(
    transactions: List<TransactionEntity>,
    accountId: Long,
): List<LiquidMovement> =
    transactions.mapNotNull { transaction ->
        val delta =
            when {
                transaction.accountId == accountId && transaction.type == TransactionType.DEBIT ->
                    -transaction.amountCents
                transaction.accountId == accountId && transaction.type == TransactionType.CREDIT ->
                    transaction.amountCents
                transaction.accountId == accountId && transaction.type == TransactionType.TRANSFER ->
                    -transaction.amountCents
                transaction.counterAccountId == accountId && transaction.type == TransactionType.TRANSFER ->
                    transaction.amountCents
                else -> return@mapNotNull null
            }
        LiquidMovement(transaction.timestamp, delta)
    }
