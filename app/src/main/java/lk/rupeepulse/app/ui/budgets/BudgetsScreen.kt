package lk.rupeepulse.app.ui.budgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.AccountScope
import lk.rupeepulse.app.core.domain.AccountScopeHolder
import lk.rupeepulse.app.core.domain.parseAmountCents
import lk.rupeepulse.app.core.theme.AquaCyan
import lk.rupeepulse.app.core.theme.CobaltBlue
import lk.rupeepulse.app.core.theme.CoralSoft
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.NavyTrackMuted
import lk.rupeepulse.app.core.theme.PillInk
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.UtilizationAmber
import lk.rupeepulse.app.ui.components.BentoSegmentedPillRow
import lk.rupeepulse.app.ui.components.CircularRingBadge
import lk.rupeepulse.app.ui.components.EmptyBudgetsIllustration
import lk.rupeepulse.app.ui.components.OledEmptyState
import lk.rupeepulse.app.ui.components.charts.DonutSlice
import lk.rupeepulse.app.ui.components.charts.DualSplineComparisonChart
import lk.rupeepulse.app.ui.components.charts.PillBarPoint
import lk.rupeepulse.app.ui.components.charts.SegmentedDonutCard
import lk.rupeepulse.app.ui.components.charts.VerticalPillBarChart
import lk.rupeepulse.app.ui.components.charts.donutPalette
import lk.rupeepulse.app.ui.components.fintechCard
import lk.rupeepulse.app.ui.format.categoryIcon
import lk.rupeepulse.app.ui.format.lkr
import lk.rupeepulse.app.ui.goals.SavingsGoalsSection
import lk.rupeepulse.app.ui.subscriptions.RenewalCard
import lk.rupeepulse.app.ui.subscriptions.SubscriptionsViewModel
import lk.rupeepulse.app.ui.transactions.QuickCalculatorSheet
import lk.rupeepulse.app.ui.transactions.QuickEntrySeed
import lk.rupeepulse.app.ui.transactions.sheetFieldColors

private enum class BudgetsLens { Budgets, Insights, Bills }

@Composable
fun BudgetsScreen(
    onOpenSubscriptions: () -> Unit = {},
    viewModel: BudgetsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bills by hiltViewModel<SubscriptionsViewModel>().uiState.collectAsStateWithLifecycle()
    var lens by rememberSaveable { mutableStateOf(BudgetsLens.Budgets.name) }
    var editing by remember { mutableStateOf<CategoryBudgetUi?>(null) }
    var quickSeed by remember { mutableStateOf<QuickEntrySeed?>(null) }
    PlanScaffold(
        lens = BudgetsLens.valueOf(lens),
        onLens = { lens = it.name },
        state = state,
        bills = bills,
        onOpenSubscriptions = onOpenSubscriptions,
        onEdit = { editing = it },
        onQuickSeed = { quickSeed = it },
    )
    editing?.let { category ->
        BudgetCapDialog(
            category = category,
            onDismiss = { editing = null },
            onSave = { cents ->
                viewModel.updateBudget(category.id, cents)
                editing = null
            },
            onPause = { paused ->
                viewModel.setPaused(category.id, paused)
                editing = null
            },
        )
    }
    quickSeed?.let { seed ->
        QuickCalculatorSheet(onDismiss = { quickSeed = null }, seed = seed)
    }
}

@Composable
@Suppress("LongParameterList")
private fun PlanScaffold(
    lens: BudgetsLens,
    onLens: (BudgetsLens) -> Unit,
    state: BudgetsUiState,
    bills: lk.rupeepulse.app.ui.subscriptions.SubscriptionsUiState,
    onOpenSubscriptions: () -> Unit,
    onEdit: (CategoryBudgetUi) -> Unit,
    onQuickSeed: (QuickEntrySeed) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BentoSegmentedPillRow(
            options = listOf("Budgets", "Insights", "Bills"),
            selectedIndex = lens.ordinal,
            onSelect = { onLens(BudgetsLens.entries[it]) },
        )
        when (lens) {
            BudgetsLens.Budgets -> {
                SavingsGoalsSection()
                SummaryCard(state.summary)
                Text("Categories", style = MaterialTheme.typography.titleMedium, color = PrimaryText)
                state.categories.forEach { category ->
                    CategoryBudgetCard(category, onClick = { onEdit(category) })
                }
            }
            BudgetsLens.Insights -> {
                InsightsLens(state = state, onQuickSeed = onQuickSeed)
                Text("Top merchants", style = MaterialTheme.typography.titleMedium, color = PrimaryText)
                if (state.merchants.isEmpty()) {
                    OledEmptyState(
                        illustration = { EmptyBudgetsIllustration() },
                        title = "No spending this month",
                        subtitle = "Set a category cap and the pace gauge will fill in as debits arrive.",
                    )
                } else {
                    MerchantLeaderboard(state.merchants)
                }
            }
            BudgetsLens.Bills -> UpcomingBillsSection(bills, onOpenSubscriptions)
        }
    }
}

@Composable
private fun InsightsLens(
    state: BudgetsUiState,
    onQuickSeed: (QuickEntrySeed) -> Unit,
) {
    val peak = state.monthFlows.maxOfOrNull { it.spendCents } ?: 0L
    VerticalPillBarChart(
        title = "Monthly spend",
        points =
            state.monthFlows.mapIndexed { index, flow ->
                PillBarPoint(
                    label = flow.label,
                    cents = flow.spendCents,
                    highlighted = flow.spendCents == peak || index == state.monthFlows.lastIndex,
                )
            },
    )
    SegmentedDonutCard(
        title = "Costs & budgets",
        slices =
            state.categories
                .filter { it.spentCents > 0L }
                .take(DONUT_SLICES)
                .mapIndexed { index, category ->
                    DonutSlice(category.name, category.spentCents, donutPalette(index))
                },
    )
    DualSplineComparisonChart(
        title = "Compare costs",
        primary = state.monthFlows.map { it.spendCents },
        comparison = state.monthFlows.map { it.inflowCents },
        labels = state.monthFlows.map { it.label },
    )
    state.categories.firstOrNull()?.let { category ->
        TextButton(
            onClick = {
                val scoped = AccountScopeHolder.current.value
                onQuickSeed(
                    QuickEntrySeed(
                        categoryId = category.id,
                        accountId = (scoped as? AccountScope.Account)?.id,
                        type = TransactionType.DEBIT,
                    ),
                )
            },
        ) { Text("Log ${category.name}", color = AquaCyan) }
    }
}

@Composable
private fun UpcomingBillsSection(
    state: lk.rupeepulse.app.ui.subscriptions.SubscriptionsUiState,
    onOpenAll: () -> Unit,
) {
    Text("Upcoming bills", style = MaterialTheme.typography.titleMedium, color = PrimaryText)
    if (state.renewals.isEmpty()) {
        Text(
            text = "A merchant that repeats about every month or week will show up here.",
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
        )
    } else {
        Text("${lkr(state.monthlyCents)} a month", style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
        state.renewals.forEach { renewal -> RenewalCard(renewal) }
        TextButton(onClick = onOpenAll) { Text("See all", color = IncomeGreen) }
    }
}

@Composable
private fun SummaryCard(summary: BudgetSummaryUi) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .fintechCard(20.dp)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(summary.monthLabel, style = MaterialTheme.typography.labelLarge, color = SecondaryText)
                Text(lkr(summary.spentCents), style = MoneyAmountStyle, color = PrimaryText)
            }
            CircularRingBadge(percent = summary.pace.percent.coerceIn(0, PERCENT_CAP))
        }
        Text(
            text = "of ${lkr(summary.budgetedCents)} budgeted",
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
        )
        BudgetBar(summary.pace)
        Text(
            text = "Safe to spend ${lkr(summary.dailyAllowanceCents)} / day · ${dayLabel(summary.daysLeft)}",
            style = MaterialTheme.typography.bodyMedium,
            color = if (summary.remainingCents < 0) ExpenseRed else IncomeGreen,
        )
    }
}

@Composable
private fun CategoryBudgetCard(
    category: CategoryBudgetUi,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .fintechCard(16.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = categoryIcon(category.iconName),
                contentDescription = null,
                tint = parseHex(category.colorHex),
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = category.name,
                style = MaterialTheme.typography.titleMedium,
                color = PrimaryText,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            )
            Text(
                text = category.statusLabel.ifBlank { percentLabel(category.pace, category.budgetCents) },
                style = MaterialTheme.typography.labelLarge,
                color = toneColor(category.pace.tone),
            )
        }
        BudgetBar(category.pace)
        Text(
            text =
                if (category.budgetCents == 0L) {
                    "${lkr(category.spentCents)} spent · tap to set a cap"
                } else {
                    "${lkr(category.spentCents)} of ${lkr(category.budgetCents)} · " +
                        percentLabel(category.pace, category.budgetCents)
                },
            style = MaterialTheme.typography.labelMedium,
            color = SecondaryText,
        )
    }
}

@Composable
private fun BudgetBar(pace: BudgetPace) {
    val progress by animateFloatAsState(
        targetValue = pace.fraction,
        animationSpec = tween(durationMillis = BAR_SWEEP_MS),
        label = "budgetProgress",
    )
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .background(NavyTrackMuted, CapsuleShape),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth(progress)
                    .height(BarHeight)
                    .background(
                        brush =
                            if (pace.tone == BudgetTone.OVER) {
                                Brush.horizontalGradient(listOf(CoralSoft, CoralSoft))
                            } else {
                                Brush.horizontalGradient(listOf(AquaCyan, CobaltBlue))
                            },
                        shape = CapsuleShape,
                    ),
        )
    }
}

@Composable
private fun MerchantLeaderboard(merchants: List<MerchantTotal>) {
    val top = merchants.first().amountCents.coerceAtLeast(1L)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .fintechCard(20.dp)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        merchants.forEachIndexed { index, merchant ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.labelLarge,
                        color = SecondaryText,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                    Text(
                        merchant.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = PrimaryText,
                        modifier = Modifier.weight(1f),
                    )
                    Text(lkr(merchant.amountCents), style = MoneyAmountStyle, color = PrimaryText)
                }
                LinearProgressIndicator(
                    progress = { merchant.amountCents.toFloat() / top.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = AquaCyan,
                    trackColor = NavyTrackMuted,
                    drawStopIndicator = {},
                )
            }
        }
    }
}

@Composable
private fun BudgetCapDialog(
    category: CategoryBudgetUi,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit,
    onPause: (Boolean) -> Unit,
) {
    var text by remember(category.id) { mutableStateOf(centsToInput(category.budgetCents)) }
    val cents = parseAmountCents(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedContainer,
        title = { Text(category.name, color = PrimaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Monthly cap in rupees. Zero clears it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                )
                if (category.lastCycleSpentCents > 0L) {
                    Text(
                        "Last cycle ${lkr(category.lastCycleSpentCents)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText,
                    )
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Monthly cap") },
                    singleLine = true,
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                )
                TextButton(onClick = { onPause(!category.paused) }) {
                    Text(if (category.paused) "Resume budget" else "Pause budget", color = AquaCyan)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { cents?.let(onSave) },
                enabled = cents != null,
                colors = ButtonDefaults.buttonColors(containerColor = AquaCyan, contentColor = PillInk),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SecondaryText) }
        },
    )
}

private const val BAR_SWEEP_MS = 600
private const val DONUT_SLICES = 5
private const val PERCENT_CAP = 100
private val BarHeight = 8.dp
private val CapsuleShape = RoundedCornerShape(percent = 50)

private fun toneColor(tone: BudgetTone): Color =
    when (tone) {
        BudgetTone.CALM -> IncomeGreen
        BudgetTone.WATCH -> UtilizationAmber
        BudgetTone.OVER -> ExpenseRed
    }

private fun percentLabel(
    pace: BudgetPace,
    budgetCents: Long,
): String = if (budgetCents <= 0L) "No cap" else "${pace.percent}%"

private fun dayLabel(daysLeft: Int): String = if (daysLeft == 1) "1 day left" else "$daysLeft days left"

internal fun centsToInput(cents: Long): String {
    val negative = cents < 0
    val absolute = if (negative) -cents else cents
    val rupees = absolute / 100
    val fraction = (absolute % 100).toInt()
    val body =
        if (fraction == 0) {
            rupees.toString()
        } else {
            String.format(java.util.Locale.US, "%d.%02d", rupees, fraction)
        }
    return if (negative) "-$body" else body
}

private fun parseHex(hex: String): Color {
    val normalized = hex.removePrefix("#")
    val argb =
        when (normalized.length) {
            6 -> "FF$normalized"
            8 -> normalized
            else -> "FF9CA3AF"
        }
    return Color(argb.toLong(16))
}
