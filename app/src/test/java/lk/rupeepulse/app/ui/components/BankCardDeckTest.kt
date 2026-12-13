package lk.rupeepulse.app.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BankCardDeckTest {
    @Test
    fun `each bank keeps its glow and the pan stays masked`() {
        assertEquals(Color(0xFF60A5FA), bankGlow("COMBANK"))
        assertEquals(Color(0xFFFBBF24), bankGlow("SAMPATH"))
        assertEquals(Color(0xFF34D399), bankGlow("HNB"))
        assertEquals(Color(0xFFFACC15), bankGlow("BOC"))
        assertEquals(Color(0xFFC084FC), bankGlow("FRIMI"))
        assertEquals(Color(0xFFC084FC), bankGlow("NTB"))
        assertEquals(Color(0xFFE2E8F0), bankGlow("CASH"))
        assertEquals("•••• 4521", maskedPan("**4521"))
    }
}
