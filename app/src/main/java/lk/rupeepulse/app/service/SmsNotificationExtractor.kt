package lk.rupeepulse.app.service

import lk.rupeepulse.app.core.parser.rules.BankCodes

internal data class MessagingAlert(
    val sender: String,
    val body: String,
    val timestamp: Long,
)

internal data class NotificationSmsSlice(
    val title: String = "",
    val conversationTitle: String = "",
    val text: String = "",
    val bigText: String = "",
    val subText: String = "",
    val textLines: List<String> = emptyList(),
    val messages: List<MessagingAlert> = emptyList(),
    val postTime: Long,
    val isGroupSummary: Boolean = false,
)

internal data class ExtractedSmsAlert(
    val sender: String,
    val body: String,
    val timestamp: Long,
    val redacted: Boolean = false,
)

internal object SmsNotificationExtractor {
    const val REDACTED_REASON: String =
        "Android hid this bank alert from notification access"

    fun extract(slice: NotificationSmsSlice): List<ExtractedSmsAlert> {
        val fromStyle =
            if (slice.isGroupSummary) {
                emptyList()
            } else {
                slice.messages.mapNotNull { message -> alertFromMessage(slice, message) }
            }
        val body = if (slice.isGroupSummary) "" else fallbackBody(slice)
        return when {
            slice.isGroupSummary -> emptyList()
            fromStyle.isNotEmpty() -> fromStyle.distinctBy { it.sender to it.body }
            body.isEmpty() -> emptyList()
            else ->
                listOf(
                    ExtractedSmsAlert(
                        sender = fallbackSender(slice, body),
                        body = body,
                        timestamp = slice.postTime,
                        redacted = isRedacted(body) || isRedacted(slice.title),
                    ),
                )
        }
    }

    fun isRedacted(value: String): Boolean {
        val normalized = value.lowercase()
        if (normalized.isEmpty()) return false
        return REDACTION_MARKERS.any { marker -> marker in normalized }
    }

    private fun alertFromMessage(
        slice: NotificationSmsSlice,
        message: MessagingAlert,
    ): ExtractedSmsAlert? {
        val body = message.body.trim()
        if (body.isEmpty()) return null
        val sender = message.sender.trim().ifEmpty { fallbackSender(slice, body) }
        val timestamp = if (message.timestamp > 0L) message.timestamp else slice.postTime
        return ExtractedSmsAlert(
            sender = sender,
            body = body,
            timestamp = timestamp,
            redacted = isRedacted(body) || isRedacted(sender),
        )
    }

    private fun fallbackBody(slice: NotificationSmsSlice): String {
        val lines = slice.textLines.map { it.trim() }.filter { it.isNotEmpty() }
        val bigText = slice.bigText.trim()
        val text = slice.text.trim()
        val joined = lines.joinToString(" ")
        val subText = slice.subText.trim()
        return bigText.ifEmpty { text }.ifEmpty { joined }.ifEmpty { subText }
    }

    private fun fallbackSender(
        slice: NotificationSmsSlice,
        body: String,
    ): String {
        val titled =
            slice.title.trim().ifEmpty { slice.conversationTitle.trim() }
        val fromTitle = BankCodes.fromContext(titled, "")
        val fromBody = bankTokenIn(body)
        return when {
            titled.isNotEmpty() && !isGenericAppTitle(titled) -> titled
            fromTitle != BankCodes.UNKNOWN -> fromTitle
            fromBody != BankCodes.UNKNOWN -> fromBody
            else -> ""
        }
    }

    private fun bankTokenIn(body: String): String {
        val tokens = body.uppercase().split(NON_LETTERS).filter { it.isNotEmpty() }
        return tokens.firstNotNullOfOrNull { token ->
            BankCodes.fromContext(token, "").takeIf { it != BankCodes.UNKNOWN }
        } ?: BankCodes.UNKNOWN
    }

    private fun isGenericAppTitle(title: String): Boolean {
        val normalized = title.lowercase()
        return normalized == "messages" ||
            normalized == "message" ||
            normalized == "sms" ||
            normalized == "google messages"
    }

    private val REDACTION_MARKERS =
        listOf(
            "sensitive notification content hidden",
            "confidential notification content hidden",
            "hidden sensitive notification",
            "system has hidden the notification content",
            "contains private information",
        )
    private val NON_LETTERS = Regex("[^A-Z]+")
}
