package lk.rupeepulse.app.core.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

const val MIN_CYCLE_DAY = 1
const val MAX_CYCLE_DAY = 28
const val DEFAULT_CYCLE_DAY = 1

data class BudgetCycle(
    val start: LocalDate,
    val endExclusive: LocalDate,
    val startInclusiveMillis: Long,
    val endExclusiveMillis: Long,
    val totalDays: Int,
    val elapsedDays: Int,
    val daysLeft: Int,
    val markerPercent: Int,
    val label: String,
)

fun clampCycleDay(day: Int): Int = day.coerceIn(MIN_CYCLE_DAY, MAX_CYCLE_DAY)

fun budgetCycle(
    today: LocalDate,
    startDay: Int,
    zone: ZoneId,
): BudgetCycle {
    val day = clampCycleDay(startDay)
    val start = if (today.dayOfMonth >= day) today.withDayOfMonth(day) else today.minusMonths(1).withDayOfMonth(day)
    val end = start.plusMonths(1)
    val total =
        ChronoUnit.DAYS
            .between(start, end)
            .toInt()
            .coerceAtLeast(1)
    val elapsed = (ChronoUnit.DAYS.between(start, today).toInt() + 1).coerceIn(1, total)
    val left =
        ChronoUnit.DAYS
            .between(today, end)
            .toInt()
            .coerceAtLeast(1)
    return BudgetCycle(
        start = start,
        endExclusive = end,
        startInclusiveMillis = start.atStartOfDay(zone).toInstant().toEpochMilli(),
        endExclusiveMillis = end.atStartOfDay(zone).toInstant().toEpochMilli(),
        totalDays = total,
        elapsedDays = elapsed,
        daysLeft = left,
        markerPercent = elapsed * PERCENT_SCALE / total,
        label = "${start.format(CYCLE_LABEL)} – ${end.minusDays(1).format(CYCLE_LABEL)}",
    )
}

object BudgetCycleHolder {
    private val days = MutableStateFlow(DEFAULT_CYCLE_DAY)
    val startDay: StateFlow<Int> = days.asStateFlow()

    fun select(day: Int) {
        days.value = clampCycleDay(day)
    }
}

private const val PERCENT_SCALE = 100
private val CYCLE_LABEL: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.US)
