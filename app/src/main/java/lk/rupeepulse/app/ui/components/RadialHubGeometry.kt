package lk.rupeepulse.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import lk.rupeepulse.app.core.domain.CategoryMonthTotal
import kotlin.math.PI
import kotlin.math.atan2

internal data class OrbitNode(
    val categoryId: Long,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val percent: Int,
    val cents: Long,
)

internal data class DrawnSlice(
    val categoryId: Long,
    val color: Color,
    val fraction: Float,
)

internal fun orbitNodes(
    categories: List<CategoryMonthTotal>,
    flow: HubFlow,
): List<OrbitNode> {
    val pool =
        if (flow == HubFlow.EXPENSES) {
            categories.filter { !it.income && it.name != "Transfers" }
        } else {
            categories.filter { it.income }
        }.take(NODE_CAP)
    val total = pool.sumOf { centsOf(it, flow) }
    return pool.map { category ->
        val cents = centsOf(category, flow)
        OrbitNode(
            categoryId = category.categoryId,
            name = category.name,
            iconName = category.iconName,
            colorHex = category.colorHex,
            percent = if (total == 0L) 0 else ((cents * PERCENT_SCALE) / total).toInt(),
            cents = cents,
        )
    }
}

internal fun slicesOf(nodes: List<OrbitNode>): List<DrawnSlice> {
    val total = nodes.sumOf { it.cents }
    if (total == 0L) return emptyList()
    return nodes.filter { it.cents > 0L }.map { node ->
        DrawnSlice(
            categoryId = node.categoryId,
            color = parseHex(node.colorHex),
            fraction = node.cents.toFloat() / total.toFloat(),
        )
    }
}

internal fun gapDegrees(
    gapPx: Float,
    diameter: Float,
): Float {
    if (diameter <= 0f) return 0f
    return gapPx / (PI.toFloat() * diameter) * FULL_CIRCLE
}

internal fun sliceAt(
    offset: Offset,
    canvas: Size,
    slices: List<DrawnSlice>,
): Long? {
    val center = Offset(canvas.width / 2f, canvas.height / 2f)
    val degrees =
        Math
            .toDegrees(
                atan2((offset.y - center.y).toDouble(), (offset.x - center.x).toDouble()),
            ).toFloat()
    var fromStart = degrees - START_ANGLE
    while (fromStart < 0f) fromStart += FULL_CIRCLE
    var cursor = 0f
    for (slice in slices) {
        val end = cursor + slice.fraction * FULL_CIRCLE
        if (fromStart >= cursor && fromStart < end) return slice.categoryId
        cursor = end
    }
    return null
}

internal fun parseHex(hex: String): Color {
    val normalized = hex.removePrefix("#")
    val argb =
        when (normalized.length) {
            HEX_RGB -> "FF$normalized"
            HEX_ARGB -> normalized
            else -> FALLBACK_ARGB
        }
    return Color(argb.toLong(HEX_RADIX))
}

private fun centsOf(
    category: CategoryMonthTotal,
    flow: HubFlow,
): Long = if (flow == HubFlow.EXPENSES) category.expenseCents else category.incomeCents

internal const val FULL_CIRCLE = 360f
internal const val START_ANGLE = -90f

private const val NODE_CAP = 10
private const val PERCENT_SCALE = 100L
private const val HEX_RGB = 6
private const val HEX_ARGB = 8
private const val HEX_RADIX = 16
private const val FALLBACK_ARGB = "FF9CA3AF"
