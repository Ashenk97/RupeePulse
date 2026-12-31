package lk.rupeepulse.app.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.MonthlyDebit
import lk.rupeepulse.app.core.domain.DEFAULT_CYCLE_DAY
import lk.rupeepulse.app.core.domain.applyReimbursements
import lk.rupeepulse.app.core.domain.budgetCycle
import lk.rupeepulse.app.core.security.SettingsPreferences
import lk.rupeepulse.app.core.time.AppClock
import lk.rupeepulse.app.ui.components.charts.MonthFlow
import lk.rupeepulse.app.ui.components.charts.monthFlows
import lk.rupeepulse.app.ui.components.charts.sixMonthStartMillis
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

enum class BudgetTone { CALM, WATCH, OVER }

data class BudgetPace(
    val fraction: Float,
    val tone: BudgetTone,
    val percent: Int,
    val markerPercent: Int = 0,
)

data class CategoryBudgetUi(
    val id: Long,
    val name: String,
    val colorHex: String,
    val iconName: String,
    val spentCents: Long,
    val budgetCents: Long,
    val pace: BudgetPace,
    val lastCycleSpentCents: Long = 0,
    val paused: Boolean = false,
    val statusLabel: String = "",
)

data class DaySpend(
    val day: Int,
    val amountCents: Long,
)

data class MerchantTotal(
    val name: String,
    val amountCents: Long,
)

data class BudgetSummaryUi(
    val monthLabel: String,
    val budgetedCents: Long,
    val spentCents: Long,
    val remainingCents: Long,
    val dailyAllowanceCents: Long,
    val daysLeft: Int,
    val pace: BudgetPace,
)

data class BudgetsUiState(
    val summary: BudgetSummaryUi =
        BudgetSummaryUi(
            monthLabel = "",
            budgetedCents = 0,
            spentCents = 0,
            remainingCents = 0,
            dailyAllowanceCents = 0,
            daysLeft = 1,
            pace = BudgetPace(0f, BudgetTone.CALM, 0),
        ),
    val categories: List<CategoryBudgetUi> = emptyList(),
    val daily: List<DaySpend> = emptyList(),
    val merchants: List<MerchantTotal> = emptyList(),
    val monthFlows: List<MonthFlow> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BudgetsViewModel
    @Inject
    constructor(
        private val categoryDao: CategoryDao,
        transactionDao: TransactionDao,
        splitDao: SplitDao,
        settings: SettingsPreferences,
        clock: AppClock,
    ) : ViewModel() {
        private val zone = clock.zone()

        val uiState: StateFlow<BudgetsUiState> =
            settings.budgetCycleStartDay
                .flatMapLatest { day ->
                    val today = Instant.ofEpochMilli(clock.now()).atZone(zone).toLocalDate()
                    val cycle = budgetCycle(today, day, zone)
                    val previous = budgetCycle(cycle.start.minusDays(1), day, zone)
                    combine(
                        categoryDao.observeAll(),
                        transactionDao.observeMonthlyDebits(cycle.startInclusiveMillis, cycle.endExclusiveMillis),
                        splitDao.observeReimbursedShares(),
                        transactionDao.observeSince(sixMonthStartMillis(today, zone)),
                        transactionDao.observeMonthlyDebits(previous.startInclusiveMillis, previous.endExclusiveMillis),
                    ) { categories, debits, reimbursed, history, previousDebits ->
                        val byTransaction = reimbursed.associate { it.transactionId to it.reimbursedCents }
                        budgetsState(
                            categories,
                            applyReimbursements(debits, byTransaction),
                            today,
                            zone,
                            day,
                            history,
                            applyReimbursements(previousDebits, byTransaction),
                        )
                    }
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BudgetsUiState())

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }

        fun updateBudget(
            categoryId: Long,
            monthlyBudgetCents: Long,
        ) {
            if (monthlyBudgetCents < 0) return
            viewModelScope.launch {
                categoryDao.updateBudget(categoryId, monthlyBudgetCents)
            }
        }

        fun setPaused(
            categoryId: Long,
            paused: Boolean,
        ) {
            viewModelScope.launch { categoryDao.setPaused(categoryId, paused) }
        }
    }

@Suppress("LongParameterList")
internal fun budgetsState(
    categories: List<CategoryEntity>,
    debits: List<MonthlyDebit>,
    today: LocalDate,
    zone: ZoneId,
    cycleStartDay: Int = DEFAULT_CYCLE_DAY,
    history: List<TransactionEntity> = emptyList(),
    previousDebits: List<MonthlyDebit> = emptyList(),
): BudgetsUiState {
    val expenseCategories = categories.filterNot { it.isIncomeCategory }
    val pausedIds = expenseCategories.filter { it.isPaused }.map { it.id }.toSet()
    val activeDebits = debits.filter { it.categoryId == null || it.categoryId !in pausedIds }
    val spentByCategory =
        debits.groupBy { it.categoryId }.mapValues { (_, rows) ->
            rows.sumOf { it.amountCents }
        }
    val previousByCategory =
        previousDebits.groupBy { it.categoryId }.mapValues { (_, rows) ->
            rows.sumOf { it.amountCents }
        }
    val budgeted = expenseCategories.filterNot { it.isPaused }.sumOf { it.monthlyBudgetCents }
    val spent = activeDebits.sumOf { it.amountCents }
    val remaining = budgeted - spent
    val cycle = budgetCycle(today, cycleStartDay, zone)
    val pace = budgetPace(spent, budgeted).copy(markerPercent = cycle.markerPercent)
    return BudgetsUiState(
        summary =
            BudgetSummaryUi(
                monthLabel = cycle.label,
                budgetedCents = budgeted,
                spentCents = spent,
                remainingCents = remaining,
                dailyAllowanceCents = remaining / cycle.daysLeft,
                daysLeft = cycle.daysLeft,
                pace = pace,
            ),
        categories =
            expenseCategories.map { category ->
                val categorySpent = spentByCategory[category.id] ?: 0L
                CategoryBudgetUi(
                    id = category.id,
                    name = category.name,
                    colorHex = category.colorHex,
                    iconName = category.iconName,
                    spentCents = categorySpent,
                    budgetCents = category.monthlyBudgetCents,
                    pace =
                        budgetPace(categorySpent, category.monthlyBudgetCents)
                            .copy(markerPercent = cycle.markerPercent),
                    lastCycleSpentCents = previousByCategory[category.id] ?: 0L,
                    paused = category.isPaused,
                    statusLabel =
                        budgetStatusLabel(
                            spentCents = categorySpent,
                            budgetCents = category.monthlyBudgetCents,
                            paused = category.isPaused,
                        ),
                )
            },
        daily = cycleDaily(activeDebits, zone, cycle.start, today),
        merchants = topMerchants(activeDebits),
        monthFlows = monthFlows(history, today, zone),
    )
}

internal fun cycleDaily(
    debits: List<MonthlyDebit>,
    zone: ZoneId,
    start: LocalDate,
    through: LocalDate,
): List<DaySpend> {
    val last = if (through.isBefore(start)) start else through
    val byDay = debits.groupBy { debit -> Instant.ofEpochMilli(debit.timestamp).atZone(zone).toLocalDate() }
    val total = ChronoUnit.DAYS.between(start, last).toInt()
    return (0..total).map { offset ->
        val date = start.plusDays(offset.toLong())
        DaySpend(
            day = date.dayOfMonth,
            amountCents = byDay[date].orEmpty().sumOf { it.amountCents },
        )
    }
}

internal fun budgetStatusLabel(
    spentCents: Long,
    budgetCents: Long,
    paused: Boolean,
): String {
    val remaining = budgetCents - spentCents
    return when {
        paused -> "Paused"
        budgetCents <= 0L -> "No cap"
        spentCents > budgetCents -> "Over budget"
        remaining == 0L -> "Fully spent"
        remaining * PERCENT_BASE <= budgetCents * GOING_LOW_PERCENT -> "Going low"
        else -> "On track"
    }
}

private const val PERCENT_BASE = 100
private const val GOING_LOW_PERCENT = 20

internal fun budgetPace(
    spentCents: Long,
    budgetCents: Long,
): BudgetPace {
    if (budgetCents <= 0L) {
        return if (spentCents > 0L) {
            BudgetPace(fraction = 1f, tone = BudgetTone.OVER, percent = 100)
        } else {
            BudgetPace(fraction = 0f, tone = BudgetTone.CALM, percent = 0)
        }
    }
    val tone =
        when {
            spentCents * 100 < budgetCents * 75 -> BudgetTone.CALM
            spentCents * 100 <= budgetCents * 95 -> BudgetTone.WATCH
            else -> BudgetTone.OVER
        }
    val percent = ((spentCents * 100) / budgetCents).toInt()
    val fraction = (spentCents.toFloat() / budgetCents.toFloat()).coerceIn(0f, 1f)
    return BudgetPace(fraction = fraction, tone = tone, percent = percent)
}

internal fun daysRemainingInMonth(date: LocalDate): Int = (date.lengthOfMonth() - date.dayOfMonth + 1).coerceAtLeast(1)

internal fun dailySpend(
    debits: List<MonthlyDebit>,
    zone: ZoneId,
    month: YearMonth,
    throughDay: Int,
): List<DaySpend> {
    val lastDay = throughDay.coerceIn(1, month.lengthOfMonth())
    val byDay =
        debits
            .map { debit -> Instant.ofEpochMilli(debit.timestamp).atZone(zone).toLocalDate() }
            .zip(debits)
            .filter { (date, _) -> YearMonth.from(date) == month && date.dayOfMonth <= lastDay }
            .groupBy { (date, _) -> date.dayOfMonth }
    return (1..lastDay).map { day ->
        DaySpend(
            day = day,
            amountCents = byDay[day].orEmpty().sumOf { (_, debit) -> debit.amountCents },
        )
    }
}

internal fun topMerchants(
    debits: List<MonthlyDebit>,
    limit: Int = 5,
): List<MerchantTotal> =
    debits
        .groupBy { debit -> debit.merchantClean.trim().ifEmpty { "Unknown" } }
        .map { (name, rows) -> MerchantTotal(name, rows.sumOf { it.amountCents }) }
        .sortedByDescending { it.amountCents }
        .take(limit)
