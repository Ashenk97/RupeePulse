package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionType
import java.time.Instant
import java.time.ZoneId

data class LiquidMovement(
    val timestamp: Long,
    val deltaCents: Long,
)

const val RIBBON_DAYS = 30

fun liquidDeltas(
    transactions: List<TransactionEntity>,
    accountTypes: Map<Long, AccountType>,
): List<LiquidMovement> =
    transactions.mapNotNull { transaction ->
        val accountType = accountTypes[transaction.accountId] ?: return@mapNotNull null
        if (accountType == AccountType.CREDIT_CARD) return@mapNotNull null
        val counter = transaction.counterAccountId?.let { accountTypes[it] }
        val delta =
            when (transaction.type) {
                TransactionType.DEBIT -> -transaction.amountCents
                TransactionType.CREDIT -> transaction.amountCents
                TransactionType.TRANSFER ->
                    when (counter) {
                        null, AccountType.CREDIT_CARD -> -transaction.amountCents
                        else -> 0L
                    }
            }
        LiquidMovement(transaction.timestamp, delta)
    }

/**
 * End-of-day liquid balance for the last [days] days, oldest first.
 * The newest point is [liquidNowCents]. Earlier points undo that day's movements.
 */
fun liquidRibbon(
    nowMillis: Long,
    zone: ZoneId,
    liquidNowCents: Long,
    movements: List<LiquidMovement>,
    days: Int = RIBBON_DAYS,
): List<Long> {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val start = today.minusDays((days - 1).toLong())
    val byDay =
        movements.groupBy { movement ->
            Instant.ofEpochMilli(movement.timestamp).atZone(zone).toLocalDate()
        }
    val points = LongArray(days)
    var balance = liquidNowCents
    for (index in days - 1 downTo 0) {
        val day = start.plusDays(index.toLong())
        points[index] = balance
        val delta = byDay[day].orEmpty().sumOf { it.deltaCents }
        balance -= delta
    }
    return points.toList()
}

fun ribbonStartMillis(
    nowMillis: Long,
    zone: ZoneId,
    days: Int = RIBBON_DAYS,
): Long {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return today
        .minusDays((days - 1).toLong())
        .atStartOfDay(zone)
        .toInstant()
        .toEpochMilli()
}
