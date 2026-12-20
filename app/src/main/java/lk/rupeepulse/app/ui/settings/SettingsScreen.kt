@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package lk.rupeepulse.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lk.rupeepulse.app.BuildConfig
import lk.rupeepulse.app.core.theme.AquaCyan
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.PillInk
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.debug.BankSmsPreset
import lk.rupeepulse.app.ui.components.fintechCard

/** Settings hub: four tappable rows, each opening a focused sub-screen. */
@Composable
fun SettingsScreen(
    onAccounts: () -> Unit,
    onCategories: () -> Unit,
    onSecurity: () -> Unit,
    onBackup: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HubRow(Icons.Outlined.AccountBalance, "Accounts & Cards", "Balances, merging, exchange rates", onAccounts)
        HubRow(Icons.Outlined.Category, "Categories & Rules", "Categories, merchant rules, budget cycle", onCategories)
        HubRow(Icons.Outlined.Lock, "Privacy & Security", "Biometric lock, hidden balances, listener", onSecurity)
        HubRow(Icons.Outlined.CloudUpload, "Backup & Data", "Encrypted backup, CSV and JSON export", onBackup)
        if (BuildConfig.DEBUG) {
            DebugSmsRow()
        }
    }
}

@Composable
private fun HubRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .fintechCard(16.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(ElevatedContainer, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = AquaCyan)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = PrimaryText)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = SecondaryText, maxLines = 1)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = SecondaryText)
    }
}

@Composable
private fun DebugSmsRow(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    HubRow(Icons.Outlined.BugReport, "Debug SMS Simulator", "Debug builds only", onClick = { open = true })
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }, containerColor = ElevatedContainer) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text =
                        state.notice
                            ?: (
                                "Preset alerts use the live ingestion path, so the ledger, " +
                                    "budgets, and home-screen widget update."
                            ),
                    color = SecondaryText,
                    style = MaterialTheme.typography.bodyMedium,
                )
                BankSmsPreset.entries.forEach { preset ->
                    Button(
                        onClick = { viewModel.simulateBankSms(preset) },
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = AquaCyan,
                                contentColor = PillInk,
                            ),
                    ) {
                        Text(preset.label)
                    }
                }
            }
        }
    }
}
