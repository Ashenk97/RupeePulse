package lk.rupeepulse.app.core.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.dao.RecurringItemDao
import lk.rupeepulse.app.core.database.dao.SavingsGoalDao
import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import lk.rupeepulse.app.core.database.entity.RecurringItemEntity
import lk.rupeepulse.app.core.database.entity.SavingsGoalEntity
import lk.rupeepulse.app.core.database.entity.SplitEntryEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.ExchangeRateStore
import lk.rupeepulse.app.core.domain.TransactionRunner
import lk.rupeepulse.app.core.time.AppClock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

const val BACKUP_VERSION: Int = 2

data class TransactionExportFilter(
    val query: String = "",
    val type: TransactionType? = null,
    val accountId: Long? = null,
    val startInclusive: Long? = null,
    val endExclusive: Long? = null,
)

class BackupFormatException(
    message: String,
) : IllegalArgumentException(message)

@Serializable
data class LedgerBackup(
    val version: Int,
    val exportedAt: Long,
    val accounts: List<BackupAccount>,
    val categories: List<BackupCategory>,
    val merchantRules: List<BackupRule>,
    val transactions: List<BackupTransaction>,
    val recurringItems: List<BackupRecurring> = emptyList(),
    val splits: List<BackupSplit> = emptyList(),
    val goals: List<BackupGoal> = emptyList(),
    val fxRates: Map<String, String> = emptyMap(),
)

@Serializable
data class BackupAccount(
    val id: Long,
    val bankCode: String,
    val displayName: String,
    val accountSuffix: String,
    val accountType: String,
    val currency: String = "LKR",
    val balanceCents: Long,
    val creditLimitCents: Long? = null,
    val lastSyncedAt: Long? = null,
    val isArchived: Boolean = false,
    val statementDayOfMonth: Int? = null,
    val dueDayOfMonth: Int? = null,
)

@Serializable
data class BackupCategory(
    val id: Long,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val monthlyBudgetCents: Long,
    val isIncomeCategory: Boolean,
    val isPaused: Boolean = false,
)

@Serializable
data class BackupRule(
    val id: Long,
    val keyword: String,
    val cleanName: String,
    val categoryId: Long,
    val isUserOverride: Boolean,
)

@Serializable
data class BackupTransaction(
    val id: Long,
    val accountId: Long,
    val categoryId: Long? = null,
    val type: String,
    val amountCents: Long,
    val originalCurrency: String,
    val originalAmountCents: Long? = null,
    val merchantRaw: String,
    val merchantClean: String,
    val note: String? = null,
    val reportedBalanceCents: Long? = null,
    val smsHash: String? = null,
    val source: String,
    val timestamp: Long,
    val rawBody: String? = null,
    val counterAccountId: Long? = null,
    val receiptImagePath: String? = null,
    val linkedTransferId: Long? = null,
    val tagsCsv: String? = null,
    val excludedFromBudget: Boolean = false,
)

@Serializable
data class BackupRecurring(
    val id: Long,
    val merchantClean: String,
    val merchantKeyword: String,
    val accountId: Long,
    val categoryId: Long? = null,
    val expectedAmountCents: Long,
    val billingCycleDays: Int = 30,
    val lastPaidTimestamp: Long,
    val nextDueTimestamp: Long,
    val isAutoDetected: Boolean,
    val isActive: Boolean,
    val remainingInstallments: Int? = null,
    val reminderLeadDays: Int = 2,
    val trialEndsAt: Long? = null,
)

@Serializable
data class BackupSplit(
    val id: Long,
    val transactionId: Long,
    val personName: String,
    val owedAmountCents: Long,
    val isSettled: Boolean = false,
    val settledTransactionId: Long? = null,
    val settledAt: Long? = null,
)

@Serializable
data class BackupGoal(
    val id: Long,
    val title: String,
    val iconName: String,
    val colorHex: String,
    val targetAmountCents: Long,
    val savedAmountCents: Long,
    val targetDateMillis: Long? = null,
    val linkedAccountId: Long? = null,
)

data class BackupStores
    @Inject
    constructor(
        val accountDao: AccountDao,
        val categoryDao: CategoryDao,
        val merchantRuleDao: MerchantRuleDao,
        val transactionDao: TransactionDao,
        val recurringItemDao: RecurringItemDao,
        val splitDao: SplitDao,
        val savingsGoalDao: SavingsGoalDao,
        val exchangeRateStore: ExchangeRateStore,
    )

@Singleton
class BackupExportManager
    @Inject
    constructor(
        private val stores: BackupStores,
        private val transactionRunner: TransactionRunner,
        private val clock: AppClock,
    ) {
        private val accountDao get() = stores.accountDao
        private val categoryDao get() = stores.categoryDao
        private val merchantRuleDao get() = stores.merchantRuleDao
        private val transactionDao get() = stores.transactionDao
        private val recurringItemDao get() = stores.recurringItemDao
        private val splitDao get() = stores.splitDao
        private val savingsGoalDao get() = stores.savingsGoalDao
        private val exchangeRateStore get() = stores.exchangeRateStore

        suspend fun exportCsv(filter: TransactionExportFilter = TransactionExportFilter()): String {
            val accounts = accountDao.getAll().associateBy { it.id }
            val categories = categoryDao.getAll().associateBy { it.id }
            val rows = selectTransactions(transactionDao.getAll(), filter)
            return transactionsToCsv(rows, accounts, categories, clock.zone())
        }

        suspend fun exportBackup(): String {
            val backup =
                LedgerBackup(
                    version = BACKUP_VERSION,
                    exportedAt = clock.now(),
                    accounts = accountDao.getAll().map { it.toBackup() },
                    categories = categoryDao.getAll().map { it.toBackup() },
                    merchantRules = merchantRuleDao.getAll().map { it.toBackup() },
                    transactions = transactionDao.getAll().map { it.toBackup() },
                    recurringItems = recurringItemDao.getAll().map { it.toBackup() },
                    splits = splitDao.getAll().map { it.toBackup() },
                    goals = savingsGoalDao.getAll().map { it.toBackup() },
                    fxRates = exchangeRateStore.snapshot(),
                )
            return json.encodeToString(LedgerBackup.serializer(), backup)
        }

        suspend fun restore(raw: String) {
            val backup = decodeBackup(raw)
            transactionRunner.inTransaction {
                splitDao.deleteAll()
                savingsGoalDao.deleteAll()
                recurringItemDao.deleteAll()
                transactionDao.deleteAll()
                merchantRuleDao.deleteAll()
                accountDao.deleteAll()
                categoryDao.deleteAll()
                backup.categories.forEach { categoryDao.insert(it.toEntity()) }
                backup.accounts.forEach { accountDao.insert(it.toEntity()) }
                backup.merchantRules.forEach { merchantRuleDao.insert(it.toEntity()) }
                backup.transactions.forEach { transactionDao.insert(it.toEntity()) }
                backup.recurringItems.forEach { recurringItemDao.insert(it.toEntity()) }
                backup.splits.forEach { splitDao.insert(it.toEntity()) }
                backup.goals.forEach { savingsGoalDao.insert(it.toEntity()) }
            }
            backup.fxRates.forEach { (code, value) ->
                val rate = value.toBigDecimalOrNull() ?: return@forEach
                if (rate.signum() > 0) exchangeRateStore.updateRate(code, rate)
            }
        }
    }

internal fun decodeBackup(raw: String): LedgerBackup {
    val backup =
        try {
            json.decodeFromString(LedgerBackup.serializer(), raw)
        } catch (_: Exception) {
            throw BackupFormatException("That file isn't a RupeePulse backup")
        }
    if (backup.version !in 1..BACKUP_VERSION) {
        throw BackupFormatException("This backup is from a newer RupeePulse")
    }
    return backup
}

internal fun selectTransactions(
    rows: List<TransactionEntity>,
    filter: TransactionExportFilter,
): List<TransactionEntity> {
    val needle = filter.query.trim()
    return rows.filter { transaction ->
        (filter.startInclusive == null || transaction.timestamp >= filter.startInclusive) &&
            (filter.endExclusive == null || transaction.timestamp < filter.endExclusive) &&
            (filter.type == null || transaction.type == filter.type) &&
            (
                filter.accountId == null ||
                    transaction.accountId == filter.accountId ||
                    transaction.counterAccountId == filter.accountId
            ) &&
            (
                needle.isEmpty() ||
                    transaction.merchantClean.contains(needle, ignoreCase = true) ||
                    transaction.merchantRaw.contains(needle, ignoreCase = true) ||
                    transaction.note?.contains(needle, ignoreCase = true) == true ||
                    transaction.tagsCsv?.contains(needle, ignoreCase = true) == true
            )
    }
}

internal fun transactionsToCsv(
    rows: List<TransactionEntity>,
    accounts: Map<Long, AccountEntity>,
    categories: Map<Long, CategoryEntity>,
    zone: ZoneId,
): String {
    val header = "Date,Type,Amount,Currency,Merchant,Category,Account,Note,Source"
    val body =
        rows.sortedBy { it.timestamp }.joinToString("\n") { transaction ->
            listOf(
                CSV_TIME.format(Instant.ofEpochMilli(transaction.timestamp).atZone(zone)),
                transaction.type.name,
                centsToPlain(transaction.amountCents),
                transaction.originalCurrency,
                transaction.merchantClean,
                categories[transaction.categoryId]?.name.orEmpty(),
                accounts[transaction.accountId]?.displayName.orEmpty(),
                transaction.note.orEmpty(),
                transaction.source.name,
            ).joinToString(",") { csvField(it) }
        }
    return "\uFEFF$header\n$body\n"
}

internal fun centsToPlain(cents: Long): String {
    val negative = cents < 0
    val absolute = if (negative) -cents else cents
    val body = "${absolute / 100}.${(absolute % 100).toString().padStart(2, '0')}"
    return if (negative) "-$body" else body
}

internal fun csvField(value: String): String {
    val escaped = value.replace("\"", "\"\"")
    return if (escaped.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"$escaped\""
    } else {
        escaped
    }
}

private fun AccountEntity.toBackup() =
    BackupAccount(
        id = id,
        bankCode = bankCode,
        displayName = displayName,
        accountSuffix = accountSuffix,
        accountType = accountType.name,
        currency = currency,
        balanceCents = balanceCents,
        creditLimitCents = creditLimitCents,
        lastSyncedAt = lastSyncedAt,
        isArchived = isArchived,
        statementDayOfMonth = statementDayOfMonth,
        dueDayOfMonth = dueDayOfMonth,
    )

private fun BackupAccount.toEntity() =
    AccountEntity(
        id = id,
        bankCode = bankCode,
        displayName = displayName,
        accountSuffix = accountSuffix,
        accountType = AccountType.valueOf(accountType),
        currency = currency,
        balanceCents = balanceCents,
        creditLimitCents = creditLimitCents,
        lastSyncedAt = lastSyncedAt,
        isArchived = isArchived,
        statementDayOfMonth = statementDayOfMonth,
        dueDayOfMonth = dueDayOfMonth,
    )

private fun CategoryEntity.toBackup() =
    BackupCategory(
        id = id,
        name = name,
        iconName = iconName,
        colorHex = colorHex,
        monthlyBudgetCents = monthlyBudgetCents,
        isIncomeCategory = isIncomeCategory,
        isPaused = isPaused,
    )

private fun BackupCategory.toEntity() =
    CategoryEntity(
        id = id,
        name = name,
        iconName = iconName,
        colorHex = colorHex,
        monthlyBudgetCents = monthlyBudgetCents,
        isIncomeCategory = isIncomeCategory,
        isPaused = isPaused,
    )

private fun MerchantRuleEntity.toBackup() =
    BackupRule(
        id = id,
        keyword = keyword,
        cleanName = cleanName,
        categoryId = categoryId,
        isUserOverride = isUserOverride,
    )

private fun BackupRule.toEntity() =
    MerchantRuleEntity(
        id = id,
        keyword = keyword,
        cleanName = cleanName,
        categoryId = categoryId,
        isUserOverride = isUserOverride,
    )

private fun TransactionEntity.toBackup() =
    BackupTransaction(
        id = id,
        accountId = accountId,
        categoryId = categoryId,
        type = type.name,
        amountCents = amountCents,
        originalCurrency = originalCurrency,
        originalAmountCents = originalAmountCents,
        merchantRaw = merchantRaw,
        merchantClean = merchantClean,
        note = note,
        reportedBalanceCents = reportedBalanceCents,
        smsHash = smsHash,
        source = source.name,
        timestamp = timestamp,
        rawBody = rawBody,
        counterAccountId = counterAccountId,
        receiptImagePath = receiptImagePath,
        linkedTransferId = linkedTransferId,
        tagsCsv = tagsCsv,
        excludedFromBudget = excludedFromBudget,
    )

private fun BackupTransaction.toEntity() =
    TransactionEntity(
        id = id,
        accountId = accountId,
        categoryId = categoryId,
        type = TransactionType.valueOf(type),
        amountCents = amountCents,
        originalCurrency = originalCurrency,
        originalAmountCents = originalAmountCents,
        merchantRaw = merchantRaw,
        merchantClean = merchantClean,
        note = note,
        reportedBalanceCents = reportedBalanceCents,
        smsHash = smsHash,
        source = TransactionSource.valueOf(source),
        timestamp = timestamp,
        rawBody = rawBody,
        counterAccountId = counterAccountId,
        receiptImagePath = receiptImagePath,
        linkedTransferId = linkedTransferId,
        tagsCsv = tagsCsv,
        excludedFromBudget = excludedFromBudget,
    )

private fun RecurringItemEntity.toBackup() =
    BackupRecurring(
        id = id,
        merchantClean = merchantClean,
        merchantKeyword = merchantKeyword,
        accountId = accountId,
        categoryId = categoryId,
        expectedAmountCents = expectedAmountCents,
        billingCycleDays = billingCycleDays,
        lastPaidTimestamp = lastPaidTimestamp,
        nextDueTimestamp = nextDueTimestamp,
        isAutoDetected = isAutoDetected,
        isActive = isActive,
        remainingInstallments = remainingInstallments,
        reminderLeadDays = reminderLeadDays,
        trialEndsAt = trialEndsAt,
    )

private fun BackupRecurring.toEntity() =
    RecurringItemEntity(
        id = id,
        merchantClean = merchantClean,
        merchantKeyword = merchantKeyword,
        accountId = accountId,
        categoryId = categoryId,
        expectedAmountCents = expectedAmountCents,
        billingCycleDays = billingCycleDays,
        lastPaidTimestamp = lastPaidTimestamp,
        nextDueTimestamp = nextDueTimestamp,
        isAutoDetected = isAutoDetected,
        isActive = isActive,
        remainingInstallments = remainingInstallments,
        reminderLeadDays = reminderLeadDays,
        trialEndsAt = trialEndsAt,
    )

private fun SplitEntryEntity.toBackup() =
    BackupSplit(
        id = id,
        transactionId = transactionId,
        personName = personName,
        owedAmountCents = owedAmountCents,
        isSettled = isSettled,
        settledTransactionId = settledTransactionId,
        settledAt = settledAt,
    )

private fun BackupSplit.toEntity() =
    SplitEntryEntity(
        id = id,
        transactionId = transactionId,
        personName = personName,
        owedAmountCents = owedAmountCents,
        isSettled = isSettled,
        settledTransactionId = settledTransactionId,
        settledAt = settledAt,
    )

private fun SavingsGoalEntity.toBackup() =
    BackupGoal(
        id = id,
        title = title,
        iconName = iconName,
        colorHex = colorHex,
        targetAmountCents = targetAmountCents,
        savedAmountCents = savedAmountCents,
        targetDateMillis = targetDateMillis,
        linkedAccountId = linkedAccountId,
    )

private fun BackupGoal.toEntity() =
    SavingsGoalEntity(
        id = id,
        title = title,
        iconName = iconName,
        colorHex = colorHex,
        targetAmountCents = targetAmountCents,
        savedAmountCents = savedAmountCents,
        targetDateMillis = targetDateMillis,
        linkedAccountId = linkedAccountId,
    )

private val json =
    Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

private val CSV_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
