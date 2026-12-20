@file:Suppress("MagicNumber")

package lk.rupeepulse.app.ui.components.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.theme.AquaCyan
import lk.rupeepulse.app.core.theme.CobaltBlue
import lk.rupeepulse.app.core.theme.NavySurfaceElevated
import lk.rupeepulse.app.core.theme.TextPrimary
import lk.rupeepulse.app.core.theme.TextSecondary
import lk.rupeepulse.app.ui.components.bentoCard

@Composable
fun DualSplineComparisonChart(
    title: String,
    primary: List<Long>,
    comparison: List<Long>,
    labels: List<String>,
    modifier: Modifier = Modifier,
) {
    val count = minOf(primary.size, comparison.size, labels.size)
    if (count < 2) return
    val primaryTrim = primary.take(count)
    val comparisonTrim = comparison.take(count)
    val labelTrim = labels.take(count)
    Column(
        modifier = modifier.fillMaxWidth().bentoCard(22.dp).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
            val min = (primaryTrim + comparisonTrim).min()
            val max = (primaryTrim + comparisonTrim).max()
            val span = (max - min).coerceAtLeast(1L)
            val aqua = toOffsets(primaryTrim, size.width, size.height, min, span)
            val cobalt = toOffsets(comparisonTrim, size.width, size.height, min, span)
            drawFilled(aqua, AquaCyan)
            drawStroke(aqua, AquaCyan, 3.dp.toPx())
            drawStroke(cobalt, CobaltBlue, 2.5.dp.toPx())
            aqua.forEach { point ->
                drawCircle(color = AquaCyan.copy(alpha = 0.28f), radius = 8.dp.toPx(), center = point)
                drawCircle(color = AquaCyan, radius = 3.5.dp.toPx(), center = point)
            }
            cobalt.forEach { point ->
                drawCircle(color = CobaltBlue.copy(alpha = 0.28f), radius = 7.dp.toPx(), center = point)
                drawCircle(color = CobaltBlue, radius = 3.dp.toPx(), center = point)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            labelTrim.forEach { label ->
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(NavySurfaceElevated)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(AquaCyan, "Spend")
            LegendDot(CobaltBlue, "Inflow")
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFilled(
    coords: List<Offset>,
    color: Color,
) {
    val line = smoothSpline(coords)
    val fill =
        Path().apply {
            addPath(line)
            lineTo(coords.last().x, size.height)
            lineTo(coords.first().x, size.height)
            close()
        }
    drawPath(path = fill, brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), Color.Transparent)))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStroke(
    coords: List<Offset>,
    color: Color,
    width: Float,
) {
    drawPath(
        path = smoothSpline(coords),
        color = color,
        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun toOffsets(
    points: List<Long>,
    width: Float,
    height: Float,
    min: Long,
    span: Long,
): List<Offset> {
    val top = 10f
    val bottom = height - 8f
    return points.mapIndexed { index, cents ->
        val x = width * index / (points.size - 1)
        val fraction = (cents - min).toFloat() / span.toFloat()
        Offset(x, bottom - fraction * (bottom - top))
    }
}
