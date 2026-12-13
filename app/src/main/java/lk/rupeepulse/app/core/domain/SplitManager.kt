package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.SplitEntryEntity
import lk.rupeepulse.app.core.database.model.MonthlyDebit
import lk.rupeepulse.app.core.database.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

data class SplitShare(
    val personName: String,
    val owedAmountCents: Long,
)

data class SplitPlan(
    val yourShareCents: Long,
    val shares: List<SplitShare>,
)

sealed interface SplitOutcome {
    data class Saved(
        val plan: SplitPlan,
    ) : SplitOutcome

    data class Settled(
        val count: Int,
        val amountCents: Long,
    ) : SplitOutcome

    data class Rejected(
        val reason: String,
    ) : SplitOutcome
}

/**
 * Friend shares of a debit. [people] includes you. Each friend owes
 * `total / people` cents, and the leftover paisa stay on your share.
 */
internal fun equalSplitAmounts(
    totalCents: Long,
    people: Int,
): List<Long>? {
    if (totalCents <= 0L || people < 2) return null
    val each = totalCents / people
    if (each <= 0L) return null
    return List(people - 1) { each }
}

internal fun planSplit(
    totalCents: Long,
    shares: List<SplitShare>,
): SplitPlan? {
    if (totalCents <= 0L || shares.isEmpty()) return null
    val trimmed =
        shares.map { share ->
            share.copy(personName = share.personName.trim(), owedAmountCents = share.owedAmountCents)
        }
    if (trimmed.any { it.personName.isEmpty() || it.owedAmountCents <= 0L }) return null
    if (trimmed.map { it.personName.lowercase() }.distinct().size != trimmed.size) return null
    val owed = trimmed.sumOf { it.owedAmountCents }
    if (owed > totalCents) return null
    return SplitPlan(yourShareCents = totalCents - owed, shares = trimmed)
}

internal fun netOfReimbursement(
    totalCents: Long,
    reimbursedCents: Long,
): Long = (totalCents - reimbursedCents).coerceAtLeast(0L)

internal fun applyReimbursements(
    debits: List<MonthlyDebit>,
    reimbursedByTransaction: Map<Long, Long>,
): List<MonthlyDebit> =
    debits.mapNotNull { debit ->
        val back = reimbursedByTransaction[debit.transactionId] ?: 0L
        val remaining = (debit.amountCents - back).coerceAtLeast(0L)
        if (remaining == 0L && back > 0L) null else debit.copy(amountCents = remaining)
    }

@Singleton
class SplitManager
    @Inject
    constructor(
        private val transactionRunner: TransactionRunner,
        private val transactionDao: TransactionDao,
        private val splitDao: SplitDao,
    ) {
        suspend fun replaceSplit(
            transactionId: Long,
            shares: List<SplitShare>,
        ): SplitOutcome {
            return transactionRunner.inTransaction {
                val transaction =
                    transactionDao.getById(transactionId)
                        ?: return@inTransaction SplitOutcome.Rejected("That transaction is missing")
                if (transaction.type != TransactionType.DEBIT) {
                    return@inTransaction SplitOutcome.Rejected("Only a debit can be split")
                }
                if (splitDao.forTransaction(transactionId).any { it.isSettled }) {
                    return@inTransaction SplitOutcome.Rejected("This bill already has a settled share")
                }
                val plan =
                    planSplit(transaction.amountCents, shares)
                        ?: return@inTransaction SplitOutcome.Rejected(
                            "Enter each friend and an amount that fits the bill",
                        )
                splitDao.deleteForTransaction(transactionId)
                plan.shares.forEach { share ->
                    splitDao.insert(
                        SplitEntryEntity(
                            transactionId = transactionId,
                            personName = share.personName,
                            owedAmountCents = share.owedAmountCents,
                            isSettled = false,
                        ),
                    )
                }
                SplitOutcome.Saved(plan)
            }
        }

        suspend fun settle(
            creditTransactionId: Long,
            entryIds: List<Long>,
        ): SplitOutcome {
            if (entryIds.isEmpty()) {
                return SplitOutcome.Rejected("Choose who paid you back")
            }
            return transactionRunner.inTransaction {
                val credit =
                    transactionDao.getById(creditTransactionId)
                        ?: return@inTransaction SplitOutcome.Rejected("That payment is missing")
                if (credit.type != TransactionType.CREDIT) {
                    return@inTransaction SplitOutcome.Rejected("Link a credit, such as a CEFT or FriMi transfer")
                }
                val entries = splitDao.getByIds(entryIds)
                if (entries.size != entryIds.distinct().size || entries.any { it.isSettled }) {
                    return@inTransaction SplitOutcome.Rejected("Those shares are no longer open")
                }
                val owed = entries.sumOf { it.owedAmountCents }
                if (owed > credit.amountCents) {
                    return@inTransaction SplitOutcome.Rejected("That credit is smaller than the selected shares")
                }
                splitDao.markSettled(entryIds, creditTransactionId, credit.timestamp)
                SplitOutcome.Settled(entries.size, owed)
            }
        }
    }
