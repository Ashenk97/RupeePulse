package lk.rupeepulse.app.ui.widget

import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.MonthlyDebit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class WidgetSnapshotTest {
    private val zone = ZoneId.of("Asia/Colombo")
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun `liquid balance skips cards and archived accounts`() {
        val snapshot =
            widgetSnapshot(
                accounts =
                    listOf(
                        account(AccountType.SAVINGS, 8_421_050),
                        account(AccountType.WALLET, 50_000),
                        account(AccountType.CREDIT_CARD, 900_000),
                        account(AccountType.CURRENT, 12_000, archived = true),
                    ),
                categories = emptyList(),
                debits = emptyList(),
                today = today,
                zone = zone,
                hidden = false,
            )

        assertEquals(8_471_050, snapshot.liquidCents)
    }

    @Test
    fun `today is only today's debits and remaining is the month budget minus every debit`() {
        val yesterday =
            today
                .minusDays(1)
                .atTime(15, 0)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        val thisMorning =
            today
                .atTime(9, 30)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        val snapshot =
            widgetSnapshot(
                accounts = emptyList(),
                categories =
                    listOf(
                        category("Groceries", budget = 100_000, income = false),
                        category("Salary & Income", budget = 9_000_000, income = true),
                    ),
                debits =
                    listOf(
                        MonthlyDebit(yesterday, 20_000, "Keells", 1),
                        MonthlyDebit(thisMorning, 4_500, "Bus", 1),
                    ),
                today = today,
                zone = zone,
                hidden = true,
            )

        assertEquals(4_500, snapshot.todaySpendCents)
        assertEquals(100_000 - 24_500, snapshot.monthlyRemainingCents)
        assertEquals(true, snapshot.hidden)
    }

    private fun account(
        type: AccountType,
        balanceCents: Long,
        archived: Boolean = false,
    ) = AccountEntity(
        bankCode = "COMBANK",
        displayName = type.name,
        accountSuffix = "4521",
        accountType = type,
        balanceCents = balanceCents,
        isArchived = archived,
    )

    private fun category(
        name: String,
        budget: Long,
        income: Boolean,
    ) = CategoryEntity(
        name = name,
        iconName = "category",
        colorHex = "#9CA3AF",
        monthlyBudgetCents = budget,
        isIncomeCategory = income,
    )
}
