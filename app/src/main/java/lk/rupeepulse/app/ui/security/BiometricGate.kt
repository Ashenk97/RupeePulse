package lk.rupeepulse.app.ui.security

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.security.BiometricLockManager
import lk.rupeepulse.app.core.security.LockGate
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText

@Composable
fun BiometricGate(
    lockManager: BiometricLockManager,
    content: @Composable () -> Unit,
) {
    val activity = LocalActivity.current as? FragmentActivity
    if (activity == null) {
        content()
        return
    }
    val gate by lockManager.lockGate.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    DisposableEffect(activity, lockManager) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> lockManager.onStop()
                    Lifecycle.Event.ON_START -> scope.launch { lockManager.onForeground() }
                    else -> Unit
                }
            }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(lockManager) { lockManager.onForeground() }
    DisposableEffect(Unit) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        content()
        if (gate != LockGate.Open) {
            if (gate == LockGate.Locked) {
                LockScreen(onUnlock = { lockManager.authenticate(activity) })
                LaunchedEffect(gate) { lockManager.authenticate(activity) }
            } else {
                Box(modifier = Modifier.fillMaxSize().background(OledBlack).blockTouches())
            }
        }
    }
}

@Composable
private fun Modifier.blockTouches(): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return clickable(interaction, indication = null) {}
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(OledBlack)
                .blockTouches()
                .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("RupeePulse", style = MaterialTheme.typography.headlineMedium, color = PrimaryText)
        Text(
            text = "Unlock to see your ledger",
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
        )
        Button(
            onClick = onUnlock,
            colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
        ) {
            Text("Unlock")
        }
    }
}
