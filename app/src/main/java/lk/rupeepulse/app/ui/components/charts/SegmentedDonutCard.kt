@file:Suppress("MagicNumber", "MatchingDeclarationName")

package lk.rupeepulse.app.ui.components.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.theme.MoneyAmountStyle
import lk.rupeepulse.app.core.theme.NavyTrackMuted
import lk.rupeepulse.app.core.theme.OceanDonutStops
import lk.rupeepulse.app.core.theme.TextPrimary
import lk.rupeepulse.app.core.theme.TextSecondary
import lk.rupeepulse.app.ui.components.bentoCard
import lk.rupeepulse.app.ui.format.lkr

data class DonutSlice(
    val label: String,
    val cents: Long,
    val color: Color,
)

@Composable
fun SegmentedDonutCard(
    title: String,
    slices: List<DonutSlice>,
    modifier: Modifier = Modifier,
) {
    val total = slices.sumOf { it.cents }
    val painted = if (slices.isEmpty() || total <= 0L) emptyList() else slices
    Column(
        modifier = modifier.fillMaxWidth().bentoCard(22.dp).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(modifier = Modifier.size(148.dp), contentAlignment = Alignment.Center) {
                DonutRing(slices = painted, total = total.coerceAtLeast(1L))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Total", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Text(lkr(total), style = MoneyAmountStyle, color = TextPrimary)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                painted.take(LEGEND_CAP).forEach { slice ->
                    val percent = if (total <= 0L) 0 else (slice.cents * 100 / total).toInt()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(slice.color))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                slice.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                maxLines = 1,
                            )
                            Text("$percent%", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        }
                        Text(lkr(slice.cents), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                }
            }
        }
    }
}

fun donutPalette(index: Int): Color = OceanDonutStops[index % OceanDonutStops.size]

@Composable
private fun DonutRing(
    slices: List<DonutSlice>,
    total: Long,
) {
    Canvas(modifier = Modifier.size(148.dp)) {
        val stroke = Stroke(width = 26.dp.toPx(), cap = StrokeCap.Butt)
        val inset = stroke.width / 2f
        val arc = Size(this.size.width - stroke.width, this.size.height - stroke.width)
        val origin = Offset(inset, inset)
        if (slices.isEmpty()) {
            drawArc(
                color = NavyTrackMuted,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = origin,
                size = arc,
                style = stroke,
            )
            return@Canvas
        }
        var start = -90f
        val gap = GAP_DEGREES
        val usable = 360f - gap * slices.size
        slices.forEach { slice ->
            val sweep = usable * slice.cents.toFloat() / total.toFloat()
            drawArc(
                color = slice.color,
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = origin,
                size = arc,
                style = stroke,
            )
            start += sweep + gap
        }
    }
}

private const val LEGEND_CAP = 5
private const val GAP_DEGREES = 2.4f
