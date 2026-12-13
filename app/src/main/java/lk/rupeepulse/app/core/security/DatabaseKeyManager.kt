package lk.rupeepulse.app.core.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedFile
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

private const val DB_KEY_STORE = "rupee_pulse_db_key"
private const val WRAP_ALIAS = "rupee_pulse_db_wrap"
private const val GCM_IV_BYTES = 12
private const val GCM_TAG_BITS = 128

val Context.dbKeyDataStore: DataStore<Preferences> by preferencesDataStore(name = DB_KEY_STORE)

/**
 * 32-byte SQLCipher passphrase. Android Keystore (StrongBox, then TEE) wraps it.
 * The wrapped bytes live in DataStore and in a security-crypto EncryptedFile.
 */
@Singleton
class DatabaseKeyManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val store = context.dbKeyDataStore

        suspend fun passphrase(): ByteArray =
            withContext(Dispatchers.IO) {
                val stored = store.data.first()[WRAPPED]
                val wrapped =
                    when {
                        stored != null -> Base64.decode(stored, Base64.NO_WRAP)
                        else -> readSealed()
                    }
                if (wrapped != null) {
                    return@withContext unwrap(wrapped)
                }
                val fresh = ByteArray(PASSPHRASE_BYTES).also { SecureRandom().nextBytes(it) }
                val sealed = wrap(fresh)
                writeSealed(sealed)
                store.edit { prefs ->
                    prefs[WRAPPED] = Base64.encodeToString(sealed, Base64.NO_WRAP)
                }
                sealed.fill(0)
                fresh
            }

        fun keystoreBacking(): KeystoreBacking {
            return try {
                val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                val key = keyStore.getKey(WRAP_ALIAS, null) as? SecretKey ?: return KeystoreBacking.MISSING
                val factory = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
                val info = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        info.securityLevel == KeyProperties.SECURITY_LEVEL_STRONGBOX -> KeystoreBacking.STRONGBOX
                    info.isInsideSecureHardware -> KeystoreBacking.TEE
                    else -> KeystoreBacking.SOFTWARE
                }
            } catch (_: Exception) {
                KeystoreBacking.MISSING
            }
        }

        fun sealString(plain: String): String {
            val sealed = wrap(plain.toByteArray(Charsets.UTF_8))
            return try {
                Base64.encodeToString(sealed, Base64.NO_WRAP)
            } finally {
                sealed.fill(0)
            }
        }

        fun openString(encoded: String): String? =
            try {
                val wrapped = Base64.decode(encoded, Base64.NO_WRAP)
                val plain = unwrap(wrapped)
                try {
                    plain.toString(Charsets.UTF_8)
                } finally {
                    plain.fill(0)
                }
            } catch (_: Exception) {
                null
            }

        private fun wrap(plain: ByteArray): ByteArray {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, wrappingKey())
            val iv = cipher.iv
            val body = cipher.doFinal(plain)
            return iv + body
        }

        private fun unwrap(wrapped: ByteArray): ByteArray {
            require(wrapped.size > GCM_IV_BYTES) { "Wrapped database key is truncated" }
            val iv = wrapped.copyOfRange(0, GCM_IV_BYTES)
            val body = wrapped.copyOfRange(GCM_IV_BYTES, wrapped.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, wrappingKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            return cipher.doFinal(body)
        }

        private fun wrappingKey(): SecretKey {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            (keyStore.getKey(WRAP_ALIAS, null) as? SecretKey)?.let { return it }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    generator.init(keySpec(strongBox = true))
                    return generator.generateKey()
                } catch (_: Exception) {
                    keyStore.deleteEntry(WRAP_ALIAS)
                }
            }
            generator.init(keySpec(strongBox = false))
            return generator.generateKey()
        }

        private fun keySpec(strongBox: Boolean): KeyGenParameterSpec {
            val builder =
                KeyGenParameterSpec
                    .Builder(
                        WRAP_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setRandomizedEncryptionRequired(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && strongBox) {
                builder.setIsStrongBoxBacked(true)
            }
            return builder.build()
        }

        private fun sealedFile(): File {
            val dir = File(context.filesDir, "secure")
            dir.mkdirs()
            return File(dir, "rupee_pulse_db_key.bin")
        }

        private fun encryptedFile(): EncryptedFile {
            val masterKey =
                MasterKey
                    .Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .setRequestStrongBoxBacked(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
                    .build()
            return EncryptedFile
                .Builder(
                    context,
                    sealedFile(),
                    masterKey,
                    EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB,
                ).build()
        }

        private fun readSealed(): ByteArray? {
            val file = sealedFile()
            if (!file.exists() || file.length() == 0L) return null
            return encryptedFile().openFileInput().use { it.readBytes() }
        }

        private fun writeSealed(wrapped: ByteArray) {
            val file = sealedFile()
            if (file.exists()) file.delete()
            encryptedFile().openFileOutput().use { it.write(wrapped) }
        }

        private companion object {
            const val ANDROID_KEYSTORE = "AndroidKeyStore"
            const val TRANSFORMATION = "AES/GCM/NoPadding"
            const val PASSPHRASE_BYTES = 32
            val WRAPPED = stringPreferencesKey("wrapped_passphrase")
        }
    }
