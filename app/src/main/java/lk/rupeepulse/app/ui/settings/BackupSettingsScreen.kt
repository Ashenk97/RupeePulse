package lk.rupeepulse.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.theme.ElevatedContainer
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.PrimaryText
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.ui.security.readTextFile
import lk.rupeepulse.app.ui.security.writeTextFile

@Composable
fun BackupSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsSubScaffold(title = "Backup & Data", onBack = onBack) {
        SectionCard("Encrypted folder backup") { EncryptedBackupSection() }
        SectionCard("Export and restore") { ExportRestoreContent(viewModel = viewModel, notice = state.notice) }
    }
}

@Composable
private fun ExportRestoreContent(
    viewModel: SettingsViewModel,
    notice: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    val exportCsv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch { writeTextFile(context, uri, viewModel.exportAllCsv()) }
        }
    val exportJson =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch { writeTextFile(context, uri, viewModel.exportBackup()) }
        }
    val openJson =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            pendingRestore = readTextFile(context, uri)
        }
    Text(
        text = notice ?: "CSV is the filtered ledger. JSON is the full backup.",
        color = if (notice == null) SecondaryText else IncomeGreen,
        style = MaterialTheme.typography.bodyMedium,
    )
    Button(
        onClick = { exportCsv.launch("rupeepulse-transactions.csv") },
        colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
    ) { Text("Export CSV") }
    Button(
        onClick = { exportJson.launch("rupeepulse-backup.json") },
        colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
    ) { Text("Export JSON backup") }
    TextButton(onClick = { openJson.launch(arrayOf("application/json", "text/*")) }) {
        Text("Restore backup", color = SecondaryText)
    }
    pendingRestore?.let { raw ->
        RestoreDialog(
            onConfirm = {
                pendingRestore = null
                scope.launch { viewModel.restore(raw) }
            },
            onDismiss = { pendingRestore = null },
        )
    }
}

@Composable
private fun RestoreDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedContainer,
        title = { Text("Replace this ledger?", color = PrimaryText) },
        text = {
            Text(
                "Restore overwrites accounts, categories, rules, and transactions on this phone.",
                color = SecondaryText,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
            ) { Text("Restore") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SecondaryText) }
        },
    )
}
