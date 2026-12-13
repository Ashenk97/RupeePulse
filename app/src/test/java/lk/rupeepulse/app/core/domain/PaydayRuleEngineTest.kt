package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.model.TransactionType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class PaydayRuleEngineTest {
    private val zone = ZoneId.of("Asia/Colombo")
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun `a credit above 50000 or named salary or payroll is payday`() {
        assertFalse(
            PaydayRuleEngine.isPayday(TransactionType.CREDIT, 5_000_000L, "Transfer", "Transfer"),
        )
        assertTrue(
            PaydayRuleEngine.isPayday(TransactionType.CREDIT, 5_000_001L, "Credit", "Credit"),
        )
        assertTrue(
            PaydayRuleEngine.isPayday(TransactionType.CREDIT, 1_000L, "from salary", "Salary"),
        )
        assertTrue(
            PaydayRuleEngine.isPayday(TransactionType.CREDIT, 1_000L, "PAYROLL Dec", "Payroll"),
        )
        assertFalse(
            PaydayRuleEngine.isPayday(TransactionType.DEBIT, 20_000_000L, "SALARY", "Salary"),
        )
        assertFalse(
            PaydayRuleEngine.isPayday(TransactionType.TRANSFER, 8_000_000L, "Card Settlement", "Card Settlement"),
        )
    }

    @Test
    fun `the banner names the amount to allocate`() {
        assertEquals(
            "Payday detected! Allocate LKR 185,000.00 to your Savings Goals?",
            PaydayRuleEngine.bannerText("LKR 185,000.00"),
        )
    }

    @Test
    fun `monthly rate rounds up across whole months and is the remainder when the date has passed`() {
        val nextYear =
            LocalDate
                .of(2027, 12, 12)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        assertEquals(100_000L, requiredMonthlyCents(0, 1_200_000L, nextYear, today, zone))
        val threeMonths =
            LocalDate
                .of(2027, 3, 1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        assertEquals(34L, requiredMonthlyCents(0, 100L, threeMonths, today, zone))
        val yesterday =
            LocalDate
                .of(2026, 12, 11)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        assertEquals(500L, requiredMonthlyCents(0, 500L, yesterday, today, zone))
        assertEquals(0L, requiredMonthlyCents(1_500L, 1_000L, nextYear, today, zone))
        assertNull(requiredMonthlyCents(0, 1_000L, null, today, zone))
    }

    @Test
    fun `the ring fills from the saved share and stops at full`() {
        assertEquals(0f, goalRingFraction(0, 0))
        assertEquals(0.5f, goalRingFraction(50, 100))
        assertEquals(1f, goalRingFraction(150, 100))
    }
}
