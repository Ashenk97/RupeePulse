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
    fun `only a hard shake crosses the accelerometer threshold`() {
        assertFalse(isShake(0f, 9.8f, 0f))
        assertTrue(isShake(0f, 0f, 25f))
    }
}
