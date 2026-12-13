package lk.rupeepulse.app.core.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.TransactionRunner
import lk.rupeepulse.app.core.time.AppClock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

const val BACKUP_VERSION: Int = 1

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
)

@Singleton
class BackupExportManager
    @Inject
    constructor(
        private val accountDao: AccountDao,
        private val categoryDao: CategoryDao,
        private val merchantRuleDao: MerchantRuleDao,
        private val transactionDao: TransactionDao,
        private val transactionRunner: TransactionRunner,
        private val clock: AppClock,
    ) {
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
                )
            return json.encodeToString(LedgerBackup.serializer(), backup)
        }

        suspend fun restore(raw: String) {
            val backup = decodeBackup(raw)
            transactionRunner.inTransaction {
                transactionDao.deleteAll()
                merchantRuleDao.deleteAll()
                accountDao.deleteAll()
                categoryDao.deleteAll()
                backup.categories.forEach { categoryDao.insert(it.toEntity()) }
                backup.accounts.forEach { accountDao.insert(it.toEntity()) }
                backup.merchantRules.forEach { merchantRuleDao.insert(it.toEntity()) }
                backup.transactions.forEach { transactionDao.insert(it.toEntity()) }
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
    if (backup.version != BACKUP_VERSION) {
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
    )

private fun BackupCategory.toEntity() =
    CategoryEntity(
        id = id,
        name = name,
        iconName = iconName,
        colorHex = colorHex,
        monthlyBudgetCents = monthlyBudgetCents,
        isIncomeCategory = isIncomeCategory,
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
    )

private val json =
    Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

private val CSV_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
