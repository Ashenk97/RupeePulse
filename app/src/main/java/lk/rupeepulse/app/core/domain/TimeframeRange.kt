package lk.rupeepulse.app.core.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class TimeframeMode {
    DAY,
    WEEK,
    MONTH,
    YEAR,
    ALL_TIME,
    CUSTOM_RANGE,
}

data class TimeframeSelection(
    val mode: TimeframeMode = TimeframeMode.MONTH,
    val cursor: LocalDate,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
)

data class TimeframeRange(
    val mode: TimeframeMode,
    val startInclusive: Long,
    val endExclusive: Long,
    val label: String,
)

fun TimeframeSelection.bounds(zone: ZoneId): TimeframeRange {
    if (mode == TimeframeMode.ALL_TIME) {
        return TimeframeRange(mode, ALL_TIME_START, ALL_TIME_END, "All time")
    }
    val (start, end) = period(this)
    return TimeframeRange(
        mode = mode,
        startInclusive = start.atStartOfDay(zone).toInstant().toEpochMilli(),
        endExclusive = end.atStartOfDay(zone).toInstant().toEpochMilli(),
        label = describe(this),
    )
}

fun TimeframeSelection.shifted(delta: Int): TimeframeSelection {
    if (delta == 0 || mode == TimeframeMode.ALL_TIME) return this
    return when (mode) {
        TimeframeMode.DAY -> copy(cursor = cursor.plusDays(delta.toLong()))
        TimeframeMode.WEEK -> copy(cursor = cursor.plusWeeks(delta.toLong()))
        TimeframeMode.MONTH -> copy(cursor = cursor.plusMonths(delta.toLong()))
        TimeframeMode.YEAR -> copy(cursor = cursor.plusYears(delta.toLong()))
        TimeframeMode.ALL_TIME -> this
        TimeframeMode.CUSTOM_RANGE -> shiftCustom(delta)
    }
}

object TimeframeHolder {
    private val selection =
        MutableStateFlow(TimeframeSelection(cursor = LocalDate.now()))
    private var anchored = false

    val current: StateFlow<TimeframeSelection> = selection.asStateFlow()

    fun anchor(today: LocalDate) {
        if (anchored) return
        anchored = true
        selection.value = TimeframeSelection(cursor = today)
    }

    fun replace(value: TimeframeSelection) {
        anchored = true
        selection.value = value
    }

    fun select(mode: TimeframeMode) {
        anchored = true
        selection.value = selection.value.copy(mode = mode)
    }

    fun step(delta: Int) {
        anchored = true
        selection.value = selection.value.shifted(delta)
    }

    fun setCustom(
        start: LocalDate,
        end: LocalDate,
    ) {
        anchored = true
        val first = minOf(start, end)
        val last = maxOf(start, end)
        selection.value =
            TimeframeSelection(
                mode = TimeframeMode.CUSTOM_RANGE,
                cursor = first,
                customStart = first,
                customEnd = last,
            )
    }
}

private fun period(selection: TimeframeSelection): Pair<LocalDate, LocalDate> {
    val cursor = selection.cursor
    return when (selection.mode) {
        TimeframeMode.DAY -> cursor to cursor.plusDays(1)
        TimeframeMode.WEEK -> {
            val start = cursor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            start to start.plusWeeks(1)
        }
        TimeframeMode.MONTH -> {
            val start = cursor.withDayOfMonth(1)
            start to start.plusMonths(1)
        }
        TimeframeMode.YEAR -> {
            val start = cursor.withDayOfYear(1)
            start to start.plusYears(1)
        }
        TimeframeMode.ALL_TIME -> cursor to cursor.plusDays(1)
        TimeframeMode.CUSTOM_RANGE -> {
            val start = selection.customStart ?: cursor
            val end = selection.customEnd ?: start
            start to end.plusDays(1)
        }
    }
}

private fun TimeframeSelection.shiftCustom(delta: Int): TimeframeSelection {
    val start = customStart ?: cursor
    val end = customEnd ?: start
    val length = ChronoUnit.DAYS.between(start, end.plusDays(1)).coerceAtLeast(1)
    val moved = length * delta
    val nextStart = start.plusDays(moved)
    val nextEnd = end.plusDays(moved)
    return copy(cursor = nextStart, customStart = nextStart, customEnd = nextEnd)
}

private fun describe(selection: TimeframeSelection): String {
    val (start, endExclusive) = period(selection)
    val end = endExclusive.minusDays(1)
    return when (selection.mode) {
        TimeframeMode.DAY -> start.format(DAY_LABEL)
        TimeframeMode.YEAR -> start.year.toString()
        TimeframeMode.MONTH -> start.format(MONTH_LABEL)
        TimeframeMode.ALL_TIME -> "All time"
        TimeframeMode.WEEK, TimeframeMode.CUSTOM_RANGE ->
            if (start.month == end.month && start.year == end.year) {
                "${start.dayOfMonth}–${end.format(DAY_LABEL)}"
            } else {
                "${start.format(DAY_LABEL)} – ${end.format(DAY_LABEL)}"
            }
    }
}

private const val ALL_TIME_START = 0L
private const val ALL_TIME_END = Long.MAX_VALUE
private val DAY_LABEL: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)
private val MONTH_LABEL: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)
