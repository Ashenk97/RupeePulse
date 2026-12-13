package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.dao.RecurringItemDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.RecurringItemEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

internal const val DAY_MILLIS: Long = 86_400_000L

internal const val REMINDER_WINDOW_MILLIS: Long = 48L * 60L * 60L * 1000L

data class RecurringSample(
    val timestamp: Long,
    val amountCents: Long,
    val accountId: Long,
    val categoryId: Long?,
)

data class RecurringPattern(
    val expectedAmountCents: Long,
    val billingCycleDays: Int,
    val lastPaidTimestamp: Long,
    val nextDueTimestamp: Long,
    val accountId: Long,
    val categoryId: Long?,
)

/**
 * A merchant is recurring when two debits fall 25–35 days apart (monthly) or
 * 6–8 days apart (weekly), and the amounts stay within 15% of each other.
 * The most recent pair that fits wins.
 */
internal fun detectRecurring(debits: List<RecurringSample>): RecurringPattern? {
    val sorted = debits.sortedBy { it.timestamp }
    if (sorted.size < 2) return null
    for (index in sorted.lastIndex downTo 1) {
        val newer = sorted[index]
        val older = sorted[index - 1]
        val days = (newer.timestamp - older.timestamp) / DAY_MILLIS
        val cycle =
            when (days) {
                in 25..35 -> 30
                in 6..8 -> 7
                else -> continue
            }
        if (!amountsWithinFifteenPercent(older.amountCents, newer.amountCents)) continue
        return RecurringPattern(
            expectedAmountCents = newer.amountCents,
            billingCycleDays = cycle,
            lastPaidTimestamp = newer.timestamp,
            nextDueTimestamp = newer.timestamp + cycle * DAY_MILLIS,
            accountId = newer.accountId,
            categoryId = newer.categoryId,
        )
    }
    return null
}

internal fun amountsWithinFifteenPercent(
    left: Long,
    right: Long,
): Boolean {
    val low = if (left < right) left else right
    val high = if (left < right) right else left
    if (high == 0L) return true
    return low * 100 >= high * 85
}

internal fun dueInLabel(
    now: Long,
    nextDueTimestamp: Long,
): String {
    val delta = nextDueTimestamp - now
    if (delta < 0) return "Overdue"
    val days = (delta / DAY_MILLIS).toInt()
    return when (days) {
        0 -> "Due today"
        1 -> "Due in 1 day"
        else -> "Due in $days days"
    }
}

data class InstallmentStep(
    val remaining: Int?,
    val active: Boolean,
)

fun stepInstallment(
    remaining: Int?,
    active: Boolean,
): InstallmentStep {
    if (remaining == null) return InstallmentStep(null, active)
    val next = if (remaining > 0) remaining - 1 else 0
    return InstallmentStep(next, active && next > 0)
}

internal fun monthlyCommitmentCents(
    amountCents: Long,
    billingCycleDays: Int,
): Long {
    if (billingCycleDays <= 0) return 0L
    return amountCents * 30 / billingCycleDays
}

@Singleton
class RecurringDetector
    @Inject
    constructor(
        private val transactionDao: TransactionDao,
        private val recurringItemDao: RecurringItemDao,
    ) {
        suspend fun onDebit(transaction: TransactionEntity) {
            if (transaction.type != TransactionType.DEBIT) return
            val keyword = MerchantCategorizer.normalize(transaction.merchantClean)
            if (keyword.isEmpty()) return
            val existing = recurringItemDao.findByKeyword(keyword)
            if (existing != null) {
                val stepped = stepInstallment(existing.remainingInstallments, existing.isActive)
                recurringItemDao.update(
                    existing.copy(
                        merchantClean = transaction.merchantClean.ifBlank { existing.merchantClean },
                        accountId = transaction.accountId,
                        categoryId = transaction.categoryId ?: existing.categoryId,
                        expectedAmountCents = transaction.amountCents,
                        lastPaidTimestamp = transaction.timestamp,
                        nextDueTimestamp = transaction.timestamp + existing.billingCycleDays * DAY_MILLIS,
                        remainingInstallments = stepped.remaining,
                        isActive = stepped.active,
                    ),
                )
                return
            }
            val history = transactionDao.debitsForMerchant(transaction.merchantClean)
            val pattern =
                detectRecurring(
                    history.map { debit ->
                        RecurringSample(
                            timestamp = debit.timestamp,
                            amountCents = debit.amountCents,
                            accountId = debit.accountId,
                            categoryId = debit.categoryId,
                        )
                    },
                ) ?: return
            recurringItemDao.insert(
                RecurringItemEntity(
                    merchantClean = transaction.merchantClean,
                    merchantKeyword = keyword,
                    accountId = pattern.accountId,
                    categoryId = pattern.categoryId,
                    expectedAmountCents = pattern.expectedAmountCents,
                    billingCycleDays = pattern.billingCycleDays,
                    lastPaidTimestamp = pattern.lastPaidTimestamp,
                    nextDueTimestamp = pattern.nextDueTimestamp,
                    isAutoDetected = true,
                    isActive = true,
                ),
            )
        }
    }
