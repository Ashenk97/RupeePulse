package lk.rupeepulse.app.core.security

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class BackupEnvelopeTest {
    @Test
    fun `a snapshot round-trips and a wrong passphrase is rejected`() {
        val plaintext = """{"version":1,"amountCents":345000}""".toByteArray()
        val sealed = sealBackup(plaintext, "correct horse".toCharArray())
        assertEquals(BACKUP_MAGIC, sealed.copyOfRange(0, BACKUP_MAGIC.length).toString(Charsets.US_ASCII))
        assertArrayEquals(plaintext, openBackup(sealed, "correct horse".toCharArray()))
        assertThrows(BackupFormatException::class.java) {
            openBackup(sealed, "wrong".toCharArray())
        }
    }
}
