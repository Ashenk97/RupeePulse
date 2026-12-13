package lk.rupeepulse.app.core.domain

import kotlinx.coroutines.test.runTest
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.parser.model.ParseResult
import lk.rupeepulse.app.core.parser.rules.SriLankanBankParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ClipboardBankDetectorTest {
    private val parser = SriLankanBankParser()
    private val transactions = FakeTransactionDao()
    private val detector = ClipboardBankDetector(parser, transactions)

    @Test
    fun `offers an unhashed bank sms and skips a stored hash`() =
        runTest {
            val offer = detector.offer(COMBANK_DEBIT, NOW)
            assertEquals(345_000L, offer?.amountCents)

            val parsed = (parser.parse("", COMBANK_DEBIT, NOW) as ParseResult.Success).transaction
            transactions.rows +=
                TransactionEntity(
                    accountId = 1,
                    categoryId = null,
                    type = TransactionType.DEBIT,
                    amountCents = parsed.amountCents,
                    originalCurrency = "LKR",
                    originalAmountCents = parsed.amountCents,
                    merchantRaw = parsed.merchantRaw,
                    merchantClean = parsed.merchantRaw,
                    note = null,
                    reportedBalanceCents = parsed.reportedBalanceCents,
                    smsHash = parsed.smsHash,
                    source = TransactionSource.SMS_AUTO,
                    timestamp = NOW,
                    rawBody = parsed.rawBody,
                )

            assertNull(detector.offer(COMBANK_DEBIT, NOW))
        }

    @Test
    fun `ignores text that is not a bank alert`() =
        runTest {
            assertNull(detector.offer("Your OTP is 482193. Do not share it.", NOW))
            assertNull(detector.offer("hello", NOW))
        }

    private companion object {
        const val NOW = 1_735_000_000_000L
        const val COMBANK_DEBIT =
            "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 " +
                "for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50"
    }
}
