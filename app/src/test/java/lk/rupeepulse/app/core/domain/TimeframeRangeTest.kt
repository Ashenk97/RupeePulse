package lk.rupeepulse.app.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class TimeframeRangeTest {
    private val zone = ZoneId.of("Asia/Colombo")
    private val sunday = LocalDate.of(2026, 12, 13)

    @Test
    fun `month week and custom ranges share one exclusive end`() {
        val month = TimeframeSelection(TimeframeMode.MONTH, sunday).bounds(zone)
        assertEquals("Dec 2026", month.label)
        assertEquals(
            LocalDate
                .of(2026, 12, 1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli(),
            month.startInclusive,
        )
        assertEquals(
            LocalDate
                .of(2027, 1, 1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli(),
            month.endExclusive,
        )

        val week = TimeframeSelection(TimeframeMode.WEEK, sunday).bounds(zone)
        assertEquals("7–13 Dec 2026", week.label)
        assertEquals(
            LocalDate
                .of(2026, 12, 7)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli(),
            week.startInclusive,
        )

        val custom =
            TimeframeSelection(
                mode = TimeframeMode.CUSTOM_RANGE,
                cursor = LocalDate.of(2026, 11, 1),
                customStart = LocalDate.of(2026, 11, 1),
                customEnd = LocalDate.of(2026, 11, 30),
            ).bounds(zone)
        assertEquals("1–30 Nov 2026", custom.label)
        assertEquals(
            LocalDate
                .of(2026, 12, 1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli(),
            custom.endExclusive,
        )
    }

    @Test
    fun `stepping a month and a custom window moves both ends`() {
        val november = TimeframeSelection(TimeframeMode.MONTH, sunday).shifted(-1).bounds(zone)
        assertEquals("Nov 2026", november.label)

        val shifted =
            TimeframeSelection(
                mode = TimeframeMode.CUSTOM_RANGE,
                cursor = LocalDate.of(2026, 11, 1),
                customStart = LocalDate.of(2026, 11, 1),
                customEnd = LocalDate.of(2026, 11, 30),
            ).shifted(1).bounds(zone)
        assertEquals(
            LocalDate
                .of(2026, 12, 1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli(),
            shifted.startInclusive,
        )
        assertEquals(
            LocalDate
                .of(2026, 12, 31)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli(),
            shifted.endExclusive,
        )
    }

    @Test
    fun `all time covers the whole ledger`() {
        val range = TimeframeSelection(TimeframeMode.ALL_TIME, sunday).bounds(zone)
        assertEquals(0L, range.startInclusive)
        assertEquals(Long.MAX_VALUE, range.endExclusive)
        assertEquals(range, TimeframeSelection(TimeframeMode.ALL_TIME, sunday).shifted(1).bounds(zone))
    }

    @Test
    fun `salary cycle runs from the chosen day and marks today's pace`() {
        val cycle = budgetCycle(sunday, startDay = 25, zone)
        assertEquals(LocalDate.of(2026, 11, 25), cycle.start)
        assertEquals(LocalDate.of(2026, 12, 25), cycle.endExclusive)
        assertEquals("25 Nov – 24 Dec", cycle.label)
        assertEquals(30, cycle.totalDays)
        assertEquals(19, cycle.elapsedDays)
        assertEquals(12, cycle.daysLeft)
        assertEquals(63, cycle.markerPercent)

        val calendar = budgetCycle(LocalDate.of(2026, 12, 12), DEFAULT_CYCLE_DAY, zone)
        assertEquals(20, calendar.daysLeft)
        assertEquals(38, calendar.markerPercent)
    }
}
