package lk.rupeepulse.app.core.security

import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

const val BACKUP_MAGIC: String = "RPBAK1"

fun sealBackup(
    plaintext: ByteArray,
    passphrase: CharArray,
): ByteArray {
    val salt = ByteArray(SALT_BYTES)
    val iv = ByteArray(IV_BYTES)
    java.security.SecureRandom().nextBytes(salt)
    java.security.SecureRandom().nextBytes(iv)
    val body = gcmCipher(Cipher.ENCRYPT_MODE, passphrase, salt, iv).doFinal(plaintext)
    return BACKUP_MAGIC.toByteArray(Charsets.US_ASCII) + salt + iv + body
}

fun openBackup(
    envelope: ByteArray,
    passphrase: CharArray,
): ByteArray {
    val header = BACKUP_MAGIC.toByteArray(Charsets.US_ASCII)
    val prefix = header.size + SALT_BYTES + IV_BYTES
    if (envelope.size <= prefix || !envelope.copyOfRange(0, header.size).contentEquals(header)) {
        throw BackupFormatException("That file isn't a RupeePulse backup")
    }
    val salt = envelope.copyOfRange(header.size, header.size + SALT_BYTES)
    val iv = envelope.copyOfRange(header.size + SALT_BYTES, prefix)
    val body = envelope.copyOfRange(prefix, envelope.size)
    try {
        return gcmCipher(Cipher.DECRYPT_MODE, passphrase, salt, iv).doFinal(body)
    } catch (_: GeneralSecurityException) {
        throw BackupFormatException("Recovery passphrase doesn't open this backup")
    }
}

private fun gcmCipher(
    mode: Int,
    passphrase: CharArray,
    salt: ByteArray,
    iv: ByteArray,
): Cipher {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(mode, deriveKey(passphrase, salt), GCMParameterSpec(GCM_TAG_BITS, iv))
    return cipher
}

private fun deriveKey(
    passphrase: CharArray,
    salt: ByteArray,
): SecretKeySpec {
    val spec = PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, KEY_BITS)
    try {
        val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(encoded, "AES")
    } finally {
        spec.clearPassword()
    }
}

private const val PBKDF2_ITERATIONS = 310_000
private const val KEY_BITS = 256
private const val GCM_TAG_BITS = 128
private const val SALT_BYTES = 16
private const val IV_BYTES = 12
