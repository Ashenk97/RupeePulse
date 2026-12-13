package lk.rupeepulse.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lk.rupeepulse.app.core.theme.Hairline
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.theme.TransferBlue

private val IllustrationHeight = 140.dp

@Composable
fun EmptyTransactionsIllustration(modifier: Modifier = Modifier) {
    val scan = rememberInfiniteTransition(label = "receiptScan")
    val beam by scan.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.78f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "beam",
    )
    Canvas(modifier.illustrationSize()) {
        val card = Size(size.width * 0.42f, size.height * 0.72f)
        val origin = Offset((size.width - card.width) / 2f, (size.height - card.height) / 2f)
        val radius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
        drawRoundRect(color = SurfaceCard, topLeft = origin, size = card, cornerRadius = radius)
        drawRoundRect(
            color = Hairline,
            topLeft = origin,
            size = card,
            cornerRadius = radius,
            style = Stroke(width = 1.dp.toPx()),
        )
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        val inset = 16.dp.toPx()
        repeat(3) { index ->
            val y = origin.y + inset + index * 16.dp.toPx()
            drawLine(
                color = Hairline,
                start = Offset(origin.x + inset, y),
                end = Offset(origin.x + card.width - inset, y),
                strokeWidth = 2.dp.toPx(),
                pathEffect = dash,
                cap = StrokeCap.Round,
            )
        }
        val beamY = origin.y + card.height * beam
        drawLine(
            color = IncomeGreen,
            start = Offset(origin.x + 8.dp.toPx(), beamY),
            end = Offset(origin.x + card.width - 8.dp.toPx(), beamY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun EmptyAccountsIllustration(modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier.illustrationSize()) {
        val card = Size(size.width * 0.46f, size.height * 0.42f)
        val backOrigin = Offset(size.width * 0.22f, size.height * 0.16f)
        val frontOrigin = Offset(size.width * 0.32f, size.height * 0.38f)
        val radius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
        drawRoundRect(SurfaceCard, backOrigin, card, radius)
        drawRoundRect(Hairline, backOrigin, card, radius, style = Stroke(1.dp.toPx()))
        drawRoundRect(SurfaceCard, frontOrigin, card, radius)
        drawRoundRect(Hairline, frontOrigin, card, radius, style = Stroke(1.dp.toPx()))
        val label = measurer.measure("**0000", TextStyle(color = SecondaryText, fontSize = 14.sp))
        drawText(
            label,
            topLeft =
                Offset(
                    frontOrigin.x + 14.dp.toPx(),
                    frontOrigin.y + card.height - label.size.height - 12.dp.toPx(),
                ),
        )
        val beacon = Offset(frontOrigin.x + card.width - 18.dp.toPx(), frontOrigin.y + 18.dp.toPx())
        drawCircle(color = TransferBlue.copy(alpha = 0.18f), radius = 14.dp.toPx(), center = beacon)
        drawCircle(
            color = TransferBlue,
            radius = 14.dp.toPx(),
            center = beacon,
            style = Stroke(width = 1.dp.toPx()),
        )
        val arm = 5.dp.toPx()
        drawLine(
            TransferBlue,
            beacon.copy(x = beacon.x - arm),
            beacon.copy(x = beacon.x + arm),
            1.6.dp.toPx(),
            StrokeCap.Round,
        )
        drawLine(
            TransferBlue,
            beacon.copy(y = beacon.y - arm),
            beacon.copy(y = beacon.y + arm),
            1.6.dp.toPx(),
            StrokeCap.Round,
        )
    }
}

@Composable
fun EmptyBudgetsIllustration(
    modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color = IncomeGreen,
) {
    Canvas(modifier.illustrationSize()) {
        val radius = size.minDimension * 0.32f
        val center = Offset(size.width / 2f, size.height / 2f + 6.dp.toPx())
        val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = Hairline,
            startAngle = 150f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = stroke,
        )
        drawArc(
            color = accent,
            startAngle = 150f,
            sweepAngle = 36f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = stroke,
        )
        val markerAngle = Math.toRadians(150.0 + 36.0)
        val marker =
            Offset(
                x = center.x + radius * kotlin.math.cos(markerAngle).toFloat(),
                y = center.y + radius * kotlin.math.sin(markerAngle).toFloat(),
            )
        drawCircle(color = accent, radius = 5.dp.toPx(), center = marker)
    }
}

@Composable
fun EmptySubscriptionsIllustration(modifier: Modifier = Modifier) {
    val radar = rememberInfiniteTransition(label = "radar")
    val pulse by radar.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "pulse",
    )
    Canvas(modifier.illustrationSize()) {
        val tile = Size(size.width * 0.34f, size.height * 0.62f)
        val origin = Offset(size.width * 0.18f, (size.height - tile.height) / 2f)
        val radius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
        drawRoundRect(SurfaceCard, origin, tile, radius)
        drawRoundRect(Hairline, origin, tile, radius, style = Stroke(1.dp.toPx()))
        val cell = 8.dp.toPx()
        val gap = 6.dp.toPx()
        repeat(3) { row ->
            repeat(3) { column ->
                val cellOrigin =
                    Offset(
                        origin.x + 12.dp.toPx() + column * (cell + gap),
                        origin.y + 14.dp.toPx() + row * (cell + gap),
                    )
                drawRoundRect(
                    color = Hairline,
                    topLeft = cellOrigin,
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }
        val hub = Offset(size.width * 0.72f, size.height * 0.5f)
        drawCircle(
            color = TransferBlue.copy(alpha = (1f - pulse) * 0.45f),
            radius = 22.dp.toPx() * pulse,
            center = hub,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawArc(
            color = TransferBlue,
            startAngle = 40f,
            sweepAngle = 260f,
            useCenter = false,
            topLeft = Offset(hub.x - 16.dp.toPx(), hub.y - 16.dp.toPx()),
            size = Size(32.dp.toPx(), 32.dp.toPx()),
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
        )
        val arrow = Offset(hub.x + 12.dp.toPx(), hub.y - 10.dp.toPx())
        drawLine(TransferBlue, arrow, arrow + Offset(0f, 8.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
        drawLine(TransferBlue, arrow, arrow + Offset(-6.dp.toPx(), 3.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
fun EmptySearchIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier.illustrationSize()) {
        val base = size.height * 0.72f
        val bars = listOf(0.28f, 0.46f, 0.22f, 0.38f)
        bars.forEachIndexed { index, fraction ->
            val barHeight = size.height * fraction
            val left = size.width * (0.18f + index * 0.1f)
            drawRoundRect(
                color = Hairline,
                topLeft = Offset(left, base - barHeight),
                size = Size(14.dp.toPx(), barHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
        }
        val lens = Offset(size.width * 0.62f, size.height * 0.42f)
        val lensRadius = 18.dp.toPx()
        drawCircle(
            color = SurfaceCard,
            radius = lensRadius,
            center = lens,
        )
        drawCircle(
            color = IncomeGreen,
            radius = lensRadius,
            center = lens,
            style = Stroke(width = 2.dp.toPx()),
        )
        val handleStart = lens + Offset(lensRadius * 0.7f, lensRadius * 0.7f)
        drawLine(
            color = IncomeGreen,
            start = handleStart,
            end = handleStart + Offset(16.dp.toPx(), 16.dp.toPx()),
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun Modifier.illustrationSize(): Modifier = fillMaxWidth().height(IllustrationHeight)
