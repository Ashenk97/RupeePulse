package lk.rupeepulse.app.core.fx

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class NtbRateScheduleTest {
    @Test
    fun `waits until 10_00 Colombo time, then rolls to the next day`() {
        val morning = colomboMillis(2026, 12, 31, 9, 0)
        val ten = colomboMillis(2026, 12, 31, 10, 0)
        val afternoon = colomboMillis(2026, 12, 31, 15, 0)
        val nextMorning = colomboMillis(2027, 1, 1, 10, 0)

        assertEquals(ten - morning, millisUntilNextRateUpdate(morning))
        assertEquals(nextMorning - afternoon, millisUntilNextRateUpdate(afternoon))
        assertEquals(nextMorning - ten, millisUntilNextRateUpdate(ten))
    }

    @Test
    fun `catches up after 10_00 when today has not been fetched`() {
        val afternoon = colomboMillis(2026, 12, 31, 15, 0)
        val yesterday = colomboMillis(2026, 12, 30, 10, 5)
        val today = colomboMillis(2026, 12, 31, 10, 5)
        assertTrue(shouldCatchUpRates(afternoon, null))
        assertTrue(shouldCatchUpRates(afternoon, yesterday))
        assertFalse(shouldCatchUpRates(afternoon, today))
        assertFalse(shouldCatchUpRates(colomboMillis(2026, 12, 31, 9, 0), yesterday))
    }
}

private fun colomboMillis(
    year: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
): Long =
    LocalDate
        .of(year, month, day)
        .atTime(LocalTime.of(hour, minute))
        .atZone(ZoneId.of(FX_ZONE_ID))
        .toInstant()
        .toEpochMilli()
