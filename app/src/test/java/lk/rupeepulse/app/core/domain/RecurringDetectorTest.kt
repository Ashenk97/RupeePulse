package lk.rupeepulse.app.core.domain

import kotlinx.coroutines.test.runTest
import lk.rupeepulse.app.core.database.entity.RecurringItemEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RecurringDetectorTest {
    private val start = 1_700_000_000_000L

    @Test
    fun `monthly pair inside 25 to 35 days and 15 percent is detected`() {
        val pattern =
            detectRecurring(
                listOf(
                    sample(start, 10_000),
                    sample(start + 30 * DAY_MILLIS, 11_000),
                ),
            )
        assertEquals(30, pattern!!.billingCycleDays)
        assertEquals(11_000, pattern.expectedAmountCents)
        assertEquals(start + 30 * DAY_MILLIS, pattern.lastPaidTimestamp)
        assertEquals(pattern.lastPaidTimestamp + 30 * DAY_MILLIS, pattern.nextDueTimestamp)
    }

    @Test
    fun `weekly pair inside 6 to 8 days is detected`() {
        val pattern =
            detectRecurring(
                listOf(
                    sample(start, 2_000),
                    sample(start + 7 * DAY_MILLIS, 2_100),
                ),
            )
        assertEquals(7, pattern!!.billingCycleDays)
    }

    @Test
    fun `gaps outside the windows and amounts beyond 15 percent are ignored`() {
        assertNull(detectRecurring(listOf(sample(start, 10_000))))
        assertNull(
            detectRecurring(
                listOf(sample(start, 10_000), sample(start + 24 * DAY_MILLIS, 10_000)),
            ),
        )
        assertNull(
            detectRecurring(
                listOf(sample(start, 10_000), sample(start + 36 * DAY_MILLIS, 10_000)),
            ),
        )
        assertNull(
            detectRecurring(
                listOf(sample(start, 10_000), sample(start + 5 * DAY_MILLIS, 10_000)),
            ),
        )
        assertNull(
            detectRecurring(
                listOf(sample(start, 10_000), sample(start + 30 * DAY_MILLIS, 12_000)),
            ),
        )
        assertTrue(amountsWithinFifteenPercent(8_500, 10_000))
        assertTrue(!amountsWithinFifteenPercent(8_499, 10_000))
    }

    @Test
    fun `the most recent matching pair sets the cycle`() {
        val pattern =
            detectRecurring(
                listOf(
                    sample(start, 5_000),
                    sample(start + 30 * DAY_MILLIS, 5_000),
                    sample(start + 37 * DAY_MILLIS, 5_000),
                ),
            )
        assertEquals(7, pattern!!.billingCycleDays)
        assertEquals(start + 37 * DAY_MILLIS, pattern.lastPaidTimestamp)
    }

    @Test
    fun `a later debit of a known merchant moves the next due date`() =
        runTest {
            val transactions = FakeTransactionDao()
            val recurring = FakeRecurringItemDao()
            val detector = RecurringDetector(transactions, recurring)
            val firstId = transactions.insert(debit("Netflix", 1_890_00, start))
            detector.onDebit(transactions.getById(firstId)!!)
            assertTrue(recurring.rows.isEmpty())

            val secondAt = start + 30 * DAY_MILLIS
            val secondId = transactions.insert(debit("Netflix", 1_900_00, secondAt))
            detector.onDebit(transactions.getById(secondId)!!)
            assertEquals(1, recurring.rows.size)
            assertEquals("NETFLIX", recurring.rows.single().merchantKeyword)
            assertEquals(30, recurring.rows.single().billingCycleDays)
            assertTrue(recurring.rows.single().isAutoDetected)

            val thirdAt = start + 60 * DAY_MILLIS
            val thirdId = transactions.insert(debit("Netflix", 1_890_00, thirdAt))
            detector.onDebit(transactions.getById(thirdId)!!)
            assertEquals(1, recurring.rows.size)
            assertEquals(thirdAt, recurring.rows.single().lastPaidTimestamp)
            assertEquals(thirdAt + 30 * DAY_MILLIS, recurring.rows.single().nextDueTimestamp)
            assertEquals(1_890_00, recurring.rows.single().expectedAmountCents)
        }

    @Test
    fun `an installment plan counts down and stops at zero`() =
        runTest {
            val transactions = FakeTransactionDao()
            val recurring = FakeRecurringItemDao()
            val detector = RecurringDetector(transactions, recurring)
            recurring.insert(
                RecurringItemEntity(
                    merchantClean = "Koko",
                    merchantKeyword = "KOKO",
                    accountId = 1,
                    categoryId = 4,
                    expectedAmountCents = 5_000,
                    lastPaidTimestamp = start,
                    nextDueTimestamp = start + 30 * DAY_MILLIS,
                    isAutoDetected = false,
                    isActive = true,
                    remainingInstallments = 1,
                ),
            )
            val paid = transactions.insert(debit("Koko", 5_000, start + 30 * DAY_MILLIS))
            detector.onDebit(transactions.getById(paid)!!)
            assertEquals(0, recurring.rows.single().remainingInstallments)
            assertFalse(recurring.rows.single().isActive)
            assertEquals(InstallmentStep(null, true), stepInstallment(null, true))
        }

    @Test
    fun `due labels count whole days and monthly commitment scales a weekly bill`() {
        assertEquals("Due today", dueInLabel(start, start + DAY_MILLIS - 1))
        assertEquals("Due in 1 day", dueInLabel(start, start + DAY_MILLIS))
        assertEquals("Due in 2 days", dueInLabel(start, start + 2 * DAY_MILLIS))
        assertEquals("Overdue", dueInLabel(start, start - 1))
        assertEquals(30_000, monthlyCommitmentCents(7_000, 7))
        assertEquals(10_000, monthlyCommitmentCents(10_000, 30))
    }

    private fun sample(
        timestamp: Long,
        amountCents: Long,
    ) = RecurringSample(
        timestamp = timestamp,
        amountCents = amountCents,
        accountId = 1,
        categoryId = 4,
    )

    private fun debit(
        merchant: String,
        amountCents: Long,
        timestamp: Long,
    ) = TransactionEntity(
        accountId = 1,
        categoryId = 4,
        type = TransactionType.DEBIT,
        amountCents = amountCents,
        originalCurrency = "LKR",
        originalAmountCents = amountCents,
        merchantRaw = merchant,
        merchantClean = merchant,
        note = null,
        reportedBalanceCents = null,
        smsHash = null,
        source = TransactionSource.SMS_AUTO,
        timestamp = timestamp,
    )
}
