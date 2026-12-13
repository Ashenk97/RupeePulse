package lk.rupeepulse.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import lk.rupeepulse.app.core.theme.AccentIndigo
import lk.rupeepulse.app.core.theme.DockFill
import lk.rupeepulse.app.core.theme.ObsidianBg
import lk.rupeepulse.app.core.theme.PrimaryMint
import lk.rupeepulse.app.core.theme.RimLightTop
import lk.rupeepulse.app.core.theme.TextMuted
import lk.rupeepulse.app.core.theme.TextPrimary

@Composable
fun FloatingNavDock(
    selected: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(DockHeight)
                    .clip(RoundedCornerShape(DockRadius))
                    .background(DockFill)
                    .border(1.dp, RimLightTop, RoundedCornerShape(DockRadius))
                    .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockTab(TopLevelDestination.Dashboard, selected, onSelect)
            DockTab(TopLevelDestination.Transactions, selected, onSelect)
            Spacer(Modifier.width(OrbSlot))
            DockTab(TopLevelDestination.Budgets, selected, onSelect)
            DockTab(TopLevelDestination.Settings, selected, onSelect)
        }
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-10).dp)
                    .size(OrbSize)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(AccentIndigo, PrimaryMint)))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onQuickAdd,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "Quick add",
                tint = ObsidianBg,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun DockTab(
    destination: TopLevelDestination,
    selected: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
) {
    val active = destination == selected
    Column(
        modifier =
            Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { onSelect(destination) },
                ).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = destination.label,
            tint = if (active) PrimaryMint else TextMuted,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) TextPrimary else TextMuted,
        )
    }
}

private val DockHeight = 64.dp
private val DockRadius = 28.dp
private val OrbSize = 56.dp
private val OrbSlot = 56.dp
