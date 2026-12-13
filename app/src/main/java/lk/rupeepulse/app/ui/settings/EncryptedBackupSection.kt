@file:Suppress("MatchingDeclarationName")

package lk.rupeepulse.app.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import lk.rupeepulse.app.core.security.BackupCryptoManager
import lk.rupeepulse.app.core.security.BackupExportManager
import lk.rupeepulse.app.core.security.BackupFormatException
import lk.rupeepulse.app.core.security.DeviceNotes
import lk.rupeepulse.app.core.security.SettingsPreferences
import lk.rupeepulse.app.core.theme.IncomeGreen
import lk.rupeepulse.app.core.theme.OledBlack
import lk.rupeepulse.app.core.theme.SecondaryText
import lk.rupeepulse.app.core.time.AppClock
import lk.rupeepulse.app.service.runEncryptedBackup
import lk.rupeepulse.app.ui.security.readBytes
import lk.rupeepulse.app.ui.transactions.sheetFieldColors
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class EncryptedBackupViewModel
    @Inject
    constructor(
        private val crypto: BackupCryptoManager,
        private val backup: BackupExportManager,
        private val settings: SettingsPreferences,
        private val clock: AppClock,
    ) : ViewModel() {
        val notes: StateFlow<DeviceNotes> =
            settings.deviceNotes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeviceNotes())

        fun savePassphrase(value: String) {
            if (value.isNotBlank()) crypto.savePassphrase(value)
        }

        fun rememberFolder(
            context: android.content.Context,
            uri: Uri,
        ) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            crypto.saveFolder(uri)
        }

        fun backupNow(context: android.content.Context) {
            viewModelScope.launch {
                val status = runEncryptedBackup(context, crypto, backup, clock)
                settings.recordBackup(clock.now(), status)
            }
        }

        fun restore(
            context: android.content.Context,
            uri: Uri,
        ) {
            viewModelScope.launch {
                val status =
                    try {
                        backup.restore(crypto.openSnapshot(readBytes(context, uri)))
                        "Restored"
                    } catch (error: BackupFormatException) {
                        error.message ?: "Couldn't open that backup"
                    }
                settings.recordBackup(clock.now(), status)
            }
        }

        fun folderLabel(): String = crypto.folderUri()?.lastPathSegment ?: "No folder yet"

        fun backupLabel(
            notes: DeviceNotes,
            zoneLabel: String,
        ): String = "$zoneLabel · ${notes.lastBackupStatus ?: "No backup yet"}"
    }

@Composable
fun EncryptedBackupSection(viewModel: EncryptedBackupViewModel = hiltViewModel()) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var passphrase by remember { mutableStateOf("") }
    val folder =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) viewModel.rememberFolder(context, uri)
        }
    val restore =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.restore(context, uri)
        }
    val stamp =
        notes.lastBackupAt?.let { millis ->
            DateTimeFormatter
                .ofPattern("d MMM yyyy HH:mm", Locale.US)
                .format(Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()))
        } ?: "No backup yet"
    SectionCard(title = "Encrypted folder backup") {
        Text(
            text =
                "Pick Google Drive → RupeePulse Backups, or a folder on this phone. " +
                    "Drive sync stays in Android, so RupeePulse never uses the internet. " +
                    "The .rpbak file opens only with your recovery passphrase.",
            color = SecondaryText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(viewModel.folderLabel(), color = SecondaryText, style = MaterialTheme.typography.labelMedium)
        Text(
            text = viewModel.backupLabel(notes, stamp),
            color = SecondaryText,
            style = MaterialTheme.typography.labelMedium,
        )
        OutlinedTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Backup recovery passphrase") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            colors = sheetFieldColors(),
        )
        BackupActions(
            onSave = {
                viewModel.savePassphrase(passphrase)
                passphrase = ""
            },
            onFolder = { folder.launch(null) },
            onBackup = { viewModel.backupNow(context) },
            onRestore = { restore.launch(arrayOf("application/octet-stream", "*/*")) },
        )
    }
}

@Composable
private fun BackupActions(
    onSave: () -> Unit,
    onFolder: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onSave,
            colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
        ) { Text("Save passphrase") }
        Button(
            onClick = onFolder,
            colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
        ) { Text("Choose Google Drive or folder") }
        Button(
            onClick = onBackup,
            colors = ButtonDefaults.buttonColors(containerColor = IncomeGreen, contentColor = OledBlack),
        ) { Text("Backup Now to Google Drive / Folder") }
        TextButton(onClick = onRestore) { Text("Restore .rpbak", color = SecondaryText) }
    }
}
