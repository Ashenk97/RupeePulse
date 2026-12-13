package lk.rupeepulse.app.core.ocr

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ReceiptOcrExtractorTest {
    @Test
    fun `grand total wins over subtotal and the header is the merchant`() {
        val scan =
            interpretReceipt(
                """
                KEELLS SUPER
                No. 12 Colombo
                SUBTOTAL 1,000.00
                GRAND TOTAL LKR 1,250.50
                """.trimIndent(),
            )
        assertEquals("KEELLS SUPER", scan.merchant)
        assertEquals(125_050L, scan.amountCents)
    }

    @Test
    fun `net total can sit on the line above the amount`() {
        val scan = interpretReceipt("CAFE\nNET TOTAL\n890.00")
        assertEquals("CAFE", scan.merchant)
        assertEquals(89_000L, scan.amountCents)
    }

    @Test
    fun `an rs amount is used when the slip has no total label`() {
        val scan = interpretReceipt("HNB\nRs. 2,500.00")
        assertEquals("HNB", scan.merchant)
        assertEquals(250_000L, scan.amountCents)
    }

    @Test
    fun `a blank slip has no total and no merchant`() {
        val scan = interpretReceipt("   \n")
        assertNull(scan.amountCents)
        assertNull(scan.merchant)
    }
}
