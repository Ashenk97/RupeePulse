package lk.rupeepulse.app.service

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import lk.rupeepulse.app.core.security.BackupCryptoManager
import lk.rupeepulse.app.core.security.BackupExportManager
import lk.rupeepulse.app.core.time.AppClock
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val BACKUP_FILE_PREFIX = "rupeepulse_backup_"

internal suspend fun runEncryptedBackup(
    context: Context,
    crypto: BackupCryptoManager,
    backup: BackupExportManager,
    clock: AppClock,
): String {
    val folder = crypto.folderUri()
    return when {
        folder == null -> "Choose a folder"
        !crypto.hasPassphrase() -> "Add a recovery passphrase"
        else -> sealIntoFolder(context, crypto, backup, clock, folder)
    }
}

private suspend fun sealIntoFolder(
    context: Context,
    crypto: BackupCryptoManager,
    backup: BackupExportManager,
    clock: AppClock,
    folder: Uri,
): String =
    try {
        val stamp =
            DateTimeFormatter
                .ofPattern("yyyyMMdd", Locale.US)
                .format(Instant.ofEpochMilli(clock.now()).atZone(clock.zone()))
        val written =
            writeSnapshot(
                context,
                folder,
                "$BACKUP_FILE_PREFIX$stamp.rpbak",
                crypto.sealSnapshot(backup.exportBackup()),
            )
        if (written) "Saved" else "Couldn't write the backup"
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        "Couldn't write the backup"
    }

private fun writeSnapshot(
    context: Context,
    treeUri: Uri,
    name: String,
    bytes: ByteArray,
): Boolean {
    val tree = DocumentFile.fromTreeUri(context, treeUri)
    val created = tree?.createFile("application/octet-stream", name)
    val opened = created?.let { context.contentResolver.openOutputStream(it.uri) }
    if (tree != null && opened != null) {
        opened.use { stream -> stream.write(bytes) }
        tree
            .listFiles()
            .filter { file ->
                val label = file.name.orEmpty()
                label.startsWith(BACKUP_FILE_PREFIX) && label.contains(".rpbak")
            }.sortedByDescending { it.name }
            .drop(BACKUP_KEEP)
            .forEach { it.delete() }
    }
    return tree != null && opened != null
}

private const val BACKUP_KEEP = 4
