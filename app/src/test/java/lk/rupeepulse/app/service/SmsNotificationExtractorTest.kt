package lk.rupeepulse.app.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SmsNotificationExtractorTest {
    @Test
    fun `reads google messages style payloads instead of the shade preview`() {
        val extracted =
            SmsNotificationExtractor.extract(
                NotificationSmsSlice(
                    title = "Messages",
                    text = "New message",
                    messages =
                        listOf(
                            MessagingAlert(
                                sender = "COMBANK",
                                body = COMBANK_BODY,
                                timestamp = 1_735_000_000_000L,
                            ),
                        ),
                    postTime = 1_735_000_100_000L,
                ),
            )

        assertEquals(1, extracted.size)
        assertEquals("COMBANK", extracted.single().sender)
        assertEquals(COMBANK_BODY, extracted.single().body)
        assertEquals(1_735_000_000_000L, extracted.single().timestamp)
        assertFalse(extracted.single().redacted)
    }

    @Test
    fun `falls back to title and big text when messaging style is absent`() {
        val extracted =
            SmsNotificationExtractor.extract(
                NotificationSmsSlice(
                    title = "COMBANK",
                    text = "Debited",
                    bigText = COMBANK_BODY,
                    postTime = 1_735_000_000_000L,
                ),
            )

        assertEquals("COMBANK", extracted.single().sender)
        assertEquals(COMBANK_BODY, extracted.single().body)
    }

    @Test
    fun `uses the sms body when google messages titles the alert Messages`() {
        val extracted =
            SmsNotificationExtractor.extract(
                NotificationSmsSlice(
                    title = "Messages",
                    bigText = COMBANK_BODY,
                    postTime = 1_735_000_000_000L,
                ),
            )

        assertEquals("", extracted.single().sender)
        assertEquals(COMBANK_BODY, extracted.single().body)
    }

    @Test
    fun `skips group summaries and flags redacted bank alerts`() {
        val summaries =
            SmsNotificationExtractor.extract(
                NotificationSmsSlice(
                    title = "Messages",
                    text = "2 conversations",
                    postTime = 1L,
                    isGroupSummary = true,
                ),
            )
        assertTrue(summaries.isEmpty())

        val hiddenAlerts =
            SmsNotificationExtractor.extract(
                NotificationSmsSlice(
                    title = "COMBANK",
                    text = "Sensitive notification content hidden",
                    postTime = 1L,
                ),
            )
        val hidden = hiddenAlerts.single()
        assertTrue(hidden.redacted)
        assertTrue(
            SmsNotificationExtractor.isRedacted(
                "System has hidden the notification content because it contains private information",
            ),
        )
    }

    private companion object {
        const val COMBANK_BODY =
            "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50"
    }
}
