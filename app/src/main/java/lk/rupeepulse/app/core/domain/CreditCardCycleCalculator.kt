package lk.rupeepulse.app.core.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class UtilizationTone {
    EMERALD,
    AMBER,
    CORAL,
}

data class CycleBounds(
    val startInclusive: Long,
    val endExclusive: Long,
)

data class CreditCycle(
    val unbilledCents: Long,
    val statementBalanceCents: Long,
    val usedCents: Long,
    val utilizationPercent: Int?,
    val tone: UtilizationTone?,
    val daysUntilDue: Int?,
    val daysUntilStatement: Int?,
)

/** Statement and due days outside 1–28 are ignored. */
fun cycleDay(day: Int?): Int? = day?.takeIf { it in 1..28 }

/**
 * Latest statement date on or before [today]. The next cut-off is one month later.
 */
fun lastStatementDate(
    today: LocalDate,
    statementDay: Int,
): LocalDate {
    val day = statementDay.coerceIn(1, 28)
    val thisMonth = today.withDayOfMonth(day)
    return if (today.isBefore(thisMonth)) thisMonth.minusMonths(1) else thisMonth
}

fun unbilledBounds(
    today: LocalDate,
    statementDay: Int,
    zone: ZoneId,
): CycleBounds {
    val last = lastStatementDate(today, statementDay)
    return bounds(last, last.plusMonths(1), zone)
}

fun statementBounds(
    today: LocalDate,
    statementDay: Int,
    zone: ZoneId,
): CycleBounds {
    val last = lastStatementDate(today, statementDay)
    return bounds(last.minusMonths(1), last, zone)
}

fun daysUntilMonthDay(
    today: LocalDate,
    dayOfMonth: Int,
): Int {
    val day = dayOfMonth.coerceIn(1, 28)
    val thisMonth = today.withDayOfMonth(day)
    val target = if (today.isAfter(thisMonth)) thisMonth.plusMonths(1) else thisMonth
    return ChronoUnit.DAYS.between(today, target).toInt()
}

/** `(usedCents * 100) / creditLimitCents`, using the absolute amount owed. */
fun utilizationPercent(
    usedCents: Long,
    creditLimitCents: Long?,
): Int? {
    if (creditLimitCents == null || creditLimitCents <= 0L) return null
    val used = if (usedCents < 0L) -usedCents else usedCents
    return ((used * 100) / creditLimitCents).toInt()
}

fun utilizationTone(percent: Int): UtilizationTone =
    when {
        percent < 30 -> UtilizationTone.EMERALD
        percent <= 70 -> UtilizationTone.AMBER
        else -> UtilizationTone.CORAL
    }

fun creditCycle(
    today: LocalDate,
    statementDay: Int?,
    dueDay: Int?,
    balanceCents: Long,
    creditLimitCents: Long?,
    unbilledCents: Long,
    statementBalanceCents: Long,
): CreditCycle {
    val used = if (balanceCents < 0L) -balanceCents else balanceCents
    val percent = utilizationPercent(used, creditLimitCents)
    val statement = cycleDay(statementDay)
    val due = cycleDay(dueDay)
    return CreditCycle(
        unbilledCents = unbilledCents,
        statementBalanceCents = statementBalanceCents,
        usedCents = used,
        utilizationPercent = percent,
        tone = percent?.let(::utilizationTone),
        daysUntilDue = due?.let { daysUntilMonthDay(today, it) },
        daysUntilStatement = statement?.let { daysUntilMonthDay(today, it) },
    )
}

private fun bounds(
    start: LocalDate,
    end: LocalDate,
    zone: ZoneId,
) = CycleBounds(
    startInclusive = start.atStartOfDay(zone).toInstant().toEpochMilli(),
    endExclusive = end.atStartOfDay(zone).toInstant().toEpochMilli(),
)
