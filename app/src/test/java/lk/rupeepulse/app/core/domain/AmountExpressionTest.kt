package lk.rupeepulse.app.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AmountExpressionTest {
    @Test
    fun `multiplies before adding and stores long cents`() {
        assertEquals(215_000L, evaluateAmountCents("1250 + 450 * 2"))
        assertEquals(170_000L, evaluateAmountCents("1700"))
        assertEquals(215_000L, evaluateAmountCents("1250 + 450 × 2"))
    }

    @Test
    fun `rejects divide by zero and blank input`() {
        assertNull(evaluateAmountCents("10 / 0"))
        assertNull(evaluateAmountCents(""))
        assertNull(evaluateAmountCents("12 +"))
    }

    @Test
    fun `keypad appends operators without floating point`() {
        val typed =
            listOf("1", "2", "5", "0", "+", "4", "5", "0", "*", "2")
                .fold("") { current, key -> appendExpression(current, key) }
        assertEquals("1250 + 450 * 2", typed)
        assertEquals(215_000L, evaluateAmountCents(typed))
    }

    @Test
    fun `atm phrases are withdrawals and ordinary purchases are not`() {
        assertTrue(isAtmWithdrawal("ATM WITHDRAWAL"))
        assertTrue(isAtmWithdrawal("cash withdrawal"))
        assertFalse(isAtmWithdrawal("CDM"))
        assertFalse(isAtmWithdrawal("POS PURCHASE KEELLS"))
    }
}
