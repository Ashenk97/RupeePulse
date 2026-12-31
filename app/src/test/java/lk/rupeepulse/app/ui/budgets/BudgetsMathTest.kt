package lk.rupeepulse.app.ui.budgets

import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.model.MonthlyDebit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class BudgetsMathTest {
    private val zone = ZoneId.of("Asia/Colombo")
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun `pace stays green under 75 amber through 95 and red after`() {
        assertEquals(BudgetTone.CALM, budgetPace(74_00, 100_00).tone)
        assertEquals(BudgetTone.WATCH, budgetPace(75_00, 100_00).tone)
        assertEquals(BudgetTone.WATCH, budgetPace(95_00, 100_00).tone)
        assertEquals(BudgetTone.OVER, budgetPace(95_01, 100_00).tone)
        assertEquals(96, budgetPace(96_00, 100_00).percent)
        assertEquals(BudgetTone.OVER, budgetPace(1, 0).tone)
        assertEquals(BudgetTone.CALM, budgetPace(0, 0).tone)
    }

    @Test
    fun `safe to spend divides the remainder by days still left including today`() {
        val state =
            budgetsState(
                categories = listOf(expense("Groceries", 1, 31_000)),
                debits = listOf(debit(10_000, today, categoryId = 1)),
                today = today,
                zone = zone,
            )

        assertEquals(20, state.summary.daysLeft)
        assertEquals(21_000, state.summary.remainingCents)
        assertEquals(1_050, state.summary.dailyAllowanceCents)
        assertEquals(1, daysRemainingInMonth(LocalDate.of(2026, 12, 31)))
        assertEquals(38, state.summary.pace.markerPercent)
    }

    @Test
    fun `a payday on the 25th closes the cycle the day before`() {
        val state =
            budgetsState(
                categories = listOf(expense("Groceries", 1, 30_000)),
                debits = listOf(debit(9_000, LocalDate.of(2026, 11, 26), categoryId = 1)),
                today = LocalDate.of(2026, 12, 13),
                zone = zone,
                cycleStartDay = 25,
            )

        assertEquals("25 Nov – 24 Dec", state.summary.monthLabel)
        assertEquals(12, state.summary.daysLeft)
        assertEquals(63, state.summary.pace.markerPercent)
        assertEquals(9_000, state.summary.spentCents)
    }

    @Test
    fun `daily series fills quiet days and merchants rank by spend`() {
        val debits =
            listOf(
                debit(3_000, LocalDate.of(2026, 12, 2), "Keells", 1),
                debit(1_000, LocalDate.of(2026, 12, 2), "Keells", 1),
                debit(8_000, LocalDate.of(2026, 12, 10), "Dialog", 2),
                debit(500, LocalDate.of(2026, 12, 11), "  ", 2),
            )
        val days = dailySpend(debits, zone, java.time.YearMonth.of(2026, 12), throughDay = 12)
        assertEquals(12, days.size)
        assertEquals(0, days.first().amountCents)
        assertEquals(4_000, days[1].amountCents)
        assertEquals(8_000, days[9].amountCents)

        val leaders = topMerchants(debits)
        assertEquals(listOf("Dialog", "Keells", "Unknown"), leaders.map { it.name })
        assertEquals(8_000, leaders[0].amountCents)
    }

    @Test
    fun `income is left out of the budget and uncategorized spend still counts`() {
        val state =
            budgetsState(
                categories =
                    listOf(
                        expense("Groceries", 1, 10_000),
                        income("Salary & Income", 2),
                    ),
                debits =
                    listOf(
                        debit(4_000, today, "Keells", 1),
                        debit(1_500, today, "Cash", null),
                    ),
                today = today,
                zone = zone,
            )

        assertEquals(10_000, state.summary.budgetedCents)
        assertEquals(5_500, state.summary.spentCents)
        assertEquals(listOf("Groceries"), state.categories.map { it.name })
        assertEquals(4_000, state.categories.single().spentCents)
    }

    @Test
    fun `status labels follow remaining room and a paused cap drops out of the total`() {
        assertEquals("On track", budgetStatusLabel(50_00, 100_00, paused = false))
        assertEquals("Going low", budgetStatusLabel(80_00, 100_00, paused = false))
        assertEquals("Fully spent", budgetStatusLabel(100_00, 100_00, paused = false))
        assertEquals("Over budget", budgetStatusLabel(100_01, 100_00, paused = false))
        assertEquals("Paused", budgetStatusLabel(10_00, 100_00, paused = true))

        val state =
            budgetsState(
                categories =
                    listOf(
                        expense("Groceries", 1, 10_000),
                        expense("Dining", 2, 8_000).copy(isPaused = true),
                    ),
                debits =
                    listOf(
                        debit(4_000, today, categoryId = 1),
                        debit(3_000, today, categoryId = 2),
                    ),
                today = today,
                zone = zone,
                previousDebits = listOf(debit(7_000, today.minusMonths(1), categoryId = 1)),
            )

        assertEquals(10_000, state.summary.budgetedCents)
        assertEquals(4_000, state.summary.spentCents)
        assertEquals("Paused", state.categories.single { it.id == 2L }.statusLabel)
        assertEquals(7_000, state.categories.single { it.id == 1L }.lastCycleSpentCents)
    }

    @Test
    fun `cap field round trips whole rupees and paisa`() {
        assertEquals("25000", centsToInput(2_500_000))
        assertEquals("12.40", centsToInput(1_240))
    }

    private fun expense(
        name: String,
        id: Long,
        budget: Long,
    ) = CategoryEntity(
        id = id,
        name = name,
        iconName = "category",
        colorHex = "#9CA3AF",
        monthlyBudgetCents = budget,
        isIncomeCategory = false,
    )

    private fun income(
        name: String,
        id: Long,
    ) = CategoryEntity(
        id = id,
        name = name,
        iconName = "payments",
        colorHex = "#00E676",
        monthlyBudgetCents = 0,
        isIncomeCategory = true,
    )

    private fun debit(
        amountCents: Long,
        date: LocalDate,
        merchant: String = "Shop",
        categoryId: Long? = 1,
    ) = MonthlyDebit(
        timestamp = date.atStartOfDay(zone).toInstant().toEpochMilli(),
        amountCents = amountCents,
        merchantClean = merchant,
        categoryId = categoryId,
    )
}
