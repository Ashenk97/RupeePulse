package lk.rupeepulse.app.core.domain

import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.parser.rules.SriLankanBankParser
import lk.rupeepulse.app.core.security.ClipboardScrubber
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PasteSmsUseCaseTest {
    init {
        homeWidgetRefreshEnabled = false
    }

    private val accounts = FakeAccountDao()
    private val transactions = FakeTransactionDao()
    private var clipboardReads = 0
    private val useCase =
        PasteSmsUseCase(
            TransactionIngestionRepository(
                transactionRunner = ImmediateTransactionRunner,
                accountDao = accounts,
                categoryDao = FakeCategoryDao(),
                transactionDao = transactions,
                merchantRuleDao = FakeMerchantRuleDao(),
                parser = SriLankanBankParser(),
                currencyConverter = CurrencyConverter(InMemoryExchangeRateStore()),
                merchantCategorizer = MerchantCategorizer(FakeMerchantRuleDao(), FakeCategoryDao()),
                recurringDetector = RecurringDetector(transactions, FakeRecurringItemDao()),
                paydayStore = InMemoryPaydayStore(),
                context = mockk(relaxed = true),
            ),
            SriLankanBankParser(),
            ClipboardScrubber { clipboardReads++ },
        )

    @Test
    fun `blank lines and bank headers become separate ledger rows`() =
        runTest {
            val keells =
                "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 " +
                    "for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50"
            val sampath =
                "Sampath Bank: A/C **1104 debited by Rs. 2,500.00 (VISHWA TRANSFER) " +
                    "on 12-12-2026. Avl Bal: Rs. 45,120.00"
            val summary =
                useCase.paste(
                    """
                    COMBANK
                    $keells

                    From: SAMPATH
                    $sampath
                    """.trimIndent(),
                    RECEIVED_AT,
                )

            assertEquals(PasteSummary(addedCount = 2, duplicateCount = 0, ignoredCount = 0), summary)
            assertEquals(listOf("COMBANK", "SAMPATH"), accounts.rows.map { it.bankCode })
            assertTrue(transactions.rows.all { it.source == TransactionSource.PASTED })
        }

    @Test
    fun `counts duplicates and messages the parser ignores`() =
        runTest {
            val debit =
                "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 " +
                    "for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50"
            val summary =
                useCase.paste(
                    """
                    COMBANK
                    $debit

                    COMBANK
                    $debit

                    Your OTP is 482193. Do not share it.

                    Enjoy exclusive offers at Keells this weekend. Visit our nearest branch.
                    """.trimIndent(),
                    RECEIVED_AT,
                )

            assertEquals(PasteSummary(addedCount = 1, duplicateCount = 1, ignoredCount = 2), summary)
            assertEquals(1, transactions.rows.size)
            assertEquals(8_421_050L, accounts.rows.single().balanceCents)
        }

    @Test
    fun `a sender header keeps the following body across a blank line`() {
        val blocks =
            splitPastedSms(
                """
                DFCC-ALERT

                A/C **3210 debited LKR 900.00 at FOOD CITY. Avl Bal LKR 4,100.00
                """.trimIndent(),
            )

        assertEquals(1, blocks.size)
        assertEquals("DFCC", blocks.single().sender)
        assertTrue(blocks.single().body.startsWith("A/C **3210"))
    }

    @Test
    fun `a full bank sentence is not treated as a sender header`() {
        val body =
            "Sampath Bank: A/C **1104 debited by Rs. 2,500.00 (VISHWA TRANSFER) " +
                "on 12-12-2026. Avl Bal: Rs. 45,120.00"
        val blocks = splitPastedSms(body)

        assertEquals(1, blocks.size)
        assertEquals("", blocks.single().sender)
        assertEquals(body, blocks.single().body)
    }

    @Test
    fun `preview lists parsed alerts without writing the ledger`() {
        val previews =
            useCase.preview(
                """
                COMBANK
                ${
                    "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 " +
                        "for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50"
                }

                Your OTP is 482193. Do not share it.
                """.trimIndent(),
                RECEIVED_AT,
            )

        assertEquals(2, previews.size)
        assertEquals("POS PURCHASE KEELLS SUPER", previews[0].merchant)
        assertEquals(345_000L, previews[0].amountCents)
        assertEquals("LKR", previews[0].currency)
        assertEquals(TransactionType.DEBIT, previews[0].type)
        assertEquals(null, previews[0].ignoredReason)
        assertEquals(null, previews[1].amountCents)
        assertTrue(previews[1].ignoredReason != null)
        assertTrue(transactions.rows.isEmpty())
        assertEquals(1, clipboardReads)
    }

    @Test
    fun `plain text does not schedule a clipboard clear`() {
        useCase.preview("hello from a friend", RECEIVED_AT)
        assertEquals(0, clipboardReads)
    }

    @Test
    fun `empty paste adds nothing`() =
        runTest {
            assertEquals(PasteSummary(0, 0, 0), useCase.paste("  \n\n  ", RECEIVED_AT))
            assertTrue(transactions.rows.isEmpty())
        }

    private companion object {
        const val RECEIVED_AT: Long = 1_735_000_000_000L
    }
}
