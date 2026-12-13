package lk.rupeepulse.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lk.rupeepulse.app.core.domain.TimeframeHolder
import lk.rupeepulse.app.core.domain.TimeframeMode
import lk.rupeepulse.app.core.domain.bounds
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeframeSelectorBar(modifier: Modifier = Modifier) {
    val selection by TimeframeHolder.current.collectAsStateWithLifecycle()
    val zone = ZoneId.systemDefault()
    val label = selection.bounds(zone).label
    var picking by remember { mutableStateOf(false) }
    StepRow(label = label, modifier = modifier)
    ModePills(
        selected = selection.mode,
        onMode = { mode ->
            if (mode == TimeframeMode.CUSTOM_RANGE) {
                picking = true
            } else {
                TimeframeHolder.select(mode)
            }
        },
        modifier = modifier,
    )
    if (picking) {
        RangeDialog(
            onDismiss = { picking = false },
            onConfirm = { start, end ->
                TimeframeHolder.setCustom(start, end)
                picking = false
            },
        )
    }
}

@Composable
private fun StepRow(
    label: String,
    modifier: Modifier = Modifier,
) {
    var drag by remember { mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val threshold = with(LocalDensity.current) { SwipeSlop.toPx() }
    Row(
        modifier =
            modifier
                .background(SurfaceCard, RoundedCornerShape(PillRadius))
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = { drag = 0f },
                        onHorizontalDrag = { _, delta ->
                            drag += delta
                            val forward = drag <= -threshold
                            val backward = drag >= threshold
                            if (forward || backward) {
                                drag = 0f
                                TimeframeHolder.step(if (forward) 1 else -1)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                    )
                }.padding(horizontal = BarPad, vertical = BarPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BarPad),
    ) {
        IconButton(onClick = { TimeframeHolder.step(-1) }) {
            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous", tint = PrimaryText)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = PrimaryText,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { TimeframeHolder.step(1) }) {
            Icon(Icons.Outlined.ChevronRight, contentDescription = "Next", tint = PrimaryText)
        }
    }
}

@Composable
private fun ModePills(
    selected: TimeframeMode,
    onMode: (TimeframeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .horizontalScroll(rememberScrollState())
                .padding(top = BarPad),
        horizontalArrangement = Arrangement.spacedBy(BarPad),
    ) {
        TimeframeMode.entries.forEach { mode ->
            val active = mode == selected
            Surface(
                onClick = { onMode(mode) },
                color = if (active) IncomeGreen else SurfaceCard,
                shape = RoundedCornerShape(PillRadius),
            ) {
                Text(
                    text = modeCaption(mode),
                    modifier = Modifier.padding(horizontal = PillPad, vertical = BarPad),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) OledBlack else PrimaryText,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeDialog(
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate) -> Unit,
) {
    val state = rememberDateRangePickerState()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val start = state.selectedStartDateMillis
                    val end = state.selectedEndDateMillis
                    if (start != null && end != null) {
                        onConfirm(utcDate(start), utcDate(end))
                    }
                },
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    ) {
        DateRangePicker(state = state)
    }
}

private fun modeCaption(mode: TimeframeMode): String =
    when (mode) {
        TimeframeMode.DAY -> "Day"
        TimeframeMode.WEEK -> "Week"
        TimeframeMode.MONTH -> "Month"
        TimeframeMode.YEAR -> "Year"
        TimeframeMode.ALL_TIME -> "All"
        TimeframeMode.CUSTOM_RANGE -> "Range"
    }

private fun utcDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

private val SwipeSlop = 48.dp
private val PillRadius = 50.dp
private val BarPad = 4.dp
private val PillPad = 12.dp
