package lk.rupeepulse.app.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class CreditCardCycleCalculatorTest {
    private val zone = ZoneId.of("Asia/Colombo")
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun `open cycle runs from the previous statement day to the next cut-off`() {
        val unbilled = unbilledBounds(today, 15, zone)
        val statement = statementBounds(today, 15, zone)
        val november =
            LocalDate
                .of(2026, 11, 15)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val october =
            LocalDate
                .of(2026, 10, 15)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val december =
            LocalDate
                .of(2026, 12, 15)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        assertEquals(november, unbilled.startInclusive)
        assertEquals(december, unbilled.endExclusive)
        assertEquals(october, statement.startInclusive)
        assertEquals(november, statement.endExclusive)
        assertEquals(3, daysUntilMonthDay(today, 15))
        assertEquals(8, daysUntilMonthDay(today, 20))
        assertEquals(0, daysUntilMonthDay(LocalDate.of(2026, 12, 15), 15))
    }

    @Test
    fun `utilization uses integer percent and a three step tone`() {
        assertEquals(40, utilizationPercent(800_000, 2_000_000))
        assertEquals(29, utilizationPercent(29_000, 100_000))
        assertEquals(30, utilizationPercent(30_000, 100_000))
        assertEquals(71, utilizationPercent(71_000, 100_000))
        assertNull(utilizationPercent(1_000, null))
        assertNull(utilizationPercent(1_000, 0))
        assertEquals(UtilizationTone.EMERALD, utilizationTone(29))
        assertEquals(UtilizationTone.AMBER, utilizationTone(30))
        assertEquals(UtilizationTone.AMBER, utilizationTone(70))
        assertEquals(UtilizationTone.CORAL, utilizationTone(71))
        assertNull(cycleDay(0))
        assertNull(cycleDay(29))
        assertEquals(28, cycleDay(28))
    }

    @Test
    fun `cycle keeps unbilled spend and the previous statement balance`() {
        val cycle =
            creditCycle(
                today = today,
                statementDay = 15,
                dueDay = 20,
                balanceCents = -800_000,
                creditLimitCents = 2_000_000,
                unbilledCents = 150_000,
                statementBalanceCents = 640_000,
            )
        assertEquals(150_000, cycle.unbilledCents)
        assertEquals(640_000, cycle.statementBalanceCents)
        assertEquals(800_000, cycle.usedCents)
        assertEquals(40, cycle.utilizationPercent)
        assertEquals(UtilizationTone.AMBER, cycle.tone)
        assertEquals(3, cycle.daysUntilStatement)
        assertEquals(8, cycle.daysUntilDue)
    }
}
