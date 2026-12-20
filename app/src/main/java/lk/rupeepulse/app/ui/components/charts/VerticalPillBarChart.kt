@file:Suppress("MagicNumber", "MatchingDeclarationName")

package lk.rupeepulse.app.ui.components.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.theme.AquaCyan
import lk.rupeepulse.app.core.theme.CobaltBlue
import lk.rupeepulse.app.core.theme.NavySurface
import lk.rupeepulse.app.core.theme.PillBarMuted
import lk.rupeepulse.app.core.theme.TextPrimary
import lk.rupeepulse.app.core.theme.TextSecondary
import lk.rupeepulse.app.ui.components.bentoCard

data class PillBarPoint(
    val label: String,
    val cents: Long,
    val highlighted: Boolean = false,
)

@Composable
fun VerticalPillBarChart(
    title: String,
    points: List<PillBarPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val peak = points.maxOf { it.cents }.coerceAtLeast(1L)
    Column(
        modifier = modifier.fillMaxWidth().bentoCard(22.dp).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Row(
            modifier = Modifier.fillMaxWidth().height(160.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            points.forEach { point ->
                val fraction = (point.cents.toFloat() / peak.toFloat()).coerceIn(0.08f, 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(36.dp).fillMaxHeight(),
                ) {
                    if (point.highlighted) {
                        Text(
                            text = compactRupees(point.cents),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(NavySurface)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    } else {
                        Spacer(Modifier.height(18.dp))
                    }
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .width(18.dp)
                                    .fillMaxHeight(fraction)
                                    .clip(BarShape)
                                    .background(
                                        if (point.highlighted) {
                                            Brush.verticalGradient(listOf(AquaCyan, CobaltBlue))
                                        } else {
                                            Brush.verticalGradient(listOf(PillBarMuted, PillBarMuted))
                                        },
                                    ),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(point.label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                }
            }
        }
    }
}

private val BarShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
