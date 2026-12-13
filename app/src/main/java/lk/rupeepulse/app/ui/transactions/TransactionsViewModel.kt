package lk.rupeepulse.app.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.AccountScope
import lk.rupeepulse.app.core.domain.AccountScopeHolder
import lk.rupeepulse.app.core.domain.LedgerEditor
import lk.rupeepulse.app.core.domain.TimeframeHolder
import lk.rupeepulse.app.core.domain.bounds
import lk.rupeepulse.app.core.domain.hasTag
import lk.rupeepulse.app.core.domain.parseTags
import lk.rupeepulse.app.core.domain.scopeLabel
import lk.rupeepulse.app.core.domain.search.NaturalQueryParser
import lk.rupeepulse.app.core.domain.search.TransactionFilter
import lk.rupeepulse.app.core.security.BackupExportManager
import lk.rupeepulse.app.core.security.TransactionExportFilter
import lk.rupeepulse.app.core.time.AppClock
import lk.rupeepulse.app.ui.dashboard.TransactionRowUi
import lk.rupeepulse.app.ui.dashboard.toTransactionRows
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

enum class TxKind { ALL, EXPENSES, INCOME, TRANSFERS }

data class AccountOption(
    val id: Long?,
    val label: String,
    val liquidOnly: Boolean = false,
)

data class TransactionsFilter(
    val query: String = "",
    val kind: TxKind = TxKind.ALL,
    val accountId: Long? = null,
    val liquidOnly: Boolean = false,
    val month: YearMonth,
    val rangeStart: Long? = null,
    val rangeEnd: Long? = null,
    val tag: String? = null,
)

sealed interface LedgerLine {
    val key: String

    data class Header(
        val title: String,
        val netSpendCents: Long,
        override val key: String,
    ) : LedgerLine

    data class Item(
        val row: TransactionRowUi,
        override val key: String,
    ) : LedgerLine
}

data class TransactionsUiState(
    val query: String = "",
    val kind: TxKind = TxKind.ALL,
    val accountId: Long? = null,
    val accountLabel: String = "All accounts",
    val monthLabel: String = "",
    val accounts: List<AccountOption> = emptyList(),
    val lines: List<LedgerLine> = emptyList(),
    val empty: Boolean = true,
    val undoToken: Int = 0,
    val pills: List<String> = emptyList(),
    val filteredTotalCents: Long = 0,
    val showFilteredTotal: Boolean = false,
    val tags: List<String> = emptyList(),
    val selectedTag: String? = null,
    val tagSpendCents: Long = 0,
)

@HiltViewModel
class TransactionsViewModel
    @Inject
    constructor(
        transactionDao: TransactionDao,
        accountDao: AccountDao,
        categoryDao: CategoryDao,
        merchantRuleDao: MerchantRuleDao,
        private val editor: LedgerEditor,
        private val backup: BackupExportManager,
        private val clock: AppClock,
    ) : ViewModel() {
        private val filter = MutableStateFlow(TransactionsFilter(month = YearMonth.now(clock.zone())))
        private val undoToken = MutableStateFlow(0)
        private var pendingUndo: TransactionEntity? = null

        init {
            val today = Instant.ofEpochMilli(clock.now()).atZone(clock.zone()).toLocalDate()
            TimeframeHolder.anchor(today)
        }

        val uiState: StateFlow<TransactionsUiState> =
            combine(
                combine(
                    transactionDao.observeAll(),
                    accountDao.observeActiveAccounts(),
                    categoryDao.observeAll(),
                    merchantRuleDao.observeAll(),
                ) { transactions, accounts, categories, rules ->
                    LedgerInputs(transactions, accounts, categories, rules.map { it.keyword })
                },
                filter,
                undoToken,
                AccountScopeHolder.current,
                TimeframeHolder.current,
            ) { inputs, current, token, scope, selection ->
                val zone = clock.zone()
                val today = Instant.ofEpochMilli(clock.now()).atZone(zone).toLocalDate()
                val range = selection.bounds(zone)
                val scoped =
                    current.copy(
                        accountId = (scope as? AccountScope.Account)?.id,
                        liquidOnly = scope is AccountScope.Liquid,
                        rangeStart = range.startInclusive,
                        rangeEnd = range.endExclusive,
                    )
                val parsed =
                    smartQuery(
                        scoped.query,
                        today,
                        clock.zone(),
                        inputs.categories,
                        inputs.transactions,
                        inputs.ruleKeywords,
                    )
                val lines =
                    ledgerLines(
                        transactions = inputs.transactions,
                        accounts = inputs.accounts,
                        categories = inputs.categories,
                        filter = scoped,
                        zone = zone,
                        today = today,
                        ruleKeywords = inputs.ruleKeywords,
                    )
                val visibleAmounts = lines.filterIsInstance<LedgerLine.Item>().sumOf { it.row.amountCents }
                TransactionsUiState(
                    query = scoped.query,
                    kind = scoped.kind,
                    accountId = scoped.accountId,
                    accountLabel = scopeLabel(scope, inputs.accounts),
                    monthLabel = range.label,
                    accounts =
                        listOf(
                            AccountOption(null, "All Accounts"),
                            AccountOption(null, "Liquid Cash Only", liquidOnly = true),
                        ) +
                            inputs.accounts.map {
                                AccountOption(it.id, it.displayName)
                            },
                    lines = lines,
                    empty = lines.none { it is LedgerLine.Item },
                    undoToken = token,
                    pills = parsed.labels,
                    filteredTotalCents = visibleAmounts,
                    showFilteredTotal = current.query.isNotBlank() || scoped.tag != null,
                    tags =
                        inputs.transactions
                            .flatMap { parseTags(it.tagsCsv) }
                            .distinct()
                            .sorted(),
                    selectedTag = scoped.tag,
                    tagSpendCents =
                        lines
                            .filterIsInstance<LedgerLine.Item>()
                            .filter { it.row.type == TransactionType.DEBIT }
                            .sumOf { it.row.amountCents },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionsUiState())

        fun setQuery(query: String) {
            filter.update { it.copy(query = query) }
        }

        fun setTag(tag: String) {
            filter.update { current -> current.copy(tag = if (current.tag == tag) null else tag) }
        }

        fun setKind(kind: TxKind) {
            filter.update { it.copy(kind = kind) }
        }

        fun setAccount(accountId: Long?) {
            selectScope(if (accountId == null) AccountScope.All else AccountScope.Account(accountId))
        }

        fun selectScope(scope: AccountScope) {
            AccountScopeHolder.select(scope)
        }

        fun shiftMonth(delta: Int) {
            TimeframeHolder.step(delta)
        }

        fun delete(id: Long) {
            viewModelScope.launch {
                val removed = editor.deleteForUndo(id) ?: return@launch
                pendingUndo = removed
                undoToken.update { it + 1 }
            }
        }

        fun undo() {
            val entity = pendingUndo ?: return
            pendingUndo = null
            viewModelScope.launch { editor.restore(entity) }
        }

        suspend fun exportFilteredCsv(): String {
            val current = filter.value
            val zone = clock.zone()
            val today = Instant.ofEpochMilli(clock.now()).atZone(zone).toLocalDate()
            val parsed = smartQuery(current.query, today, zone, emptyList(), emptyList(), emptyList())
            val range = TimeframeHolder.current.value.bounds(zone)
            val start = parsed.startInclusive ?: range.startInclusive
            val end = parsed.endExclusive ?: range.endExclusive
            val needle = listOfNotNull(parsed.merchantKeyword, parsed.freeText).joinToString(" ")
            return backup.exportCsv(
                TransactionExportFilter(
                    query = needle,
                    type =
                        parsed.type ?: when (current.kind) {
                            TxKind.ALL -> null
                            TxKind.EXPENSES -> TransactionType.DEBIT
                            TxKind.INCOME -> TransactionType.CREDIT
                            TxKind.TRANSFERS -> TransactionType.TRANSFER
                        },
                    accountId = (AccountScopeHolder.current.value as? AccountScope.Account)?.id,
                    startInclusive = start,
                    endExclusive = end,
                ),
            )
        }
    }

internal fun ledgerLines(
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    filter: TransactionsFilter,
    zone: ZoneId,
    today: LocalDate,
    ruleKeywords: List<String> = emptyList(),
): List<LedgerLine> {
    val parsed = smartQuery(filter.query, today, zone, categories, transactions, ruleKeywords)
    val monthStart =
        filter.month
            .atDay(1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    val monthEnd =
        filter.month
            .plusMonths(1)
            .atDay(1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    val start = parsed.startInclusive ?: filter.rangeStart ?: monthStart
    val end = parsed.endExclusive ?: filter.rangeEnd ?: monthEnd
    val visible =
        transactions.filter { transaction ->
            transaction.timestamp in start until end &&
                matchesAccount(transaction, filter, accounts) &&
                matchesKind(transaction.type, filter.kind) &&
                matchesSmart(transaction, categories, parsed) &&
                matchesTag(transaction, filter.tag)
        }
    val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)
    return visible
        .groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }
        .entries
        .sortedByDescending { it.key }
        .flatMap { (date, dayTransactions) ->
            val ordered = dayTransactions.sortedByDescending { it.timestamp }
            val debit = ordered.filter { it.type == TransactionType.DEBIT }.sumOf { it.amountCents }
            val credit = ordered.filter { it.type == TransactionType.CREDIT }.sumOf { it.amountCents }
            val header =
                when (date) {
                    today -> "Today"
                    today.minusDays(1) -> "Yesterday"
                    else -> date.format(dayFormat)
                }
            listOf(
                LedgerLine.Header(
                    title = header,
                    netSpendCents = debit - credit,
                    key = "day-$date",
                ),
            ) +
                toTransactionRows(ordered, accounts, categories).map { row ->
                    LedgerLine.Item(row = row, key = "tx-${row.id}")
                }
        }
}

private fun matchesAccount(
    transaction: TransactionEntity,
    filter: TransactionsFilter,
    accounts: List<AccountEntity>,
): Boolean {
    if (filter.liquidOnly) {
        val involved = listOfNotNull(transaction.accountId, transaction.counterAccountId)
        return involved.any { id ->
            accounts.find { it.id == id }?.accountType != AccountType.CREDIT_CARD
        }
    }
    val accountId = filter.accountId
    return accountId == null || transaction.accountId == accountId || transaction.counterAccountId == accountId
}

private fun matchesKind(
    type: TransactionType,
    kind: TxKind,
): Boolean =
    when (kind) {
        TxKind.ALL -> true
        TxKind.EXPENSES -> type == TransactionType.DEBIT
        TxKind.INCOME -> type == TransactionType.CREDIT
        TxKind.TRANSFERS -> type == TransactionType.TRANSFER
    }

private fun matchesSmart(
    transaction: TransactionEntity,
    categories: List<CategoryEntity>,
    parsed: TransactionFilter,
): Boolean {
    if (parsed.type != null && transaction.type != parsed.type) return false
    val minimum = parsed.minimumExclusiveCents
    if (minimum != null && transaction.amountCents <= minimum) return false
    val maximum = parsed.maximumExclusiveCents
    if (maximum != null && transaction.amountCents >= maximum) return false
    if (parsed.categoryName != null) {
        val name = categories.find { it.id == transaction.categoryId }?.name
        if (name == null || !name.equals(parsed.categoryName, ignoreCase = true)) return false
    }
    val keyword = parsed.merchantKeyword
    if (keyword != null &&
        !transaction.merchantClean.contains(keyword, ignoreCase = true) &&
        !transaction.merchantRaw.contains(keyword, ignoreCase = true)
    ) {
        return false
    }
    return matchesQuery(transaction, parsed.freeText.orEmpty())
}

internal fun smartQuery(
    query: String,
    today: LocalDate,
    zone: ZoneId,
    categories: List<CategoryEntity>,
    transactions: List<TransactionEntity>,
    ruleKeywords: List<String>,
): TransactionFilter =
    NaturalQueryParser.parse(
        raw = query,
        today = today,
        zone = zone,
        categoryNames = categories.map { it.name },
        merchantKeywords =
            (ruleKeywords + transactions.map { it.merchantClean })
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct(),
    )

private data class LedgerInputs(
    val transactions: List<TransactionEntity>,
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val ruleKeywords: List<String>,
)

private fun matchesQuery(
    transaction: TransactionEntity,
    needle: String,
): Boolean {
    if (needle.isEmpty()) return true
    return transaction.merchantClean.contains(needle, ignoreCase = true) ||
        transaction.merchantRaw.contains(needle, ignoreCase = true) ||
        transaction.note?.contains(needle, ignoreCase = true) == true ||
        transaction.tagsCsv?.contains(needle, ignoreCase = true) == true
}

private fun matchesTag(
    transaction: TransactionEntity,
    tag: String?,
): Boolean = tag == null || hasTag(transaction.tagsCsv, tag)
