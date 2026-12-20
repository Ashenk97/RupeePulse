@file:Suppress("MagicNumber")

package lk.rupeepulse.app.ui.components.charts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlin.math.abs

internal fun smoothSpline(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (index in 1 until points.size) {
        val previous = points[index - 1]
        val current = points[index]
        val midX = (previous.x + current.x) / 2f
        path.cubicTo(midX, previous.y, midX, current.y, current.x, current.y)
    }
    return path
}

fun compactRupees(cents: Long): String {
    val rupees = abs(cents) / 100.0
    return when {
        rupees >= MILLION -> String.format(java.util.Locale.US, "%.1fM", rupees / MILLION)
        rupees >= THOUSAND -> String.format(java.util.Locale.US, "%.1fk", rupees / THOUSAND)
        else -> rupees.toInt().toString()
    }
}

fun heroPan(suffix: String): String {
    val digits = suffix.filter { it.isDigit() }.takeLast(4)
    val tail = digits.ifBlank { "0000" }
    return "•••• •••• •••• $tail"
}

private const val THOUSAND = 1_000.0
private const val MILLION = 1_000_000.0
