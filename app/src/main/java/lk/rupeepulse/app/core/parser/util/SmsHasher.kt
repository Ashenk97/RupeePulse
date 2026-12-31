package lk.rupeepulse.app.core.parser.util

import lk.rupeepulse.app.core.database.model.TransactionType
import java.security.MessageDigest

data class SmsFingerprint(
    val bankCode: String,
    val accountSuffix: String,
    val type: TransactionType,
    val amountCents: Long,
    val timestamp: Long,
    val merchant: String = "",
)

object SmsHasher {
    /** Five-minute bucket so a retried notification hashes the same. */
    const val WINDOW_MILLIS: Long = 300_000L

    fun hash(fingerprint: SmsFingerprint): String {
        val bucket = fingerprint.timestamp / WINDOW_MILLIS
        val merchant = fingerprint.merchant.trim().uppercase()
        val payload =
            "${fingerprint.bankCode}|${fingerprint.accountSuffix}|${fingerprint.type.name}|" +
                "${fingerprint.amountCents}|$bucket|$merchant"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }
}
