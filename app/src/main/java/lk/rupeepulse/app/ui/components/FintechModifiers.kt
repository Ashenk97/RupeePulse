package lk.rupeepulse.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.theme.RimLightBottom
import lk.rupeepulse.app.core.theme.RimLightTop
import lk.rupeepulse.app.core.theme.SurfaceCard

fun Modifier.fintechCard(cornerRadius: Dp = 20.dp): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        .background(SurfaceCard, shape)
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(listOf(RimLightTop, RimLightBottom)),
            shape = shape,
        )
}
