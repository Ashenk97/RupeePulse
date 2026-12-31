package lk.rupeepulse.app.ui.accounts

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AddAccountNicknameTest {
    @Test
    fun `blank nickname keeps the bank and suffix label`() {
        assertEquals("NTB **4455", accountDisplayName("NTB", "4455", "  "))
    }

    @Test
    fun `nickname becomes the display name`() {
        assertEquals("Salary", accountDisplayName("NTB", "4455", " Salary "))
    }
}
