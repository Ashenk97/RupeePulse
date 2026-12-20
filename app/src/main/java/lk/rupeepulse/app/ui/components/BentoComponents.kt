@file:Suppress("MagicNumber")

package lk.rupeepulse.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.theme.AquaCyan
import lk.rupeepulse.app.core.theme.CobaltBlue
import lk.rupeepulse.app.core.theme.LocalRupeePulseColors
import lk.rupeepulse.app.core.theme.NavyBorderRim
import lk.rupeepulse.app.core.theme.NavySurface
import lk.rupeepulse.app.core.theme.NavyTrackMuted
import lk.rupeepulse.app.core.theme.PillInk
import lk.rupeepulse.app.core.theme.PillTrackInset
import lk.rupeepulse.app.core.theme.TextPrimary
import lk.rupeepulse.app.core.theme.TextSecondary

fun Modifier.bentoCard(cornerRadius: Dp = 22.dp): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .shadow(
            elevation = 6.dp,
            shape = shape,
            ambientColor = Color(SHADOW),
            spotColor = Color(SHADOW),
        ).clip(shape)
        .background(NavySurface, shape)
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(listOf(NavyBorderRim, NavyTrackMuted)),
            shape = shape,
        )
}

fun Modifier.bentoCardThemed(
    cornerRadius: Dp = 22.dp,
    fill: Color,
    rimTop: Color,
    rimBottom: Color,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .shadow(
            elevation = 6.dp,
            shape = shape,
            ambientColor = Color(SHADOW),
            spotColor = Color(SHADOW),
        ).clip(shape)
        .background(fill, shape)
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(listOf(rimTop, rimBottom)),
            shape = shape,
        )
}

@Composable
fun Modifier.screenBento(cornerRadius: Dp = 22.dp): Modifier {
    val colors = LocalRupeePulseColors.current
    return bentoCardThemed(
        cornerRadius = cornerRadius,
        fill = colors.card,
        rimTop = if (colors.daylight) colors.border else NavyBorderRim,
        rimBottom = if (colors.daylight) colors.track else NavyTrackMuted,
    )
}

@Composable
fun BentoSegmentedPillRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(PillShape)
                .background(PillTrackInset)
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selectedIndex
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(PillShape)
                        .background(
                            brush =
                                if (active) {
                                    Brush.horizontalGradient(listOf(AquaCyan, CobaltBlue))
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                },
                        ).clickable { onSelect(index) }
                        .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (active) PillInk else TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun CircularRingBadge(
    percent: Int,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val clamped = percent.coerceIn(0, 100)
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2f
            val arc = Size(this.size.width - stroke.width, this.size.height - stroke.width)
            val origin = Offset(inset, inset)
            drawArc(
                color = NavyTrackMuted,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = origin,
                size = arc,
                style = stroke,
            )
            drawArc(
                color = AquaCyan,
                startAngle = -90f,
                sweepAngle = 360f * clamped / 100f,
                useCenter = false,
                topLeft = origin,
                size = arc,
                style = stroke,
            )
        }
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary,
        )
    }
}

private val PillShape = RoundedCornerShape(50)
private const val SHADOW = 0x59000000L
