package lk.rupeepulse.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.theme.AccentIndigo
import lk.rupeepulse.app.core.theme.PrimaryMint
import lk.rupeepulse.app.core.theme.TextPrimary
import lk.rupeepulse.app.core.theme.TextSecondary
import lk.rupeepulse.app.ui.format.lkr
import kotlin.math.roundToInt

@Composable
fun CashflowPulseChart(
    points: List<Long>,
    modifier: Modifier = Modifier,
) {
    if (points.size < 2) return
    var selected by remember(points) { mutableIntStateOf(-1) }
    val haptic = LocalHapticFeedback.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = if (selected in points.indices) lkr(points[selected]) else "30-day balance",
            style = MaterialTheme.typography.labelMedium,
            color = if (selected in points.indices) TextPrimary else TextSecondary,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Canvas(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .pointerInput(points) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val index = indexAt(offset.x, size.width.toFloat(), points.lastIndex)
                                selected = index
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onHorizontalDrag = { change, _ ->
                                val index = indexAt(change.position.x, size.width.toFloat(), points.lastIndex)
                                if (index != selected) {
                                    selected = index
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                change.consume()
                            },
                            onDragEnd = { selected = -1 },
                            onDragCancel = { selected = -1 },
                        )
                    },
        ) {
            val min = points.min()
            val max = points.max()
            val span = (max - min).coerceAtLeast(1L)
            val top = 10.dp.toPx()
            val bottom = size.height - 10.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
            val gridColor = TextSecondary.copy(alpha = GRID_ALPHA)
            for (step in 1..GRID_LINES) {
                val y = top + (bottom - top) * step / GRID_DIVISOR
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash,
                )
            }
            val coords =
                points.mapIndexed { index, cents ->
                    val x = if (points.size == 1) size.width / 2f else size.width * index / (points.size - 1)
                    val fraction = (cents - min).toFloat() / span.toFloat()
                    Offset(x, bottom - fraction * (bottom - top))
                }
            val line = smoothPath(coords)
            val fill =
                Path().apply {
                    addPath(line)
                    lineTo(coords.last().x, size.height)
                    lineTo(coords.first().x, size.height)
                    close()
                }
            drawPath(
                path = fill,
                brush =
                    Brush.verticalGradient(
                        listOf(
                            AccentIndigo.copy(alpha = FILL_TOP_ALPHA),
                            PrimaryMint.copy(alpha = FILL_MID_ALPHA),
                            Color.Transparent,
                        ),
                    ),
            )
            drawPath(
                path = line,
                brush = Brush.horizontalGradient(listOf(AccentIndigo, PrimaryMint)),
                style =
                    Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
            )
            val end = coords.last()
            drawCircle(color = PrimaryMint.copy(alpha = 0.28f), radius = 10.dp.toPx(), center = end)
            drawCircle(color = PrimaryMint, radius = 4.dp.toPx(), center = end)
            if (selected in coords.indices) {
                val point = coords[selected]
                drawLine(
                    color = AccentIndigo.copy(alpha = 0.4f),
                    start = Offset(point.x, 0f),
                    end = Offset(point.x, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
                val pillWidth = 22.dp.toPx()
                val pillHeight = 12.dp.toPx()
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(AccentIndigo, PrimaryMint)),
                    topLeft = Offset(point.x - pillWidth / 2f, point.y - pillHeight / 2f),
                    size = Size(pillWidth, pillHeight),
                    cornerRadius = CornerRadius(pillHeight / 2f, pillHeight / 2f),
                )
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 3.dp.toPx(), center = point)
            }
        }
    }
}

private fun indexAt(
    x: Float,
    width: Float,
    lastIndex: Int,
): Int {
    if (width <= 0f || lastIndex <= 0) return 0
    return (x / width * lastIndex).roundToInt().coerceIn(0, lastIndex)
}

private fun smoothPath(points: List<Offset>): Path {
    val path = Path()
    path.moveTo(points.first().x, points.first().y)
    for (index in 1 until points.size) {
        val previous = points[index - 1]
        val current = points[index]
        val midX = (previous.x + current.x) / 2f
        path.cubicTo(midX, previous.y, midX, current.y, current.x, current.y)
    }
    return path
}

private const val GRID_ALPHA = 0.18f
private const val FILL_TOP_ALPHA = 0.28f
private const val FILL_MID_ALPHA = 0.12f
private const val GRID_LINES = 3
private const val GRID_DIVISOR = 4f
