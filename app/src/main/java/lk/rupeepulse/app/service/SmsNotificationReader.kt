package lk.rupeepulse.app.service

import android.app.Notification
import android.os.Build
import android.os.Parcelable
import android.service.notification.StatusBarNotification

internal fun StatusBarNotification.toSmsSlice(): NotificationSmsSlice {
    val extras = notification.extras
    return NotificationSmsSlice(
        title = extras.charSequence(Notification.EXTRA_TITLE),
        conversationTitle = extras.charSequence(Notification.EXTRA_CONVERSATION_TITLE),
        text = extras.charSequence(Notification.EXTRA_TEXT),
        bigText = extras.charSequence(Notification.EXTRA_BIG_TEXT),
        subText = extras.charSequence(Notification.EXTRA_SUB_TEXT),
        textLines = extras.charSequenceArray(Notification.EXTRA_TEXT_LINES),
        messages = extras.messagingAlerts(),
        postTime = postTime,
        isGroupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
    )
}

private fun android.os.Bundle.charSequence(key: String): String {
    val value = getCharSequence(key)?.toString() ?: return ""
    return value.trim()
}

private fun android.os.Bundle.charSequenceArray(key: String): List<String> {
    val values = getCharSequenceArray(key) ?: return emptyList()
    val trimmed =
        values.map { item ->
            val text = item?.toString() ?: ""
            text.trim()
        }
    return trimmed.filter { it.isNotEmpty() }
}

private fun android.os.Bundle.messagingAlerts(): List<MessagingAlert> {
    val raw = parcelableArray(Notification.EXTRA_MESSAGES)
    return when {
        raw == null -> emptyList()
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> styledMessages(raw)
        else -> legacyMessages(raw)
    }
}

@androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.R)
private fun styledMessages(raw: Array<Parcelable>): List<MessagingAlert> =
    Notification.MessagingStyle.Message.getMessagesFromBundleArray(raw).map { message ->
        val text = message.text?.toString() ?: ""
        MessagingAlert(
            sender = messageSender(message),
            body = text.trim(),
            timestamp = message.timestamp,
        )
    }

private fun legacyMessages(raw: Array<Parcelable>): List<MessagingAlert> =
    raw.mapNotNull { parcel ->
        val bundle = parcel as? android.os.Bundle ?: return@mapNotNull null
        val sender = bundle.getCharSequence("sender")?.toString() ?: ""
        val body = bundle.getCharSequence("text")?.toString() ?: ""
        MessagingAlert(
            sender = sender.trim(),
            body = body.trim(),
            timestamp = bundle.getLong("time"),
        )
    }

private fun messageSender(message: Notification.MessagingStyle.Message): String {
    val person =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val name = message.senderPerson?.name?.toString()
            name?.trim().orEmpty()
        } else {
            ""
        }

    @Suppress("DEPRECATION")
    val legacy = message.sender?.toString() ?: ""
    return person.ifEmpty { legacy.trim() }
}

private fun android.os.Bundle.parcelableArray(key: String): Array<Parcelable>? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableArray(key, Parcelable::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableArray(key)
    }
