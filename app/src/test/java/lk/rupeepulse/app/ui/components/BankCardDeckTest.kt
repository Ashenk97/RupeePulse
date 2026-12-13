package lk.rupeepulse.app.ui.components

import androidx.compose.ui.graphics.Color
import lk.rupeepulse.app.core.theme.IncomeGreen
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BankCardDeckTest {
    @Test
    fun `each bank keeps its glow and the pan stays masked`() {
        assertEquals(Color(0xFF38BDF8), bankGlow("COMBANK"))
        assertEquals(Color(0xFFFF8A3D), bankGlow("SAMPATH"))
        assertEquals(IncomeGreen, bankGlow("HNB"))
        assertEquals(Color(0xFFD4AF37), bankGlow("BOC"))
        assertEquals(Color(0xFF22D3EE), bankGlow("FRIMI"))
        assertEquals("•••• 4521", maskedPan("**4521"))
    }
}
