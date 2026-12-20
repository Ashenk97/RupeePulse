@file:Suppress("MagicNumber")

package lk.rupeepulse.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.theme.AquaCyan
import lk.rupeepulse.app.core.theme.CobaltBlue

@Composable
fun PulseMonogram(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(28.dp)) {
        val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        val path =
            androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.08f, h * 0.58f)
                lineTo(w * 0.28f, h * 0.58f)
                lineTo(w * 0.38f, h * 0.28f)
                lineTo(w * 0.52f, h * 0.78f)
                lineTo(w * 0.66f, h * 0.42f)
                lineTo(w * 0.78f, h * 0.58f)
                lineTo(w * 0.92f, h * 0.58f)
            }
        drawPath(
            path = path,
            brush = Brush.linearGradient(listOf(AquaCyan, CobaltBlue), start = Offset.Zero, end = Offset(w, h)),
            style = stroke,
        )
        drawCircle(
            color = AquaCyan,
            radius = 2.4.dp.toPx(),
            center = Offset(w * 0.92f, h * 0.58f),
        )
    }
}
