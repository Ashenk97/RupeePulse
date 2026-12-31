package lk.rupeepulse.app.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LoggedNotificationTextTest {
    @Test
    fun `formats whole rupees and keeps cents when they are present`() {
        assertEquals("Logged LKR 3,450 at Keells", formatLoggedNotification(345_000L, "Keells"))
        assertEquals("Logged LKR 84,210.50 at Keells", formatLoggedNotification(8_421_050L, "Keells"))
    }

    @Test
    fun `uses unknown when the merchant name is blank`() {
        assertEquals("Logged LKR 0 at Unknown", formatLoggedNotification(0L, "  "))
    }

    @Test
    fun `hides the amount when balances are masked`() {
        assertEquals("Logged LKR •••••• at Keells", formatLoggedNotification(345_000L, "Keells", hidden = true))
    }

    @Test
    fun `listens to sms apps and the sri lankan banking apps`() {
        assertTrue("com.google.android.apps.messaging" in MONITORED_NOTIFICATION_PACKAGES)
        assertTrue("com.samsung.android.messaging" in MONITORED_NOTIFICATION_PACKAGES)
        assertTrue("com.android.mms" in MONITORED_NOTIFICATION_PACKAGES)
        assertTrue("com.oneplus.mms" in MONITORED_NOTIFICATION_PACKAGES)
        assertTrue("com.miui.mms" in MONITORED_NOTIFICATION_PACKAGES)
        assertTrue("com.frimi" in MONITORED_NOTIFICATION_PACKAGES)
        assertTrue("lk.combank.digital" in MONITORED_NOTIFICATION_PACKAGES)
        assertTrue("com.sampath.vishwa" in MONITORED_NOTIFICATION_PACKAGES)
        assertEquals("rupeepulse://ledger/42", TransactionDeepLink.detailLink(42))
    }
}
