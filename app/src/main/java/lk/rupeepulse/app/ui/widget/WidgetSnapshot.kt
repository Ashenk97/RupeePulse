package lk.rupeepulse.app.ui.widget

import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.MonthlyDebit
import lk.rupeepulse.app.ui.budgets.budgetsState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class WidgetSnapshot(
    val liquidCents: Long,
    val todaySpendCents: Long,
    val monthlyRemainingCents: Long,
    val hidden: Boolean,
)

internal fun widgetSnapshot(
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    debits: List<MonthlyDebit>,
    today: LocalDate,
    zone: ZoneId,
    hidden: Boolean,
): WidgetSnapshot {
    val liquidCents =
        accounts
            .filter { !it.isArchived && it.accountType != AccountType.CREDIT_CARD }
            .sumOf { it.balanceCents }
    val todaySpendCents =
        debits
            .filter { debit -> Instant.ofEpochMilli(debit.timestamp).atZone(zone).toLocalDate() == today }
            .sumOf { it.amountCents }
    val remainingCents = budgetsState(categories, debits, today, zone).summary.remainingCents
    return WidgetSnapshot(
        liquidCents = liquidCents,
        todaySpendCents = todaySpendCents,
        monthlyRemainingCents = remainingCents,
        hidden = hidden,
    )
}
