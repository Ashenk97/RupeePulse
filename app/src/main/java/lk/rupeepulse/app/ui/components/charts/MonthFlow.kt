@file:Suppress("MagicNumber")

package lk.rupeepulse.app.ui.components.charts

import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class MonthFlow(
    val label: String,
    val spendCents: Long,
    val inflowCents: Long,
)

fun monthFlows(
    transactions: List<TransactionEntity>,
    today: LocalDate,
    zone: ZoneId,
    count: Int = 6,
): List<MonthFlow> {
    val months = (count - 1 downTo 0).map { YearMonth.from(today).minusMonths(it.toLong()) }
    return months.map { month ->
        val start =
            month
                .atDay(1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val end =
            month
                .plusMonths(1)
                .atDay(1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val window = transactions.filter { it.timestamp in start until end }
        MonthFlow(
            label = month.month.getDisplayName(TextStyle.SHORT, Locale.US),
            spendCents = window.filter { it.type == TransactionType.DEBIT }.sumOf { it.amountCents },
            inflowCents = window.filter { it.type == TransactionType.CREDIT }.sumOf { it.amountCents },
        )
    }
}

fun sixMonthStartMillis(
    today: LocalDate,
    zone: ZoneId,
): Long =
    YearMonth
        .from(today)
        .minusMonths(5)
        .atDay(1)
        .atStartOfDay(zone)
        .toInstant()
        .toEpochMilli()
