package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.TransactionType

const val TRANSFER_PAIR_WINDOW_MS: Long = 300_000L

fun oppositeLedgerType(type: TransactionType): TransactionType? =
    when (type) {
        TransactionType.CREDIT -> TransactionType.DEBIT
        TransactionType.DEBIT -> TransactionType.CREDIT
        TransactionType.TRANSFER -> null
    }

fun closestTransfer(
    rows: List<TransactionEntity>,
    pivot: Long,
): TransactionEntity? = rows.minByOrNull { timestampDistance(it.timestamp, pivot) }

private fun timestampDistance(
    left: Long,
    right: Long,
): Long {
    val delta = left - right
    return if (delta < 0) -delta else delta
}
