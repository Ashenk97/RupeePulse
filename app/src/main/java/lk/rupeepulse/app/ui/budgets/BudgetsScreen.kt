package lk.rupeepulse.app.ui.budgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import lk.rupeepulse.app.core.domain.parseAmountCents
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.theme.TransferBlue
import lk.rupeepulse.app.core.theme.UtilizationAmber
import lk.rupeepulse.app.ui.components.EmptyBudgetsIllustration
import lk.rupeepulse.app.ui.components.OledEmptyState
import lk.rupeepulse.app.ui.format.HIDDEN_LKR
import lk.rupeepulse.app.ui.format.LocalHideBalances
import lk.rupeepulse.app.ui.format.categoryIcon
import lk.rupeepulse.app.ui.format.lkr
import lk.rupeepulse.app.ui.goals.SavingsGoalsSection
import lk.rupeepulse.app.ui.subscriptions.RenewalCard
import lk.rupeepulse.app.ui.subscriptions.SubscriptionsUiState
import lk.rupeepulse.app.ui.subscriptions.SubscriptionsViewModel
import lk.rupeepulse.app.ui.transactions.sheetFieldColors
import java.text.DecimalFormat
import kotlin.math.roundToLong

@Composable
fun BudgetsScreen(
    onOpenSubscriptions: () -> Unit = {},
    viewModel: BudgetsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bills by hiltViewModel<SubscriptionsViewModel>().uiState.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CategoryBudgetUi?>(null) }
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SavingsGoalsSection()
        SummaryCard(state.summary)
        Text("Categories", style = MaterialTheme.typography.titleMedium, color = PrimaryText)
        state.categories.forEach { category ->
            CategoryBudgetCard(category, onClick = { editing = category })
        }
        Text("Daily spending", style = MaterialTheme.typography.titleMedium, color = PrimaryText)
        DailySpendChart(state.daily)
        UpcomingBillsSection(bills, onOpenSubscriptions)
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
    editing?.let { category ->
        BudgetCapDialog(
            category = category,
            onDismiss = { editing = null },
            onSave = { cents ->
                viewModel.updateBudget(category.id, cents)
                editing = null
            },
        )
    }
}

@Composable
private fun UpcomingBillsSection(
    state: SubscriptionsUiState,
    onOpenAll: () -> Unit,
) {
    Text("Upcoming Bills & Subscriptions", style = MaterialTheme.typography.titleMedium, color = PrimaryText)
    if (state.renewals.isEmpty()) {
        Text(
            text = "A merchant that repeats about every month or week will show up here.",
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
        )
    } else {
        Text(
            text = "${lkr(state.monthlyCents)} a month",
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
        )
        state.renewals.forEach { renewal -> RenewalCard(renewal) }
        TextButton(onClick = onOpenAll) {
            Text("See all", color = IncomeGreen)
        }
    }
}

@Composable
private fun SummaryCard(summary: BudgetSummaryUi) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(summary.monthLabel, style = MaterialTheme.typography.labelLarge, color = SecondaryText)
            Text(lkr(summary.spentCents), style = MoneyAmountStyle, color = PrimaryText)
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
            Text(
                text =
                    if (summary.remainingCents >= 0) {
                        "${lkr(summary.remainingCents)} left"
                    } else {
                        "${lkr(-summary.remainingCents)} over"
                    },
                style = MaterialTheme.typography.labelMedium,
                color = SecondaryText,
            )
        }
    }
}

@Composable
private fun CategoryBudgetCard(
    category: CategoryBudgetUi,
    onClick: () -> Unit,
) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
        color = SurfaceCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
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
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                )
                Text(
                    text = percentLabel(category.pace, category.budgetCents),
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
                        "${lkr(category.spentCents)} of ${lkr(category.budgetCents)}"
                    },
                style = MaterialTheme.typography.labelMedium,
                color = SecondaryText,
            )
        }
    }
}

@Composable
private fun BudgetBar(pace: BudgetPace) {
    val progress by animateFloatAsState(
        targetValue = pace.fraction,
        animationSpec = tween(durationMillis = BAR_SWEEP_MS),
        label = "budgetProgress",
    )
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(MarkerTrack)) {
        LinearProgressIndicator(
            progress = { progress },
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(BarHeight),
            color = toneColor(pace.tone),
            trackColor = Hairline,
            drawStopIndicator = {},
        )
        Box(
            modifier =
                Modifier
                    .offset(x = maxWidth * pace.markerPercent / MARKER_SCALE)
                    .width(MarkerWidth)
                    .height(MarkerTrack)
                    .background(PrimaryText),
        )
    }
}

@Composable
private fun DailySpendChart(days: List<DaySpend>) {
    if (LocalHideBalances.current) {
        Text(text = HIDDEN_LKR, style = MaterialTheme.typography.titleMedium, color = SecondaryText)
    } else {
        DailySpendChartBody(days)
    }
}

@Composable
private fun DailySpendChartBody(days: List<DaySpend>) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val x = days.map { it.day }
    val y = days.map { it.amountCents }
    LaunchedEffect(days) {
        modelProducer.runTransaction {
            columnSeries { series(x, y) }
            lineSeries { series(x, y) }
        }
    }
    val dayFormatter = remember { CartesianValueFormatter.decimal(DecimalFormat("#")) }
    val moneyFormatter =
        remember {
            CartesianValueFormatter { _, value, _ ->
                val rupees = value.roundToLong() / 100
                "%,d".format(java.util.Locale.US, rupees)
            }
        }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        CartesianChartHost(
            chart =
                rememberCartesianChart(
                    rememberColumnCartesianLayer(
                        ColumnCartesianLayer.ColumnProvider.series(
                            rememberLineComponent(fill = fill(ExpenseRed), thickness = 8.dp),
                        ),
                    ),
                    rememberLineCartesianLayer(
                        LineCartesianLayer.LineProvider.series(
                            LineCartesianLayer.Line(
                                LineCartesianLayer.LineFill.single(fill(TransferBlue)),
                            ),
                        ),
                    ),
                    startAxis = VerticalAxis.rememberStart(valueFormatter = moneyFormatter),
                    bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = dayFormatter),
                ),
            modelProducer = modelProducer,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(12.dp),
        )
    }
}

@Composable
private fun MerchantLeaderboard(merchants: List<MerchantTotal>) {
    val top = merchants.first().amountCents.coerceAtLeast(1L)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            merchants.forEachIndexed { index, merchant ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = SecondaryText,
                            modifier = Modifier.padding(end = 10.dp),
                        )
                        Text(
                            text = merchant.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = PrimaryText,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = lkr(merchant.amountCents),
                            style = MoneyAmountStyle,
                            color = PrimaryText,
                        )
                    }
                    if (!LocalHideBalances.current) {
                        LinearProgressIndicator(
                            progress = { merchant.amountCents.toFloat() / top.toFloat() },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                            color = TransferBlue,
                            trackColor = Hairline,
                            drawStopIndicator = {},
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetCapDialog(
    category: CategoryBudgetUi,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit,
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
                    text = "Monthly cap in rupees. Zero clears it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Monthly cap") },
                    singleLine = true,
                    colors = sheetFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { cents?.let(onSave) },
                enabled = cents != null,
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SecondaryText)
            }
        },
    )
}

private const val BAR_SWEEP_MS = 600
private const val MARKER_SCALE = 100
private val MarkerTrack = 10.dp
private val BarHeight = 6.dp
private val MarkerWidth = 2.dp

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
