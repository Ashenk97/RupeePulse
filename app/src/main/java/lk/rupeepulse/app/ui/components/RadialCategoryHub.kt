package lk.rupeepulse.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.domain.AccountScope
import lk.rupeepulse.app.core.domain.CategoryMonthTotal
import lk.rupeepulse.app.core.domain.ScopeChoice
import lk.rupeepulse.app.core.theme.BalanceAmountStyle
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.ui.format.categoryIcon
import lk.rupeepulse.app.ui.format.lkr
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class HubFlow { EXPENSES, INCOME }

data class RadialHubModel(
    val accountLabel: String,
    val balanceCents: Long,
    val choices: List<ScopeChoice>,
    val categories: List<CategoryMonthTotal>,
    val onScope: (AccountScope) -> Unit,
)

@Composable
fun RadialCategoryHub(
    model: RadialHubModel,
    onCategory: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var flow by remember { mutableStateOf(HubFlow.EXPENSES) }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var appeared by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(SWEEP_MS),
        label = "hubSweep",
    )
    LaunchedEffect(Unit) { appeared = true }
    val nodes = orbitNodes(model.categories, flow)
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(modifier = modifier.fillMaxWidth().aspectRatio(1f)) {
        val side = maxWidth
        Box(modifier = Modifier.size(side)) {
            HubRing(
                nodes = nodes,
                selectedId = selectedId,
                progress = progress,
                onSelect = { categoryId ->
                    selectedId = categoryId
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
            )
            HubNodes(
                side = side,
                nodes = nodes,
                selectedId = selectedId,
                onTap = { categoryId ->
                    selectedId = categoryId
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCategory(categoryId, flow == HubFlow.INCOME)
                },
            )
            HubCore(
                model = model,
                flow = flow,
                onFlow = { flow = it },
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun HubRing(
    nodes: List<OrbitNode>,
    selectedId: Long?,
    progress: Float,
    onSelect: (Long) -> Unit,
) {
    val slices = remember(nodes) { slicesOf(nodes) }
    Canvas(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(NodeReach)
                .pointerInput(slices) {
                    detectTapGestures { offset ->
                        val hit = sliceAt(offset, Size(size.width.toFloat(), size.height.toFloat()), slices)
                        if (hit != null) onSelect(hit)
                    }
                },
    ) {
        val diameter = size.minDimension
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arc = Size(diameter, diameter)
        if (slices.isEmpty()) {
            drawArc(
                color = Hairline,
                startAngle = START_ANGLE,
                sweepAngle = FULL_CIRCLE,
                useCenter = false,
                topLeft = topLeft,
                size = arc,
                style = Stroke(width = RingStroke.toPx(), cap = StrokeCap.Round),
            )
            return@Canvas
        }
        val gap = gapDegrees(RingGap.toPx(), diameter)
        var cursor = START_ANGLE
        slices.forEach { slice ->
            val sweep = (slice.fraction * FULL_CIRCLE * progress - gap).coerceAtLeast(0f)
            val width = if (slice.categoryId == selectedId) RingStroke.toPx() * SELECTED_WIDTH else RingStroke.toPx()
            drawArc(
                color = slice.color,
                startAngle = cursor,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arc,
                style = Stroke(width = width, cap = StrokeCap.Round),
            )
            cursor += slice.fraction * FULL_CIRCLE
        }
    }
}

@Composable
private fun BoxScope.HubNodes(
    side: Dp,
    nodes: List<OrbitNode>,
    selectedId: Long?,
    onTap: (Long) -> Unit,
) {
    if (nodes.isEmpty()) return
    nodes.forEachIndexed { index, node ->
        val angle = START_ANGLE + index * (FULL_CIRCLE / nodes.size)
        Surface(
            onClick = { onTap(node.categoryId) },
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .offset {
                        val radius = (side.toPx() - BadgeSize.toPx()) / 2f
                        val radians = Math.toRadians(angle.toDouble())
                        IntOffset(
                            x = (cos(radians) * radius).roundToInt(),
                            y = (sin(radians) * radius).roundToInt(),
                        )
                    }.size(BadgeSize),
            shape = CircleShape,
            color = SurfaceCard,
            contentColor = if (node.categoryId == selectedId) parseHex(node.colorHex) else PrimaryText,
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = categoryIcon(node.iconName),
                    contentDescription = node.name,
                    modifier = Modifier.size(IconSize),
                )
                Text(
                    text = "${node.percent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText,
                )
            }
        }
    }
}

@Composable
private fun HubCore(
    model: RadialHubModel,
    flow: HubFlow,
    onFlow: (HubFlow) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AccountScopeMenu(label = model.accountLabel, choices = model.choices, onSelect = model.onScope)
        AnimatedRupeeText(
            text = lkr(model.balanceCents),
            style = BalanceAmountStyle,
            color = PrimaryText,
        )
        FlowToggle(flow = flow, onFlow = onFlow)
    }
}

@Composable
private fun FlowToggle(
    flow: HubFlow,
    onFlow: (HubFlow) -> Unit,
) {
    Row {
        FlowPill("Expenses", flow == HubFlow.EXPENSES, ExpenseRed) { onFlow(HubFlow.EXPENSES) }
        FlowPill("Income", flow == HubFlow.INCOME, IncomeGreen) { onFlow(HubFlow.INCOME) }
    }
}

@Composable
private fun FlowPill(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.padding(horizontal = PillGap),
        onClick = onClick,
        color = if (selected) color else OledBlack,
        contentColor = if (selected) OledBlack else color,
        shape = CircleShape,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = PillPad, vertical = PillGap),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private const val SELECTED_WIDTH = 1.25f
private const val SWEEP_MS = 700
private val RingStroke = 18.dp
private val RingGap = 2.dp
private val NodeReach = 56.dp
private val BadgeSize = 52.dp
private val IconSize = 18.dp
private val PillGap = 4.dp
private val PillPad = 12.dp
