package lk.rupeepulse.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.ui.format.lkr
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AccountsSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<SettingsAccount?>(null) }
    SettingsSubScaffold(title = "Accounts & Cards", onBack = onBack) {
        SectionCard("Bank accounts") {
            if (state.accounts.isEmpty()) {
                Text("No accounts yet", color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            }
            state.accounts.forEach { account ->
                AccountRow(account = account, onClick = { editing = account })
            }
        }
        SectionCard("Merge duplicate") { MergeAccountSection() }
        SectionCard("Exchange rates") {
            Text(
                text = state.notice ?: "NTB buying rate, LKR per 1 unit. Updates daily at 10:00.",
                color = if (state.notice == null) SecondaryText else IncomeGreen,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = lastRateUpdateLabel(state.ratesUpdatedAt),
                color = SecondaryText,
                style = MaterialTheme.typography.labelMedium,
            )
            Button(
                onClick = { viewModel.refreshNtbRates() },
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) { Text("Update NTB rates") }
            state.rates.forEach { (code, value) ->
                RateRow(code = code, initial = value, onSave = { viewModel.saveRate(code, it) })
            }
        }
    }
    editing?.let { account ->
        AccountEditor(
            account = account,
            onDismiss = { editing = null },
            onSave = { name, balance, limit, archived, statementDay, dueDay, type ->
                viewModel.saveAccount(
                    AccountEdit(account.id, name, balance, limit, archived, statementDay, dueDay, type),
                )
                editing = null
            },
            onDelete = {
                viewModel.deleteAccount(account.id)
                editing = null
            },
        )
    }
}

@Composable
private fun AccountRow(
    account: SettingsAccount,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(account.displayName, color = PrimaryText, style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (account.archived) "Archived" else account.type.name,
                color = SecondaryText,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Text(lkr(account.balanceCents), color = PrimaryText, style = MaterialTheme.typography.bodyMedium)
    }
}

private val RATE_UPDATED_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm").withZone(ZoneId.of("Asia/Colombo"))

private fun lastRateUpdateLabel(updatedAt: Long?): String =
    if (updatedAt == null) {
        "NTB rates have not been fetched yet"
    } else {
        "Last NTB update ${RATE_UPDATED_FORMAT.format(Instant.ofEpochMilli(updatedAt))}"
    }
