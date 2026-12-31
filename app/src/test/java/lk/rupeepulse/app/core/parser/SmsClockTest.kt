package lk.rupeepulse.app.core.parser

import lk.rupeepulse.app.core.parser.util.SmsClock
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class SmsClockTest {
    private val fallback =
        LocalDateTime
            .of(2026, 12, 31, 18, 0)
            .atZone(SmsClock.ZONE)
            .toInstant()
            .toEpochMilli()

    @Test
    fun `slash date with seconds lands on that Colombo instant`() {
        val millis =
            SmsClock.resolve(
                "LKR 15,000.00 credited to Ac No:01901XXXXX91 on 29/12/26 16:07:44",
                fallback,
            )
        val expected =
            LocalDateTime
                .of(2026, 12, 29, 16, 7, 44)
                .atZone(SmsClock.ZONE)
                .toInstant()
                .toEpochMilli()
        assertEquals(expected, millis)
    }

    @Test
    fun `date without a time uses noon so the calendar day stays put`() {
        val millis =
            SmsClock.resolve(
                "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 for POS",
                fallback,
            )
        val expected =
            LocalDateTime
                .of(2026, 12, 12, 12, 0)
                .atZone(SmsClock.ZONE)
                .toInstant()
                .toEpochMilli()
        assertEquals(expected, millis)
    }

    @Test
    fun `a body with no date keeps the receive time`() {
        assertEquals(fallback, SmsClock.resolve("A/C **3210 debited LKR 900.00 at FOOD CITY.", fallback))
    }
}
