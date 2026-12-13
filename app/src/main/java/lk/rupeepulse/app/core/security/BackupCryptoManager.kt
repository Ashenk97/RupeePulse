package lk.rupeepulse.app.core.security

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Arrays
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupCryptoManager
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs: SharedPreferences = encryptedPrefs(context)

        fun hasPassphrase(): Boolean = !prefs.getString(KEY_PASSPHRASE, null).isNullOrEmpty()

        fun savePassphrase(value: String) {
            prefs.edit().putString(KEY_PASSPHRASE, value.trim()).apply()
        }

        fun folderUri(): Uri? = prefs.getString(KEY_FOLDER, null)?.let(Uri::parse)

        fun saveFolder(uri: Uri) {
            prefs.edit().putString(KEY_FOLDER, uri.toString()).apply()
        }

        fun sealSnapshot(json: String): ByteArray = withPassphrase { sealBackup(json.toByteArray(Charsets.UTF_8), it) }

        fun openSnapshot(bytes: ByteArray): String = withPassphrase { openBackup(bytes, it).toString(Charsets.UTF_8) }

        private fun <T> withPassphrase(block: (CharArray) -> T): T {
            val raw = prefs.getString(KEY_PASSPHRASE, null)
            if (raw.isNullOrEmpty()) error("Add a recovery passphrase")
            val chars = raw.toCharArray()
            return try {
                block(chars)
            } finally {
                Arrays.fill(chars, '\u0000')
            }
        }

        private companion object {
            const val KEY_PASSPHRASE = "backup_passphrase"
            const val KEY_FOLDER = "backup_folder_uri"
        }
    }

private fun encryptedPrefs(context: Context): SharedPreferences {
    val masterKey =
        MasterKey
            .Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    return EncryptedSharedPreferences.create(
        context,
        FILE_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
}

private const val FILE_NAME = "rupee_pulse_backup_secrets"
