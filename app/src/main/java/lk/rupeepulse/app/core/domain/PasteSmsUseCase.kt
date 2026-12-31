package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.parser.model.ParseResult
import lk.rupeepulse.app.core.parser.rules.SriLankanBankParser
import lk.rupeepulse.app.core.parser.util.SmsClock
import lk.rupeepulse.app.core.security.ClipboardScrubber
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class PasteSummary(
    val addedCount: Int,
    val duplicateCount: Int,
    val ignoredCount: Int,
)

data class PastedSms(
    val sender: String,
    val body: String,
)

data class PastePreview(
    val sender: String,
    val body: String,
    val merchant: String?,
    val amountCents: Long?,
    val currency: String?,
    val type: TransactionType?,
    val ignoredReason: String?,
)

@Singleton
class PasteSmsUseCase
    @Inject
    constructor(
        private val repository: TransactionIngestionRepository,
        private val parser: SriLankanBankParser,
        private val clipboardScrubber: ClipboardScrubber,
    ) {
        fun preview(
            rawText: String,
            receivedAt: Long = System.currentTimeMillis(),
        ): List<PastePreview> {
            val previews =
                splitPastedSms(rawText).map { block ->
                    val at = SmsClock.resolve(block.body, receivedAt)
                    when (val parsed = parser.parse(block.sender, block.body, at)) {
                        is ParseResult.Ignored ->
                            PastePreview(
                                sender = block.sender,
                                body = block.body,
                                merchant = null,
                                amountCents = null,
                                currency = null,
                                type = null,
                                ignoredReason = parsed.reason,
                            )
                        is ParseResult.Success ->
                            PastePreview(
                                sender = block.sender,
                                body = block.body,
                                merchant = parsed.transaction.merchantRaw,
                                amountCents = parsed.transaction.amountCents,
                                currency = parsed.transaction.currency,
                                type = parsed.transaction.type,
                                ignoredReason = null,
                            )
                    }
                }
            if (previews.any { it.amountCents != null }) {
                clipboardScrubber.onBankAlertRead()
            }
            return previews
        }

        suspend fun paste(
            rawText: String,
            receivedAt: Long = System.currentTimeMillis(),
        ): PasteSummary {
            preview(rawText, receivedAt)
            var addedCount = 0
            var duplicateCount = 0
            var ignoredCount = 0
            for (block in splitPastedSms(rawText)) {
                val at = SmsClock.resolve(block.body, receivedAt)
                when (repository.ingestSms(block.sender, block.body, at, TransactionSource.PASTED)) {
                    is IngestionOutcome.Recorded -> addedCount++
                    is IngestionOutcome.Duplicate -> duplicateCount++
                    is IngestionOutcome.Ignored -> ignoredCount++
                }
            }
            return PasteSummary(
                addedCount = addedCount,
                duplicateCount = duplicateCount,
                ignoredCount = ignoredCount,
            )
        }
    }

private val bankSenderHeader =
    Regex(
        """^(?:from[:\s]+)?(combank|sampath|hnb|boc|seylan|ntb|nations|frimi|ndb|dfcc|peoples(?:bank)?|nsb|stanchart|panasia(?:bank)?|cargills|genie|hsbc|union|amana)(?:[\s:\-]+(?:alert|alerts|bank|sms|digital|vishwa|card|cards))?\s*:?\s*$""",
        RegexOption.IGNORE_CASE,
    )

/**
 * Splits a pasted transcript on blank lines and on a line that is only a bank sender.
 * A blank line after a sender header stays with that header so the body can follow.
 */
fun splitPastedSms(rawText: String): List<PastedSms> {
    val blocks = mutableListOf<PastedSms>()
    var sender = ""
    val body = mutableListOf<String>()

    fun flush() {
        val text = body.joinToString("\n").trim()
        if (text.isNotEmpty()) {
            blocks += PastedSms(sender = sender, body = text)
        }
        body.clear()
        sender = ""
    }

    rawText.replace("\r\n", "\n").lineSequence().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.isEmpty()) {
            if (body.isNotEmpty()) flush()
            return@forEach
        }
        val header =
            bankSenderHeader
                .find(trimmed)
                ?.groupValues
                ?.get(1)
                ?.uppercase(Locale.US)
        if (header != null) {
            if (body.isNotEmpty()) flush()
            sender = header
            return@forEach
        }
        body += trimmed
    }
    flush()
    return blocks
}
