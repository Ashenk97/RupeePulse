@file:Suppress("MagicNumber", "MatchingDeclarationName")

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
import lk.rupeepulse.app.core.theme.BalanceAmountStyle
import lk.rupeepulse.app.core.theme.CobaltBlue
import lk.rupeepulse.app.core.theme.CoralSoft
import lk.rupeepulse.app.core.theme.HeroNavyEnd
import lk.rupeepulse.app.core.theme.HeroNavyStart
import lk.rupeepulse.app.core.theme.TealMint
import lk.rupeepulse.app.core.theme.TextPrimary
import lk.rupeepulse.app.core.theme.TextSecondary
import lk.rupeepulse.app.ui.components.AnimatedRupeeText
import lk.rupeepulse.app.ui.components.CircularRingBadge
import lk.rupeepulse.app.ui.format.lkr

data class BalanceWaveModel(
    val balanceCents: Long,
    val maskedPan: String,
    val budgetLoadPercent: Int,
    val wave: List<Long>,
    val changeCents: Long,
)

@Composable
fun BalanceWaveCard(
    model: BalanceWaveModel,
    modifier: Modifier = Modifier,
) {
    val changeColor = if (model.changeCents >= 0) TealMint else CoralSoft
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(HeroNavyStart, HeroNavyEnd)))
                .padding(top = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(model.maskedPan, style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                AnimatedRupeeText(text = lkr(model.balanceCents), style = BalanceAmountStyle, color = TextPrimary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularRingBadge(percent = model.budgetLoadPercent.coerceIn(0, 100))
                Text("Budget", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            }
        }
        DualWave(points = model.wave, modifier = Modifier.fillMaxWidth().height(72.dp))
        Text(
            text = "Actual Change ${lkr(model.changeCents, signed = true)}",
            style = MaterialTheme.typography.labelLarge,
            color = changeColor,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun DualWave(
    points: List<Long>,
    modifier: Modifier = Modifier,
) {
    if (points.size < 2) {
        Box(modifier)
        return
    }
    Canvas(modifier = modifier) {
        val primary = toOffsets(points, size.width, size.height)
        val secondary = toOffsets(offsetSeries(points), size.width, size.height)
        drawWave(secondary, CobaltBlue.copy(alpha = 0.55f), CobaltBlue.copy(alpha = 0.12f), 2.dp.toPx())
        drawWave(primary, AquaCyan, AquaCyan.copy(alpha = 0.18f), 2.5.dp.toPx())
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWave(
    coords: List<Offset>,
    stroke: Color,
    fill: Color,
    width: Float,
) {
    if (coords.size < 2) return
    val line = smoothSpline(coords)
    val area =
        Path().apply {
            addPath(line)
            lineTo(coords.last().x, size.height)
            lineTo(coords.first().x, size.height)
            close()
        }
    drawPath(path = area, brush = Brush.verticalGradient(listOf(fill, Color.Transparent)))
    drawPath(
        path = line,
        color = stroke,
        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun offsetSeries(points: List<Long>): List<Long> =
    points.mapIndexed { index, value ->
        value + (index % 3 - 1) * value / WAVE_OFFSET
    }

private const val WAVE_OFFSET = 40

private fun toOffsets(
    points: List<Long>,
    width: Float,
    height: Float,
): List<Offset> {
    val min = points.min()
    val span = (points.max() - min).coerceAtLeast(1L)
    val top = 8f
    val bottom = height - 6f
    return points.mapIndexed { index, cents ->
        val x = if (points.size == 1) width / 2f else width * index / (points.size - 1)
        val fraction = (cents - min).toFloat() / span.toFloat()
        Offset(x, bottom - fraction * (bottom - top))
    }
}
