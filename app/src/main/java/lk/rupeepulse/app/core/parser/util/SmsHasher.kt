package lk.rupeepulse.app.core.parser.util

import lk.rupeepulse.app.core.database.model.TransactionType
import java.security.MessageDigest

object SmsHasher {
    /** Five-minute bucket so a retried notification hashes the same. */
    const val WINDOW_MILLIS: Long = 300_000L

    fun hash(
        bankCode: String,
        accountSuffix: String,
        type: TransactionType,
        amountCents: Long,
        timestamp: Long,
    ): String {
        val bucket = timestamp / WINDOW_MILLIS
        val payload = "$bankCode|$accountSuffix|${type.name}|$amountCents|$bucket"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }
}
