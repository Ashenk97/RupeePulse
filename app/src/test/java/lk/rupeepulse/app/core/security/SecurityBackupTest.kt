package lk.rupeepulse.app.core.security

import kotlinx.coroutines.test.runTest
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.FakeAccountDao
import lk.rupeepulse.app.core.domain.FakeCategoryDao
import lk.rupeepulse.app.core.domain.FakeMerchantRuleDao
import lk.rupeepulse.app.core.domain.FakeTransactionDao
import lk.rupeepulse.app.core.domain.ImmediateTransactionRunner
import lk.rupeepulse.app.core.time.AppClock
import lk.rupeepulse.app.ui.format.HIDDEN_LKR
import lk.rupeepulse.app.ui.format.formatLkr
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneId

class SecurityBackupTest {
    private val zone = ZoneId.of("Asia/Colombo")

    @Test
    fun `lock is on at launch and again as soon as the session closes`() {
        assertFalse(shouldLock(enabled = false, sessionOpen = false))
        assertTrue(shouldLock(enabled = true, sessionOpen = false))
        assertFalse(shouldLock(enabled = true, sessionOpen = true))
    }

    @Test
    fun `hidden balances use one mask`() {
        assertEquals(HIDDEN_LKR, formatLkr(12_845_000, signed = true, hidden = true))
        assertEquals("LKR ••••••", HIDDEN_LKR)
    }

    @Test
    fun `csv quotes commas and keeps cents exact`() {
        val csv =
            transactionsToCsv(
                rows =
                    listOf(
                        transaction(id = 1, merchant = "Keells, Super", note = "He said \"milk\"", amount = 345_050),
                    ),
                accounts = mapOf(1L to account()),
                categories = mapOf(2L to category()),
                zone = zone,
            )

        assertTrue(csv.startsWith("\uFEFFDate,Type,Amount"))
        assertTrue(csv.contains("\"Keells, Super\""))
        assertTrue(csv.contains("\"He said \"\"milk\"\"\""))
        assertTrue(csv.contains("3450.50"))
        assertFalse(csv.contains("345050"))
    }

    @Test
    fun `export filter keeps the matching merchant and type`() {
        val rows =
            listOf(
                transaction(id = 1, merchant = "Keells", type = TransactionType.DEBIT),
                transaction(id = 2, merchant = "Salary", type = TransactionType.CREDIT),
            )
        val visible =
            selectTransactions(
                rows,
                TransactionExportFilter(query = "keells", type = TransactionType.DEBIT),
            )
        assertEquals(listOf(1L), visible.map { it.id })
    }

    @Test
    fun `json backup restores accounts rules and transactions`() =
        runTest {
            val accounts = FakeAccountDao()
            val categories = FakeCategoryDao()
            val rules = FakeMerchantRuleDao()
            val transactions = FakeTransactionDao()
            val manager =
                BackupExportManager(
                    accountDao = accounts,
                    categoryDao = categories,
                    merchantRuleDao = rules,
                    transactionDao = transactions,
                    transactionRunner = ImmediateTransactionRunner,
                    clock = FixedClock(),
                )
            categories.insert(category())
            accounts.insert(account())
            rules.insert(
                MerchantRuleEntity(
                    id = 4,
                    keyword = "KEELLS",
                    cleanName = "Keells",
                    categoryId = 2,
                    isUserOverride = true,
                ),
            )
            transactions.insert(
                transaction(id = 9, merchant = "Keells").copy(receiptImagePath = "receipts/keells.jpg"),
            )

            val raw = manager.exportBackup()
            accounts.rows[0] = accounts.rows[0].copy(balanceCents = 1)
            transactions.deleteAll()

            manager.restore(raw)

            assertEquals(8_421_050, accounts.getAll().single().balanceCents)
            assertEquals("KEELLS", rules.getAll().single().keyword)
            assertTrue(rules.getAll().single().isUserOverride)
            assertEquals(9L, transactions.getAll().single().id)
            assertEquals("receipts/keells.jpg", transactions.getAll().single().receiptImagePath)
            assertEquals(BACKUP_VERSION, decodeBackup(raw).version)
        }

    @Test
    fun `a backup written before receipts still decodes`() {
        val raw =
            """
            {
                "version": 1,
                "exportedAt": 1,
                "accounts": [],
                "categories": [],
                "merchantRules": [],
                "transactions": [
                    {
                        "id": 1,
                        "accountId": 1,
                        "type": "DEBIT",
                        "amountCents": 100,
                        "originalCurrency": "LKR",
                        "merchantRaw": "Keells",
                        "merchantClean": "Keells",
                        "source": "MANUAL",
                        "timestamp": 1
                    }
                ]
            }
            """.trimIndent()
        assertEquals(null, decodeBackup(raw).transactions.single().receiptImagePath)
    }

    private fun account() =
        AccountEntity(
            id = 1,
            bankCode = "COMBANK",
            displayName = "COMBANK **4521",
            accountSuffix = "4521",
            accountType = AccountType.SAVINGS,
            balanceCents = 8_421_050,
        )

    private fun category() =
        CategoryEntity(
            id = 2,
            name = "Groceries",
            iconName = "shopping_cart",
            colorHex = "#00E676",
            monthlyBudgetCents = 4_000_000,
            isIncomeCategory = false,
        )

    private fun transaction(
        id: Long,
        merchant: String,
        note: String? = null,
        amount: Long = 345_000,
        type: TransactionType = TransactionType.DEBIT,
    ) = TransactionEntity(
        id = id,
        accountId = 1,
        categoryId = 2,
        type = type,
        amountCents = amount,
        originalCurrency = "LKR",
        originalAmountCents = amount,
        merchantRaw = merchant,
        merchantClean = merchant,
        note = note,
        reportedBalanceCents = null,
        smsHash = null,
        source = TransactionSource.MANUAL,
        timestamp = 1_765_526_400_000,
    )

    private class FixedClock : AppClock {
        override fun now(): Long = 1_765_526_400_000

        override fun zone(): ZoneId = ZoneId.of("Asia/Colombo")
    }
}
