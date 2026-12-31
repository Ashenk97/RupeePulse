package lk.rupeepulse.app.ui.settings

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lk.rupeepulse.app.core.security.AirGapCheck
import lk.rupeepulse.app.core.security.KeystoreBacking
import lk.rupeepulse.app.core.security.LOCK_GRACE_IMMEDIATE_MINUTES
import lk.rupeepulse.app.core.security.LOCK_GRACE_LONG_MINUTES
import lk.rupeepulse.app.core.security.LOCK_GRACE_SHORT_MINUTES
import lk.rupeepulse.app.core.theme.AquaCyan
import lk.rupeepulse.app.core.theme.ExpenseRed
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.PillInk
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.service.NotificationAccessHelper
import lk.rupeepulse.app.ui.components.BentoSegmentedPillRow

@Composable
fun SecuritySettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val accessGranted = rememberNotificationAccess()
    SettingsSubScaffold(title = "Privacy & Security", onBack = onBack) {
        SectionCard("Appearance") {
            Text(
                text = "Theme",
                color = SecondaryText,
                style = MaterialTheme.typography.labelMedium,
            )
            BentoSegmentedPillRow(
                options = listOf("Midnight Navy", "Frosted Daylight"),
                selectedIndex = if (state.frostedDaylight) 1 else 0,
                onSelect = { viewModel.setFrostedDaylight(it == 1) },
            )
        }
        SectionCard("Privacy") {
            ToggleRow(
                title = "Biometric lock",
                detail = biometricStatus(context),
                checked = state.biometricEnabled,
                onChecked = viewModel::setBiometricLock,
            )
            Text(
                text = "Ask again after leaving the app",
                color = SecondaryText,
                style = MaterialTheme.typography.labelMedium,
            )
            GraceChips(selected = state.lockGraceMinutes, onSelect = viewModel::setLockGraceMinutes)
            ToggleRow(
                title = "Hide balances",
                detail = "Mask amounts as LKR ••••••",
                checked = state.hideBalances,
                onChecked = viewModel::setHideBalances,
            )
        }
        SectionCard("SMS notification access") { SmsAccessContent(accessGranted) }
        SectionCard("Background listener") { ListenerHealthSection() }
        AirGapDetails(listenerEnabled = accessGranted, backing = viewModel::keystoreBacking)
    }
}

@Composable
private fun rememberNotificationAccess(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(NotificationAccessHelper.isAccessGranted(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    granted = NotificationAccessHelper.isAccessGranted(context)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return granted
}

private fun biometricStatus(context: Context): String {
    val authenticators =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    return when (BiometricManager.from(context).canAuthenticate(authenticators)) {
        BiometricManager.BIOMETRIC_SUCCESS -> "Fingerprint, face, or device PIN"
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Set a PIN or fingerprint in system settings first"
        else -> "This device can't confirm it's you"
    }
}

@Composable
private fun GraceChips(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "Immediate" to LOCK_GRACE_IMMEDIATE_MINUTES,
            "5 min" to LOCK_GRACE_SHORT_MINUTES,
            "15 min" to LOCK_GRACE_LONG_MINUTES,
        ).forEach { (label, minutes) ->
            FilterChip(
                selected = selected == minutes,
                onClick = { onSelect(minutes) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun SmsAccessContent(accessGranted: Boolean) {
    val context = LocalContext.current
    val smsLabel = remember(context) { NotificationAccessHelper.defaultSmsLabel(context) }
    val smsMonitored = remember(context) { NotificationAccessHelper.defaultSmsIsMonitored(context) }
    Text(
        text = if (accessGranted) "Listener service: enabled" else "Listener service: not enabled",
        style = MaterialTheme.typography.bodyMedium,
        color = if (accessGranted) IncomeGreen else SecondaryText,
    )
    Text(
        text =
            if (accessGranted) {
                "Bank alerts are read from Google Messages notifications on this device"
            } else {
                "RupeePulse is not receiving bank notifications"
            },
        style = MaterialTheme.typography.bodyMedium,
        color = SecondaryText,
    )
    Text(
        text =
            if (smsMonitored) {
                "Default SMS app: $smsLabel"
            } else {
                "Default SMS app $smsLabel is outside the monitored list"
            },
        style = MaterialTheme.typography.labelMedium,
        color = if (smsMonitored) SecondaryText else ExpenseRed,
    )
    if (!accessGranted) {
        Button(
            onClick = { context.startActivity(NotificationAccessHelper.settingsIntent()) },
            colors = ButtonDefaults.buttonColors(containerColor = AquaCyan, contentColor = PillInk),
        ) {
            Text("Grant SMS Notification Access")
        }
    }
}

@Composable
private fun AirGapDetails(
    listenerEnabled: Boolean,
    backing: () -> KeystoreBacking,
) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var checks by remember { mutableStateOf<List<AirGapCheck>>(emptyList()) }
    LaunchedEffect(expanded, listenerEnabled) {
        if (!expanded) return@LaunchedEffect
        checks = withContext(Dispatchers.IO) { readAirGapChecks(context, backing(), listenerEnabled) }
    }
    SettingsPanel(
        title = "Encryption & Network Details",
        subtitle = "Device checks",
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        if (checks.isEmpty()) {
            Text("Checking this device…", color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
        }
        checks.forEach { check -> AirGapRow(check) }
    }
}

@Composable
private fun AirGapRow(check: AirGapCheck) {
    Column {
        Text(
            text = check.label,
            color = if (check.ok) IncomeGreen else ExpenseRed,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(check.detail, color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
    }
}
