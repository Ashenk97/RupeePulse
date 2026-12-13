package lk.rupeepulse.app.core.security

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LockAndShakeTest {
    @Test
    fun `lock is required on launch and after the session closes`() {
        assertFalse(shouldLock(enabled = false, sessionOpen = false))
        assertTrue(shouldLock(enabled = true, sessionOpen = false))
        assertFalse(shouldLock(enabled = true, sessionOpen = true))
    }

    @Test
    fun `a short hop away stays unlocked inside the grace window`() {
        assertTrue(resumeUnlocked(enabled = true, sessionOpen = true, awayMs = 60_000, graceMs = 300_000))
        assertFalse(resumeUnlocked(enabled = true, sessionOpen = true, awayMs = 301_000, graceMs = 300_000))
        assertFalse(resumeUnlocked(enabled = true, sessionOpen = false, awayMs = 1_000, graceMs = 300_000))
        assertTrue(resumeUnlocked(enabled = false, sessionOpen = false, awayMs = 1_000, graceMs = 0))
        assertFalse(resumeUnlocked(enabled = true, sessionOpen = true, awayMs = 1, graceMs = 0))
    }

    @Test
    fun `only a hard shake crosses the accelerometer threshold`() {
        assertFalse(isShake(0f, 9.8f, 0f))
        assertTrue(isShake(0f, 0f, 25f))
    }
}
