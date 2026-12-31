package lk.rupeepulse.app.core.security

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AirGapStatusTest {
    private val cipherHeader = ByteArray(16) { 0x7A }

    @Test
    fun `a healthy device reports cipher, keystore, ntb network scope, and the screen shield`() {
        val checks =
            airGapChecks(
                databaseHeader = cipherHeader,
                backing = KeystoreBacking.STRONGBOX,
                requestedPermissions =
                    arrayOf(
                        "android.permission.POST_NOTIFICATIONS",
                        "android.permission.INTERNET",
                    ),
                flagSecure = true,
                listenerEnabled = true,
            )
        assertTrue(checks.all { it.ok })
        assertEquals("StrongBox", checks[1].detail)
        assertEquals(
            "INTERNET granted for daily NTB rates; ACCESS_NETWORK_STATE absent",
            checks[2].detail,
        )
    }

    @Test
    fun `plaintext sqlite, a software key, missing internet, and a missing shield fail`() {
        val checks =
            airGapChecks(
                databaseHeader = "SQLite format 3".encodeToByteArray(),
                backing = KeystoreBacking.SOFTWARE,
                requestedPermissions = arrayOf("android.permission.POST_NOTIFICATIONS"),
                flagSecure = false,
                listenerEnabled = false,
            )
        assertTrue(checks.none { it.ok })
        assertEquals(
            "Trusted Execution Environment",
            airGapChecks(
                cipherHeader,
                KeystoreBacking.TEE,
                arrayOf("android.permission.INTERNET"),
                true,
                true,
            )[1].detail,
        )
        assertFalse(databaseIsSqlCipher(null))
        assertTrue(networkStateAbsent(null))
        assertFalse(
            airGapChecks(
                cipherHeader,
                KeystoreBacking.TEE,
                arrayOf(
                    "android.permission.INTERNET",
                    "android.permission.ACCESS_NETWORK_STATE",
                ),
                true,
                true,
            )[2].ok,
        )
    }
}
