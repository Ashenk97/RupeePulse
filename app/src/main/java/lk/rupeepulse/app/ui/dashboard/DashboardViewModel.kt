package lk.rupeepulse.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.MonthlyCashflow
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.AccountScope
import lk.rupeepulse.app.core.domain.AccountScopeHolder
import lk.rupeepulse.app.core.domain.BudgetCycleHolder
import lk.rupeepulse.app.core.domain.CategoryMonthTotal
import lk.rupeepulse.app.core.domain.CreditCycle
import lk.rupeepulse.app.core.domain.LedgerEditor
import lk.rupeepulse.app.core.domain.ManualEntry
import lk.rupeepulse.app.core.domain.MonthCategoryQuery
import lk.rupeepulse.app.core.domain.PaydayPromptStore
import lk.rupeepulse.app.core.domain.PulseQuery
import lk.rupeepulse.app.core.domain.ScopeChoice
import lk.rupeepulse.app.core.domain.TimeframeHolder
import lk.rupeepulse.app.core.domain.bounds
import lk.rupeepulse.app.core.domain.budgetCycle
import lk.rupeepulse.app.core.domain.categoryMonthTotals
import lk.rupeepulse.app.core.domain.creditCycle
import lk.rupeepulse.app.core.domain.cycleDay
import lk.rupeepulse.app.core.domain.hubBalanceCents
import lk.rupeepulse.app.core.domain.liquidDeltas
import lk.rupeepulse.app.core.domain.liquidRibbon
import lk.rupeepulse.app.core.domain.monthCashflow
import lk.rupeepulse.app.core.domain.netOfReimbursement
import lk.rupeepulse.app.core.domain.ribbonStartMillis
import lk.rupeepulse.app.core.domain.scopeChoices
import lk.rupeepulse.app.core.domain.scopeLabel
import lk.rupeepulse.app.core.domain.scopedPulse
import lk.rupeepulse.app.core.domain.statementBounds
import lk.rupeepulse.app.core.domain.transactionsInScope
import lk.rupeepulse.app.core.domain.unbilledBounds
import lk.rupeepulse.app.core.time.AppClock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.abs

data class AccountCardUi(
    val id: Long,
    val bankCode: String,
    val maskedSuffix: String,
    val balanceCents: Long,
    val syncedLabel: String,
    val accountType: AccountType = AccountType.SAVINGS,
    val cycle: CreditCycle? = null,
)

data class TransactionRowUi(
    val id: Long,
    val merchant: String,
    val accountBadge: String,
    val amountCents: Long,
    val type: TransactionType,
    val categoryIconName: String,
    val categoryColorHex: String,
)

data class DashboardUiState(
    val showPermissionCard: Boolean = false,
    val liquidCents: Long = 0,
    val creditUtilizedCents: Long = 0,
    val incomeCents: Long = 0,
    val expenseCents: Long = 0,
    val owedToMeCents: Long = 0,
    val accounts: List<AccountCardUi> = emptyList(),
    val recent: List<TransactionRowUi> = emptyList(),
    val paydayAmountCents: Long? = null,
    val pulse: List<Long> = emptyList(),
    val scopeLabel: String = "All Accounts",
    val scopeChoices: List<ScopeChoice> = emptyList(),
    val hubBalanceCents: Long = 0,
    val categoryMonths: List<CategoryMonthTotal> = emptyList(),
    val cycleLabel: String = "",
    val budgetLoadPercent: Int = 0,
)

data class MonthWindow(
    val startInclusive: Long,
    val endExclusive: Long,
)

private const val SCOPED_RECENT_LIMIT = 5
private const val STOP_TIMEOUT_MS = 5_000L

private data class LedgerSlice(
    val accounts: List<AccountEntity>,
    val cashflow: MonthlyCashflow,
    val recent: List<TransactionEntity>,
    val categories: List<CategoryEntity>,
    val owedToMeCents: Long,
    val reimbursedExpenseCents: Long,
    val reimbursementIncomeCents: Long,
    val history: List<TransactionEntity> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel
    @Inject
    constructor(
        accountDao: AccountDao,
        transactionDao: TransactionDao,
        private val categoryDao: CategoryDao,
        splitDao: SplitDao,
        private val editor: LedgerEditor,
        private val clock: AppClock,
        private val paydayStore: PaydayPromptStore,
    ) : ViewModel() {
        private val accessGranted = MutableStateFlow<Boolean?>(null)
        private val permissionDismissed = MutableStateFlow(false)
        private val accountsDao = accountDao
        private val transactionsDao = transactionDao
        private val splitsDao = splitDao

        init {
            val today = Instant.ofEpochMilli(clock.now()).atZone(clock.zone()).toLocalDate()
            TimeframeHolder.anchor(today)
        }

        private val cycles =
            accountDao.observeActiveAccounts().flatMapLatest { accounts ->
                cardCycles(accounts, transactionDao, clock)
            }

        val uiState: StateFlow<DashboardUiState> =
            TimeframeHolder.current
                .flatMapLatest { selection ->
                    val range = selection.bounds(clock.zone())
                    val window = MonthWindow(range.startInclusive, range.endExclusive)
                    dashboardFlows(window)
                }.stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = DashboardUiState(),
                )

        @Suppress("LongMethod")
        private fun dashboardFlows(window: MonthWindow) =
            combine(
                combine(
                    combine(
                        accountsDao.observeActiveAccounts(),
                        transactionsDao.observeMonthlyTotals(window.startInclusive, window.endExclusive),
                        transactionsDao.observeRecent(RECENT_LIMIT),
                        categoryDao.observeAll(),
                        transactionsDao.observeSince(
                            minOf(
                                ribbonStartMillis(clock.now(), clock.zone()),
                                window.startInclusive,
                            ),
                        ),
                    ) { accounts, cashflow, recent, categories, history ->
                        LedgerSlice(accounts, cashflow, recent, categories, 0, 0, 0, history)
                    },
                    combine(
                        splitsDao.observeTotalUnsettledCents(),
                        splitsDao.observeReimbursedExpenseCents(window.startInclusive, window.endExclusive),
                        splitsDao.observeReimbursementIncomeCents(window.startInclusive, window.endExclusive),
                    ) { owed, reimbursedExpense, reimbursementIncome ->
                        Triple(owed, reimbursedExpense, reimbursementIncome)
                    },
                ) { slice, splits ->
                    slice.copy(
                        owedToMeCents = splits.first,
                        reimbursedExpenseCents = splits.second,
                        reimbursementIncomeCents = splits.third,
                    )
                },
                cycles,
                accessGranted,
                permissionDismissed,
                combine(
                    paydayStore.prompt,
                    AccountScopeHolder.current,
                    BudgetCycleHolder.startDay,
                ) { prompt, scope, day ->
                    Triple(prompt, scope, day)
                },
            ) { slice, cycleMap, granted, dismissed, frame ->
                val (prompt, scope, cycleDay) = frame
                val zone = clock.zone()
                val today = Instant.ofEpochMilli(clock.now()).atZone(zone).toLocalDate()
                val base =
                    dashboardState(
                        accounts = slice.accounts,
                        cashflow = slice.cashflow,
                        recent = slice.recent,
                        categories = slice.categories,
                        now = clock.now(),
                        accessGranted = granted,
                        permissionDismissed = dismissed,
                        owedToMeCents = slice.owedToMeCents,
                        reimbursedExpenseCents = slice.reimbursedExpenseCents,
                        reimbursementIncomeCents = slice.reimbursementIncomeCents,
                        cycles = cycleMap,
                        paydayAmountCents = prompt?.amountCents,
                        history = slice.history,
                        zone = zone,
                    ).copy(cycleLabel = budgetCycle(today, cycleDay, zone).label)
                base.withScope(scope, slice, window, clock.now(), zone)
            }

        fun onHostResume(accessGrantedNow: Boolean) {
            accessGranted.value = accessGrantedNow
        }

        fun dismissPermissionCard() {
            permissionDismissed.value = true
        }

        fun dismissPayday() {
            viewModelScope.launch { paydayStore.dismiss() }
        }

        fun logCardPayment(
            cardId: Long,
            fromAccountId: Long,
            amountCents: Long,
        ) {
            if (amountCents <= 0L || fromAccountId == cardId) return
            viewModelScope.launch {
                editor.recordManual(
                    ManualEntry(
                        type = TransactionType.TRANSFER,
                        amountCents = amountCents,
                        merchant = "Card Settlement",
                        accountId = fromAccountId,
                        counterAccountId = cardId,
                        categoryId = categoryDao.findByName("Transfers")?.id,
                        note = null,
                        timestamp = clock.now(),
                    ),
                )
            }
        }

        private companion object {
            const val RECENT_LIMIT = 5
        }
    }

private const val PERCENT_SCALE = 100L

internal fun monthWindow(
    nowMillis: Long,
    zone: ZoneId,
): MonthWindow {
    val date = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val start =
        date
            .withDayOfMonth(1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    val end =
        date
            .plusMonths(1)
            .withDayOfMonth(1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    return MonthWindow(start, end)
}

internal fun syncedAgoLabel(
    lastSyncedAt: Long?,
    now: Long,
): String {
    if (lastSyncedAt == null) return "Not synced"
    val elapsed = (now - lastSyncedAt).coerceAtLeast(0)
    val minutes = elapsed / 60_000
    val hours = minutes / 60
    val days = hours / 24
    return when {
        minutes < 60 -> "Synced ${minutes}m ago"
        hours < 24 -> "Synced ${hours}h ago"
        else -> "Synced ${days}d ago"
    }
}

internal fun dashboardState(
    accounts: List<AccountEntity>,
    cashflow: MonthlyCashflow,
    recent: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    now: Long,
    accessGranted: Boolean?,
    permissionDismissed: Boolean,
    owedToMeCents: Long = 0,
    reimbursedExpenseCents: Long = 0,
    reimbursementIncomeCents: Long = 0,
    cycles: Map<Long, CreditCycle> = emptyMap(),
    paydayAmountCents: Long? = null,
    history: List<TransactionEntity> = emptyList(),
    zone: ZoneId = ZoneId.systemDefault(),
): DashboardUiState {
    val liquidCents =
        accounts
            .filter { it.accountType != AccountType.CREDIT_CARD }
            .sumOf { it.balanceCents }
    val creditUtilizedCents =
        accounts
            .filter { it.accountType == AccountType.CREDIT_CARD }
            .sumOf { abs(it.balanceCents) }
    val incomeCents = netOfReimbursement(cashflow.incomeCents, reimbursementIncomeCents)
    val expenseCents = netOfReimbursement(cashflow.expenseCents, reimbursedExpenseCents)
    val budgetedCents = categories.filterNot { it.isIncomeCategory }.sumOf { it.monthlyBudgetCents }
    val budgetLoadPercent =
        if (budgetedCents <= 0L) 0 else ((expenseCents * PERCENT_SCALE) / budgetedCents).toInt()
    return DashboardUiState(
        showPermissionCard = accessGranted == false && !permissionDismissed,
        liquidCents = liquidCents,
        creditUtilizedCents = creditUtilizedCents,
        incomeCents = incomeCents,
        expenseCents = expenseCents,
        owedToMeCents = owedToMeCents,
        accounts =
            accounts.map { account ->
                AccountCardUi(
                    id = account.id,
                    bankCode = account.bankCode,
                    maskedSuffix = "**${account.accountSuffix}",
                    balanceCents = account.balanceCents,
                    syncedLabel = syncedAgoLabel(account.lastSyncedAt, now),
                    accountType = account.accountType,
                    cycle = cycles[account.id],
                )
            },
        recent = toTransactionRows(recent, accounts, categories),
        paydayAmountCents = paydayAmountCents,
        pulse =
            liquidRibbon(
                nowMillis = now,
                zone = zone,
                liquidNowCents = liquidCents,
                movements = liquidDeltas(history, accounts.associate { it.id to it.accountType }),
            ),
        budgetLoadPercent = budgetLoadPercent,
    )
}

private fun DashboardUiState.withScope(
    scope: AccountScope,
    slice: LedgerSlice,
    window: MonthWindow,
    now: Long,
    zone: ZoneId,
): DashboardUiState {
    val months =
        categoryMonthTotals(
            MonthCategoryQuery(
                categories = slice.categories,
                transactions = slice.history,
                accounts = slice.accounts,
                scope = scope,
                startInclusive = window.startInclusive,
                endExclusive = window.endExclusive,
            ),
        )
    val labeled =
        copy(
            scopeLabel = scopeLabel(scope, slice.accounts),
            scopeChoices = scopeChoices(slice.accounts),
            hubBalanceCents = hubBalanceCents(scope, slice.accounts, liquidCents),
            categoryMonths = months,
        )
    val windowed =
        slice.history
            .filter { it.timestamp in window.startInclusive until window.endExclusive }
            .sortedByDescending { it.timestamp }
            .take(SCOPED_RECENT_LIMIT)
    val liveRecent = now in window.startInclusive until window.endExclusive
    if (scope is AccountScope.All) {
        return if (liveRecent) {
            labeled
        } else {
            labeled.copy(recent = toTransactionRows(windowed, slice.accounts, slice.categories))
        }
    }
    val scoped = transactionsInScope(slice.history, slice.accounts, scope)
    val flow = monthCashflow(scoped, window.startInclusive, window.endExclusive)
    val recent =
        scoped
            .filter { it.timestamp in window.startInclusive until window.endExclusive }
            .sortedByDescending { it.timestamp }
            .take(SCOPED_RECENT_LIMIT)
    return labeled.copy(
        incomeCents = flow.incomeCents,
        expenseCents = flow.expenseCents,
        pulse =
            scopedPulse(
                PulseQuery(
                    scope = scope,
                    accounts = slice.accounts,
                    transactions = slice.history,
                    nowMillis = now,
                    zone = zone,
                    liquidNowCents = liquidCents,
                ),
            ),
        recent = toTransactionRows(recent, slice.accounts, slice.categories),
    )
}

private fun cardCycles(
    accounts: List<AccountEntity>,
    transactionDao: TransactionDao,
    clock: AppClock,
) = run {
    val zone = clock.zone()
    val today = Instant.ofEpochMilli(clock.now()).atZone(zone).toLocalDate()
    val cards = accounts.filter { it.accountType == AccountType.CREDIT_CARD }
    if (cards.isEmpty()) {
        flowOf(emptyMap())
    } else {
        val flows =
            cards.map { card ->
                val statementDay = cycleDay(card.statementDayOfMonth)
                if (statementDay == null) {
                    flowOf(
                        card.id to
                            creditCycle(
                                today = today,
                                statementDay = null,
                                dueDay = card.dueDayOfMonth,
                                balanceCents = card.balanceCents,
                                creditLimitCents = card.creditLimitCents,
                                unbilledCents = 0,
                                statementBalanceCents = 0,
                            ),
                    )
                } else {
                    val unbilled = unbilledBounds(today, statementDay, zone)
                    val statement = statementBounds(today, statementDay, zone)
                    combine(
                        transactionDao.observeNetSpendCents(card.id, unbilled.startInclusive, unbilled.endExclusive),
                        transactionDao.observeNetSpendCents(card.id, statement.startInclusive, statement.endExclusive),
                    ) { unbilledCents, statementCents ->
                        card.id to
                            creditCycle(
                                today = today,
                                statementDay = statementDay,
                                dueDay = card.dueDayOfMonth,
                                balanceCents = card.balanceCents,
                                creditLimitCents = card.creditLimitCents,
                                unbilledCents = unbilledCents,
                                statementBalanceCents = statementCents,
                            )
                    }
                }
            }
        combine(flows) { pairs -> pairs.toMap() }
    }
}

fun toTransactionRows(
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
): List<TransactionRowUi> {
    val accountsById = accounts.associateBy { it.id }
    val categoriesById = categories.associateBy { it.id }
    return transactions.map { transaction ->
        val account = accountsById[transaction.accountId]
        val category = transaction.categoryId?.let { categoriesById[it] }
        TransactionRowUi(
            id = transaction.id,
            merchant = transaction.merchantClean.ifBlank { transaction.merchantRaw },
            accountBadge =
                if (account == null) {
                    "Account"
                } else {
                    "${account.bankCode} **${account.accountSuffix}"
                },
            amountCents = transaction.amountCents,
            type = transaction.type,
            categoryIconName = category?.iconName ?: "category",
            categoryColorHex = category?.colorHex ?: "#9CA3AF",
        )
    }
}
