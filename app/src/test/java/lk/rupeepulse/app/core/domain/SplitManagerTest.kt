package lk.rupeepulse.app.core.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.entity.SplitEntryEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.MonthlyDebit
import lk.rupeepulse.app.core.database.model.PersonOwed
import lk.rupeepulse.app.core.database.model.ReimbursedShare
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SplitManagerTest {
    private val transactions = FakeTransactionDao()
    private val splits = FakeSplitDao()
    private val manager = SplitManager(ImmediateTransactionRunner, transactions, splits)

    @Test
    fun `equal split keeps leftover cents on your share`() {
        val amounts = equalSplitAmounts(10_001, 3)
        assertEquals(listOf(3_333L, 3_333L), amounts)
        val plan =
            planSplit(
                10_001,
                listOf(SplitShare("Nisha", 3_333), SplitShare("Amal", 3_333)),
            )
        assertEquals(3_335, plan!!.yourShareCents)
        assertNull(equalSplitAmounts(1, 3))
        assertNull(planSplit(1_000, listOf(SplitShare("Nisha", 1_001))))
        assertNull(planSplit(1_000, listOf(SplitShare("Nisha", 400), SplitShare("nisha", 100))))
    }

    @Test
    fun `splitting a debit records friends and not your own share`() =
        runTest {
            val debitId = transactions.insert(entry(TransactionType.DEBIT, 3_000, "Dinner"))
            val outcome =
                manager.replaceSplit(
                    debitId,
                    listOf(SplitShare("Nisha", 1_000), SplitShare("Amal", 1_000)),
                )
            val saved = outcome as SplitOutcome.Saved
            assertEquals(1_000, saved.plan.yourShareCents)
            assertEquals(listOf("Amal", "Nisha"), splits.rows.map { it.personName }.sorted())
            assertTrue(splits.rows.all { !it.isSettled && it.transactionId == debitId })
            assertEquals(2_000, splits.rows.sumOf { it.owedAmountCents })
        }

    @Test
    fun `a credit settles open shares and those amounts leave the monthly totals`() =
        runTest {
            val debitId = transactions.insert(entry(TransactionType.DEBIT, 3_000, "Dinner"))
            manager.replaceSplit(debitId, listOf(SplitShare("Nisha", 1_000), SplitShare("Amal", 500)))
            val creditId = transactions.insert(entry(TransactionType.CREDIT, 1_500, "CEFT NISHA"))
            val nisha = splits.rows.first { it.personName == "Nisha" }.id
            val amal = splits.rows.first { it.personName == "Amal" }.id

            val settled = manager.settle(creditId, listOf(nisha, amal)) as SplitOutcome.Settled
            assertEquals(1_500, settled.amountCents)
            assertTrue(splits.rows.all { it.isSettled && it.settledTransactionId == creditId })

            assertEquals(1_500, netOfReimbursement(3_000, 1_500))
            assertEquals(0, netOfReimbursement(1_500, 1_500))
            val debits = listOf(MonthlyDebit(1, 3_000, "Dinner", 1, debitId))
            val adjusted = applyReimbursements(debits, mapOf(debitId to 1_500))
            assertEquals(1_500, adjusted.single().amountCents)

            val tooSmall = transactions.insert(entry(TransactionType.CREDIT, 100, "FriMi"))
            val again = manager.settle(tooSmall, listOf(nisha))
            assertTrue(again is SplitOutcome.Rejected)
        }

    @Test
    fun `a credit cannot be split`() =
        runTest {
            val creditId = transactions.insert(entry(TransactionType.CREDIT, 2_000, "Salary"))
            val outcome = manager.replaceSplit(creditId, listOf(SplitShare("Nisha", 500)))
            assertTrue(outcome is SplitOutcome.Rejected)
            assertTrue(splits.rows.isEmpty())
        }

    private fun entry(
        type: TransactionType,
        amountCents: Long,
        merchant: String,
    ) = TransactionEntity(
        accountId = 1,
        categoryId = 2,
        type = type,
        amountCents = amountCents,
        originalCurrency = "LKR",
        originalAmountCents = amountCents,
        merchantRaw = merchant,
        merchantClean = merchant,
        note = null,
        reportedBalanceCents = null,
        smsHash = null,
        source = TransactionSource.MANUAL,
        timestamp = 1_700_000_000_000,
    )
}

private class FakeSplitDao : SplitDao {
    val rows = mutableListOf<SplitEntryEntity>()
    private var nextId = 1L

    override fun observeOwedByPerson(): Flow<List<PersonOwed>> = flowOf(emptyList())

    override fun observeTotalUnsettledCents(): Flow<Long> = flowOf(0)

    override fun observeAll(): Flow<List<SplitEntryEntity>> = flowOf(rows.toList())

    override fun observeReimbursedShares(): Flow<List<ReimbursedShare>> = flowOf(emptyList())

    override fun observeReimbursedExpenseCents(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<Long> = flowOf(0)

    override fun observeReimbursementIncomeCents(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<Long> = flowOf(0)

    override suspend fun getAll(): List<SplitEntryEntity> = rows.toList()

    override suspend fun deleteAll() {
        rows.clear()
    }

    override suspend fun forTransaction(transactionId: Long): List<SplitEntryEntity> =
        rows.filter { it.transactionId == transactionId }

    override suspend fun getByIds(ids: List<Long>): List<SplitEntryEntity> = rows.filter { it.id in ids }

    override suspend fun insert(entry: SplitEntryEntity): Long {
        val id = if (entry.id > 0) entry.id else nextId++
        if (id >= nextId) nextId = id + 1
        rows += entry.copy(id = id)
        return id
    }

    override suspend fun deleteForTransaction(transactionId: Long) {
        rows.removeAll { it.transactionId == transactionId }
    }

    override suspend fun markSettled(
        ids: List<Long>,
        creditId: Long,
        settledAt: Long,
    ) {
        rows.forEachIndexed { index, entry ->
            if (entry.id in ids && !entry.isSettled) {
                rows[index] =
                    entry.copy(
                        isSettled = true,
                        settledTransactionId = creditId,
                        settledAt = settledAt,
                    )
            }
        }
    }
}
