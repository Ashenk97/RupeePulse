package lk.rupeepulse.app.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BankCardDeckTest {
    @Test
    fun `each bank keeps its glow and the pan stays masked`() {
        assertEquals(Color(0xFF22D3EE), bankGlow("COMBANK"))
        assertEquals(Color(0xFF3B82F6), bankGlow("SAMPATH"))
        assertEquals(Color(0xFF2DD4BF), bankGlow("HNB"))
        assertEquals(Color(0xFF06B6D4), bankGlow("BOC"))
        assertEquals(Color(0xFF60A5FA), bankGlow("FRIMI"))
        assertEquals(Color(0xFF60A5FA), bankGlow("NTB"))
        assertEquals(Color(0xFF22D3EE), bankGlow("CASH"))
        assertEquals("•••• 4521", maskedPan("**4521"))
    }
}
