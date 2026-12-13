package lk.rupeepulse.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import kotlin.math.roundToInt

@Composable
fun BudgetCycleSection(viewModel: BudgetCycleViewModel = hiltViewModel()) {
    val saved by viewModel.startDay.collectAsStateWithLifecycle()
    var draft by remember(saved) { mutableIntStateOf(saved) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Starts on day $draft",
            style = MaterialTheme.typography.bodyMedium,
            color = PrimaryText,
        )
        Text(
            text = "Budgets run until the day before this next month. Days after 28 stay on the 28th.",
            style = MaterialTheme.typography.labelMedium,
            color = SecondaryText,
        )
        Slider(
            value = draft.toFloat(),
            onValueChange = { draft = it.roundToInt() },
            onValueChangeFinished = { viewModel.setDay(draft) },
            valueRange = CYCLE_MIN..CYCLE_MAX,
            steps = CYCLE_STEPS,
            modifier = Modifier.fillMaxWidth().height(CycleSliderHeight),
        )
    }
}

private const val CYCLE_STEPS = 26
private const val CYCLE_MIN = 1f
private const val CYCLE_MAX = 28f
private val CycleSliderHeight = 28.dp
