package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.parser.model.ParseResult
import lk.rupeepulse.app.core.parser.rules.SriLankanBankParser
import javax.inject.Inject
import javax.inject.Singleton

data class BankClipboardOffer(
    val rawText: String,
    val amountCents: Long,
)

@Singleton
class ClipboardBankDetector
    @Inject
    constructor(
        private val parser: SriLankanBankParser,
        private val transactionDao: TransactionDao,
    ) {
        suspend fun offer(
            raw: String,
            now: Long = System.currentTimeMillis(),
        ): BankClipboardOffer? {
            val text = raw.trim()
            if (text.isEmpty()) return null
            val parsed =
                splitPastedSms(text).firstNotNullOfOrNull { block ->
                    when (val result = parser.parse(block.sender, block.body, now)) {
                        is ParseResult.Success -> result.transaction
                        is ParseResult.Ignored -> null
                    }
                } ?: return null
            if (transactionDao.existsByHash(parsed.smsHash) || transactionDao.existsByRawBody(parsed.rawBody)) {
                return null
            }
            return BankClipboardOffer(rawText = text, amountCents = parsed.amountCents)
        }
    }
