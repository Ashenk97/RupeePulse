@file:Suppress("MatchingDeclarationName")

package lk.rupeepulse.app.ui.settings

import android.content.Intent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import lk.rupeepulse.app.core.security.ListenerHealthGuard
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.theme.SurfaceCard
import lk.rupeepulse.app.core.time.AppClock
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class ListenerHealthUi(
    val restricted: Boolean = false,
    val connected: String = "Not yet",
    val seen: String = "Not yet",
    val captureIssue: String? = null,
)

@HiltViewModel
class ListenerHealthViewModel
    @Inject
    constructor(
        private val guard: ListenerHealthGuard,
        private val clock: AppClock,
    ) : ViewModel() {
        private val tick = MutableStateFlow(0)

        val ui =
            combine(guard.notes, tick) { notes, _ ->
                ListenerHealthUi(
                    restricted = guard.batteryRestricted(),
                    connected = stamp(notes.listenerConnectedAt),
                    seen = stamp(notes.notificationSeenAt),
                    captureIssue = notes.lastCaptureIssue,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListenerHealthUi())

        fun refresh() {
            tick.update { it + 1 }
        }

        fun allowBattery(context: android.content.Context) {
            context.startActivity(guard.batteryIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        private fun stamp(millis: Long?): String {
            if (millis == null) return "Not yet"
            return DateTimeFormatter
                .ofPattern("d MMM yyyy HH:mm", Locale.US)
                .format(Instant.ofEpochMilli(millis).atZone(clock.zone()))
        }
    }

@Composable
fun ListenerHealthSection(viewModel: ListenerHealthViewModel = hiltViewModel()) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    RefreshOnResume(viewModel::refresh)
    val battery = if (state.restricted) "Battery optimization is restricting background capture" else "Unrestricted"
    Text(
        battery,
        color = if (state.restricted) ExpenseRed else IncomeGreen,
        style = MaterialTheme.typography.bodyMedium,
    )
    Text(
        "Listener connected: ${state.connected}",
        color = SecondaryText,
        style = MaterialTheme.typography.labelMedium,
    )
    Text("Last bank alert seen: ${state.seen}", color = SecondaryText, style = MaterialTheme.typography.labelMedium)
    val captureIssue = state.captureIssue
    if (!captureIssue.isNullOrBlank()) {
        Text(
            captureIssue,
            color = ExpenseRed,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "On this phone open Settings, Notifications, Advanced settings, and turn off Suggest actions and replies for notifications. Then send a new bank SMS.",
            color = SecondaryText,
            style = MaterialTheme.typography.labelMedium,
        )
    }
    if (state.restricted) {
        Button(
            onClick = { viewModel.allowBattery(context) },
            colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
        ) { Text("Allow background capture") }
    }
}

@Composable
fun BatteryOptimizationBanner(
    modifier: Modifier = Modifier,
    viewModel: ListenerHealthViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    RefreshOnResume(viewModel::refresh)
    if (!state.restricted) return
    Surface(modifier = modifier.fillMaxWidth(), color = SurfaceCard) {
        androidx.compose.foundation.layout.Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Battery optimization is restricting background SMS capture.",
                color = PrimaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = { viewModel.allowBattery(context) },
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) { Text("Allow background capture") }
        }
    }
}

@Composable
private fun RefreshOnResume(onResume: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) onResume()
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
