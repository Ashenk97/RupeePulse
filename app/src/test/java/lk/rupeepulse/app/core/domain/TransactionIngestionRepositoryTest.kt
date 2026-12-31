package lk.rupeepulse.app.core.domain

import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import lk.rupeepulse.app.core.database.DatabaseSeeder
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.dao.RecurringItemDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import lk.rupeepulse.app.core.database.entity.RecurringItemEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountBalance
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.CategorySpendSummary
import lk.rupeepulse.app.core.database.model.MonthlyCashflow
import lk.rupeepulse.app.core.database.model.MonthlyDebit
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.parser.rules.SriLankanBankParser
import lk.rupeepulse.app.core.parser.util.SmsPreFilter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class TransactionIngestionRepositoryTest {
    init {
        homeWidgetRefreshEnabled = false
    }

    private val accounts = FakeAccountDao()
    private val categories = FakeCategoryDao()
    private val transactions = FakeTransactionDao()
    private val rules = FakeMerchantRuleDao()
    private val payday = InMemoryPaydayStore()
    private val rates = InMemoryExchangeRateStore()
    private val repository =
        TransactionIngestionRepository(
            transactionRunner = ImmediateTransactionRunner,
            accountDao = accounts,
            categoryDao = categories,
            transactionDao = transactions,
            merchantRuleDao = rules,
            parser = SriLankanBankParser(),
            currencyConverter = CurrencyConverter(rates),
            merchantCategorizer = MerchantCategorizer(rules, categories),
            recurringDetector = RecurringDetector(transactions, FakeRecurringItemDao()),
            paydayStore = payday,
            context = mockk(relaxed = true),
        )

    private var otherId = 0L
    private var salaryId = 0L
    private var groceriesId = 0L
    private var shoppingId = 0L

    @BeforeEach
    fun seedCategories() =
        runTest {
            otherId = categories.insert(category("Other"))
            salaryId = categories.insert(category("Salary & Income", income = true))
            groceriesId = categories.insert(category("Groceries"))
            shoppingId = categories.insert(category("Shopping"))
        }

    @Test
    fun `auto-creates an account from the bank suffix and reuses it`() =
        runTest {
            val created = repository.ingestSms("COMBANK", COMBANK_POS, RECEIVED_AT)
            val again = repository.ingestSms("COMBANK", SALARY_CREDIT, RECEIVED_AT)

            assertTrue(created is IngestionOutcome.Recorded)
            assertTrue((created as IngestionOutcome.Recorded).accountCreated)
            assertTrue(again is IngestionOutcome.Recorded)
            assertFalse((again as IngestionOutcome.Recorded).accountCreated)
            assertEquals(created.accountId, again.accountId)
            assertEquals(1, accounts.rows.size)
            val account = accounts.rows.single()
            assertEquals("COMBANK", account.bankCode)
            assertEquals("4521", account.accountSuffix)
            assertEquals("COMBANK **4521", account.displayName)
            assertEquals(AccountType.SAVINGS, account.accountType)
            assertEquals("LKR", account.currency)
            assertEquals(26_921_050L, account.balanceCents)
        }

    @Test
    fun `reported avl bal overwrites the account balance`() =
        runTest {
            val outcome = repository.ingestSms("COMBANK", COMBANK_POS, RECEIVED_AT)

            assertTrue(outcome is IngestionOutcome.Recorded)
            val account = accounts.rows.single()
            val transaction = transactions.rows.single()
            assertEquals(345_000L, transaction.amountCents)
            assertEquals(TransactionType.DEBIT, transaction.type)
            assertEquals(8_421_050L, transaction.reportedBalanceCents)
            assertEquals(8_421_050L, account.balanceCents)
            assertEquals(RECEIVED_AT, account.lastSyncedAt)
        }

    @Test
    fun `missing reported balance adjusts the ledger by the lkr amount`() =
        runTest {
            val first = repository.ingestSms("FRIMI", FRIMI_NO_BALANCE, RECEIVED_AT)
            val second = repository.ingestSms("FRIMI", FRIMI_NO_BALANCE, RECEIVED_AT + 300_000L)

            assertTrue(first is IngestionOutcome.Recorded)
            assertTrue(second is IngestionOutcome.Recorded)
            assertEquals(1, accounts.rows.size)
            assertEquals("FRIMI unassigned", accounts.rows.single().displayName)
            assertEquals(-170_000L, accounts.rows.single().balanceCents)
            assertEquals(2, transactions.rows.size)
            assertTrue(transactions.rows.all { it.reportedBalanceCents == null })
        }

    @Test
    fun `converts foreign currency into lkr cents and keeps the original amount`() =
        runTest {
            val outcome = repository.ingestSms("COMBANK", USD_CARD, RECEIVED_AT)

            assertTrue(outcome is IngestionOutcome.Recorded)
            val account = accounts.rows.single()
            val transaction = transactions.rows.single()
            assertEquals("COMBANK **8812", account.displayName)
            assertEquals(AccountType.CREDIT_CARD, account.accountType)
            assertEquals(-449_700L, account.balanceCents)
            assertEquals(449_700L, transaction.amountCents)
            assertEquals("USD", transaction.originalCurrency)
            assertEquals(1_499L, transaction.originalAmountCents)
            assertEquals(14_200_000L, transaction.reportedBalanceCents)
            assertEquals(TransactionSource.SMS_AUTO, transaction.source)
        }

    @Test
    fun `a credit card payment is a settlement transfer and not income`() =
        runTest {
            categories.insert(category("Transfers"))
            val outcome =
                repository.ingestSms(
                    "COMBANK",
                    "Card **8812 credited with LKR 45,000.00",
                    RECEIVED_AT,
                ) as IngestionOutcome.Recorded

            val saved = transactions.getById(outcome.transactionId)!!
            assertEquals(TransactionType.TRANSFER, saved.type)
            assertEquals("Card Settlement", saved.merchantClean)
            assertEquals("Transfers", categories.rows.first { it.id == saved.categoryId }.name)
            assertEquals(AccountType.CREDIT_CARD, accounts.rows.single().accountType)
        }

    @Test
    fun `an atm withdrawal is a transfer into the cash wallet`() =
        runTest {
            categories.insert(category("Transfers"))
            val body =
                "Your A/C **4521 has been debited by LKR 4,500.00 on 12/12/2026 " +
                    "for ATM WITHDRAWAL. Avl Bal LKR 80,000.00"
            val outcome = repository.ingestSms("COMBANK", body, RECEIVED_AT) as IngestionOutcome.Recorded

            val saved = transactions.getById(outcome.transactionId)!!
            assertEquals(TransactionType.TRANSFER, saved.type)
            assertEquals(450_000L, saved.amountCents)
            assertEquals("ATM Withdrawal", saved.merchantClean)
            val bank = accounts.rows.single { it.bankCode == "COMBANK" }
            val wallet = accounts.rows.single { it.bankCode == DatabaseSeeder.CASH_WALLET_BANK }
            assertEquals(8_000_000L, bank.balanceCents)
            assertEquals(450_000L, wallet.balanceCents)
            assertEquals(DatabaseSeeder.CASH_WALLET_SUFFIX, wallet.accountSuffix)
            assertEquals(DatabaseSeeder.CASH_WALLET_NAME, wallet.displayName)
            assertEquals(AccountType.WALLET, wallet.accountType)
            assertEquals(wallet.id, saved.counterAccountId)
            assertEquals("Transfers", categories.rows.first { it.id == saved.categoryId }.name)

            repository.ingestSms(
                "COMBANK",
                "Your A/C **4521 has been debited by LKR 1,000.00 on 12/12/2026 for CDM. Avl Bal LKR 70,000.00",
                RECEIVED_AT + 300_000L,
            )
            assertEquals(7_000_000L, accounts.rows.single { it.bankCode == "COMBANK" }.balanceCents)
            assertEquals(450_000L, accounts.rows.single { it.accountSuffix == "WALLET" }.balanceCents)
            assertEquals(TransactionType.DEBIT, transactions.rows.last().type)
        }

    @Test
    fun `an updated fx rate changes the converted lkr amount`() =
        runTest {
            rates.updateRate("USD", BigDecimal("310"))

            repository.ingestSms("COMBANK", USD_CARD, RECEIVED_AT)

            val transaction = transactions.rows.single()
            assertEquals(464_690L, transaction.amountCents)
            assertEquals("USD", transaction.originalCurrency)
            assertEquals(1_499L, transaction.originalAmountCents)
            assertEquals(-464_690L, accounts.rows.single().balanceCents)
        }

    @Test
    fun `rejects a duplicate sms hash without changing the ledger`() =
        runTest {
            val first = repository.ingestSms("COMBANK", COMBANK_POS, RECEIVED_AT)
            val duplicate = repository.ingestSms("COMBANK", COMBANK_POS, RECEIVED_AT)

            assertTrue(first is IngestionOutcome.Recorded)
            assertTrue(duplicate is IngestionOutcome.Duplicate)
            assertEquals((first as IngestionOutcome.Recorded).transactionId, transactions.rows.single().id)
            assertEquals(
                transactions.rows.single().smsHash,
                (duplicate as IngestionOutcome.Duplicate).smsHash,
            )
            assertEquals(1, accounts.rows.size)
            assertEquals(1, transactions.rows.size)
            assertEquals(8_421_050L, accounts.rows.single().balanceCents)
        }

    @Test
    fun `the same sms body is a duplicate even when the paste time differs`() =
        runTest {
            val first = repository.ingestSms("COMBANK", COMBANK_POS, RECEIVED_AT)
            val duplicate =
                repository.ingestSms(
                    "COMBANK",
                    COMBANK_POS,
                    RECEIVED_AT + 3_600_000L,
                    TransactionSource.PASTED,
                )

            assertTrue(first is IngestionOutcome.Recorded)
            assertTrue(duplicate is IngestionOutcome.Duplicate)
            assertEquals(1, transactions.rows.size)
        }

    @Test
    fun `a live suffix matches the saved last four`() =
        runTest {
            accounts.insert(
                lk.rupeepulse.app.core.database.entity.AccountEntity(
                    bankCode = "HNB",
                    displayName = "HNB **0091",
                    accountSuffix = "0091",
                    accountType = AccountType.SAVINGS,
                    balanceCents = 0,
                ),
            )
            repository.ingestSms(
                "HNB",
                "LKR 15,000.00 credited to Ac No:01901XXXXX91 on 29/12/26 16:07:44 " +
                    "Reason:CEFT-PAY Bal:LKR 22,500.00",
                RECEIVED_AT,
            )
            assertEquals(1, accounts.rows.size)
            assertEquals("0091", accounts.rows.single().accountSuffix)
            assertEquals(2_250_000L, accounts.rows.single().balanceCents)
        }

    @Test
    fun `ignores an otp and writes nothing`() =
        runTest {
            val outcome =
                repository.ingestSms(
                    "COMBANK",
                    "Your OTP is 482193. Do not share it.",
                    RECEIVED_AT,
                )

            assertTrue(outcome is IngestionOutcome.Ignored)
            assertEquals(SmsPreFilter.SECURITY_REASON, (outcome as IngestionOutcome.Ignored).reason)
            assertTrue(accounts.rows.isEmpty())
            assertTrue(transactions.rows.isEmpty())
        }

    @Test
    fun `learns a user merchant rule and recategorizes uncategorized matches`() =
        runTest {
            rules.insert(
                MerchantRuleEntity(
                    keyword = "KEELLS",
                    cleanName = "Keells",
                    categoryId = groceriesId,
                    isUserOverride = false,
                ),
            )
            repository.ingestSms("COMBANK", COMBANK_POS, RECEIVED_AT)
            repository.ingestSms("COMBANK", BAREFOOT, RECEIVED_AT)

            val keellsBefore = transactions.rows.single { it.merchantRaw.contains("KEELLS") }
            val barefootBefore = transactions.rows.single { it.merchantRaw.contains("BAREFOOT") }
            assertEquals("Keells", keellsBefore.merchantClean)
            assertEquals(groceriesId, keellsBefore.categoryId)
            assertEquals("BAREFOOT GALLERY", barefootBefore.merchantClean)
            assertEquals(otherId, barefootBefore.categoryId)

            repository.learnMerchantRule("POS PURCHASE BAREFOOT GALLERY", "Barefoot", shoppingId)

            val learned = rules.rows.single { it.keyword == "BAREFOOT GALLERY" }
            assertEquals("Barefoot", learned.cleanName)
            assertEquals(shoppingId, learned.categoryId)
            assertTrue(learned.isUserOverride)
            val keellsAfter = transactions.rows.single { it.id == keellsBefore.id }
            val barefootAfter = transactions.rows.single { it.id == barefootBefore.id }
            assertEquals("Keells", keellsAfter.merchantClean)
            assertEquals(groceriesId, keellsAfter.categoryId)
            assertEquals("Barefoot", barefootAfter.merchantClean)
            assertEquals(shoppingId, barefootAfter.categoryId)
        }

    @Test
    fun `prefers a user override when several keywords match`() =
        runTest {
            rules.insert(
                MerchantRuleEntity(
                    keyword = "KEELLS",
                    cleanName = "Keells",
                    categoryId = groceriesId,
                    isUserOverride = false,
                ),
            )
            rules.insert(
                MerchantRuleEntity(
                    keyword = "SUPER",
                    cleanName = "Super Mart",
                    categoryId = shoppingId,
                    isUserOverride = true,
                ),
            )

            repository.ingestSms("COMBANK", COMBANK_POS, RECEIVED_AT)

            val transaction = transactions.rows.single()
            assertEquals("Super Mart", transaction.merchantClean)
            assertEquals(shoppingId, transaction.categoryId)
        }

    @Test
    fun `matching credit and debit on different accounts become one transfer`() =
        runTest {
            val debit =
                "Your A/C **4521 has been debited by LKR 2,500.00 on 12/12/2026 " +
                    "for POS PURCHASE BOOKSHOP. Avl Bal LKR 10,000.00"
            val credit =
                "Your A/C **7788 has been credited with LKR 2,500.00 from AMAL PERERA. Avl Bal LKR 12,500.00"
            repository.ingestSms("COMBANK", debit, RECEIVED_AT)
            repository.ingestSms("COMBANK", credit, RECEIVED_AT + 60_000L)

            assertEquals(2, transactions.rows.size)
            assertTrue(transactions.rows.all { it.type == TransactionType.TRANSFER })
            val first = transactions.rows[0]
            val second = transactions.rows[1]
            assertEquals(second.id, first.linkedTransferId)
            assertEquals(first.id, second.linkedTransferId)
            assertTrue(first.accountId != second.accountId)
        }

    @Test
    fun `credits with no merchant rule fall back to salary and income`() =
        runTest {
            repository.ingestSms("COMBANK", SALARY_CREDIT, RECEIVED_AT)

            val transaction = transactions.rows.single()
            assertEquals(TransactionType.CREDIT, transaction.type)
            assertEquals("SALARY", transaction.merchantClean)
            assertEquals(salaryId, transaction.categoryId)
            assertEquals(18_500_000L, transaction.amountCents)
            assertEquals(18_500_000L, payday.current?.amountCents)
            assertEquals(transaction.id, payday.current?.transactionId)
        }

    private fun category(
        name: String,
        income: Boolean = false,
    ) = CategoryEntity(
        name = name,
        iconName = "category",
        colorHex = "#9CA3AF",
        monthlyBudgetCents = 0,
        isIncomeCategory = income,
    )

    private companion object {
        const val RECEIVED_AT: Long = 1_735_000_000_000L
        const val COMBANK_POS =
            "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 " +
                "for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50"
        const val SALARY_CREDIT =
            "Your A/C **4521 has been credited with LKR 185,000.00 from SALARY. Avl Bal LKR 269,210.50"
        const val USD_CARD =
            "Purchase of USD 14.99 at CURSOR AI on Card **8812. Avl Bal LKR 142,000.00"
        const val BAREFOOT =
            "Your A/C **4521 has been debited by LKR 500.00 on 12/12/2026 " +
                "for POS PURCHASE BAREFOOT GALLERY. Avl Bal LKR 1,000.00"
        const val FRIMI_NO_BALANCE = "FriMi: You paid LKR 850.00 to KEELLS."
    }
}

internal object ImmediateTransactionRunner : TransactionRunner {
    override suspend fun <T> inTransaction(block: suspend () -> T): T = block()
}

internal class FakeAccountDao : AccountDao {
    val rows = mutableListOf<AccountEntity>()
    private var nextId = 1L

    override fun observeActiveAccounts(): Flow<List<AccountEntity>> = flowOf(rows.filter { !it.isArchived })

    override fun observeAllAccounts(): Flow<List<AccountEntity>> = flowOf(rows.toList())

    override suspend fun getAll(): List<AccountEntity> = rows.toList()

    override suspend fun deleteAll() {
        rows.clear()
    }

    override fun observeAccountBalances(): Flow<List<AccountBalance>> = flowOf(emptyList())

    override suspend fun getById(id: Long): AccountEntity? = rows.find { it.id == id }

    override suspend fun findByBankAndSuffix(
        bankCode: String,
        accountSuffix: String,
    ): AccountEntity? = rows.find { it.bankCode == bankCode && it.accountSuffix == accountSuffix }

    override suspend fun updateBalance(
        accountId: Long,
        balanceCents: Long,
        syncedAt: Long,
    ) {
        val index = rows.indexOfFirst { it.id == accountId }
        rows[index] = rows[index].copy(balanceCents = balanceCents, lastSyncedAt = syncedAt)
    }

    override suspend fun insert(account: AccountEntity): Long {
        val id = if (account.id > 0) account.id else nextId++
        if (id >= nextId) nextId = id + 1
        rows += account.copy(id = id)
        return id
    }

    override suspend fun update(account: AccountEntity) {
        val index = rows.indexOfFirst { it.id == account.id }
        rows[index] = account
    }

    override suspend fun setArchived(
        id: Long,
        archived: Boolean,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        rows[index] = rows[index].copy(isArchived = archived)
    }

    override suspend fun deleteById(id: Long) {
        rows.removeAll { it.id == id }
    }
}

internal class FakeCategoryDao : CategoryDao {
    val rows = mutableListOf<CategoryEntity>()
    private var nextId = 1L

    override fun observeAll(): Flow<List<CategoryEntity>> = flowOf(rows.toList())

    override fun observeById(id: Long): Flow<CategoryEntity?> = flowOf(rows.find { it.id == id })

    override suspend fun findByName(name: String): CategoryEntity? =
        rows.find { it.name.equals(name, ignoreCase = true) }

    override suspend fun getAll(): List<CategoryEntity> = rows.toList()

    override suspend fun deleteAll() {
        rows.clear()
    }

    override suspend fun insert(category: CategoryEntity): Long {
        val id = if (category.id > 0) category.id else nextId++
        if (id >= nextId) nextId = id + 1
        rows += category.copy(id = id)
        return id
    }

    override suspend fun insertAll(categories: List<CategoryEntity>) {
        categories.forEach { insert(it) }
    }

    override suspend fun update(category: CategoryEntity) {
        val index = rows.indexOfFirst { it.id == category.id }
        rows[index] = category
    }

    override suspend fun updateBudget(
        id: Long,
        monthlyBudgetCents: Long,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        rows[index] = rows[index].copy(monthlyBudgetCents = monthlyBudgetCents)
    }

    override suspend fun setPaused(
        id: Long,
        paused: Boolean,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        rows[index] = rows[index].copy(isPaused = paused)
    }
}

internal class FakeTransactionDao : TransactionDao {
    val rows = mutableListOf<TransactionEntity>()
    private var nextId = 1L

    override fun observeRecent(limit: Int): Flow<List<TransactionEntity>> = flowOf(rows.take(limit))

    override fun observeSince(startInclusive: Long): Flow<List<TransactionEntity>> =
        flowOf(rows.filter { it.timestamp >= startInclusive }.sortedBy { it.timestamp })

    override fun observeAll(): Flow<List<TransactionEntity>> = flowOf(rows.toList())

    override fun observeMonthlyTotals(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<MonthlyCashflow> = flowOf(MonthlyCashflow(0, 0))

    override fun observeCategorySpend(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<List<CategorySpendSummary>> = flowOf(emptyList())

    override fun observeMonthlyDebits(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<List<MonthlyDebit>> =
        flowOf(
            rows
                .filter { transaction ->
                    transaction.type == TransactionType.DEBIT &&
                        !transaction.excludedFromBudget &&
                        transaction.timestamp in startInclusive until endExclusive
                }.map { transaction ->
                    MonthlyDebit(
                        timestamp = transaction.timestamp,
                        amountCents = transaction.amountCents,
                        merchantClean = transaction.merchantClean,
                        categoryId = transaction.categoryId,
                        transactionId = transaction.id,
                    )
                },
        )

    override fun observeNetSpendCents(
        accountId: Long,
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<Long> =
        flowOf(
            rows
                .filter { transaction ->
                    transaction.accountId == accountId &&
                        transaction.timestamp in startInclusive until endExclusive
                }.sumOf { transaction ->
                    when (transaction.type) {
                        TransactionType.DEBIT -> transaction.amountCents
                        TransactionType.CREDIT, TransactionType.TRANSFER -> -transaction.amountCents
                    }
                },
        )

    override suspend fun getAll(): List<TransactionEntity> = rows.toList()

    override suspend fun deleteAll() {
        rows.clear()
    }

    override suspend fun debitsForMerchant(merchantClean: String): List<TransactionEntity> =
        rows
            .filter { transaction ->
                transaction.type == TransactionType.DEBIT &&
                    transaction.merchantClean.equals(merchantClean, ignoreCase = true)
            }.sortedBy { it.timestamp }

    override suspend fun getById(id: Long): TransactionEntity? = rows.find { it.id == id }

    override suspend fun findBySmsHash(smsHash: String): TransactionEntity? = rows.find { it.smsHash == smsHash }

    override suspend fun existsByHash(smsHash: String): Boolean = rows.any { it.smsHash == smsHash }

    override suspend fun existsByRawBody(rawBody: String): Boolean = rows.any { it.rawBody == rawBody }

    override suspend fun findByRawBody(rawBody: String): TransactionEntity? = rows.find { it.rawBody == rawBody }

    override suspend fun latestReportedBalance(accountId: Long): Long? =
        rows
            .filter { it.accountId == accountId && it.reportedBalanceCents != null }
            .maxWithOrNull(compareBy<TransactionEntity> { it.timestamp }.thenBy { it.id })
            ?.reportedBalanceCents

    override suspend fun findUncategorized(fallbackCategoryIds: List<Long>): List<TransactionEntity> =
        rows.filter { it.categoryId == null || it.categoryId in fallbackCategoryIds }

    override suspend fun findWithoutCategory(): List<TransactionEntity> = rows.filter { it.categoryId == null }

    override suspend fun updateCategory(
        id: Long,
        categoryId: Long,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        rows[index] = rows[index].copy(categoryId = categoryId)
    }

    override suspend fun updateDetails(
        id: Long,
        merchantClean: String,
        note: String?,
        accountId: Long,
        categoryId: Long?,
        counterAccountId: Long?,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        rows[index] =
            rows[index].copy(
                merchantClean = merchantClean,
                note = note,
                accountId = accountId,
                categoryId = categoryId,
                counterAccountId = counterAccountId,
            )
    }

    override suspend fun updateReceiptPath(
        id: Long,
        path: String?,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        rows[index] = rows[index].copy(receiptImagePath = path)
    }

    override suspend fun updateTags(
        id: Long,
        tagsCsv: String?,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        rows[index] = rows[index].copy(tagsCsv = tagsCsv)
    }

    override suspend fun setExcludedFromBudget(
        id: Long,
        excluded: Boolean,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        rows[index] = rows[index].copy(excludedFromBudget = excluded)
    }

    override suspend fun findTransferCandidates(
        accountId: Long,
        amountCents: Long,
        oppositeType: TransactionType,
        startInclusive: Long,
        endInclusive: Long,
    ): List<TransactionEntity> =
        rows.filter { transaction ->
            transaction.accountId != accountId &&
                transaction.amountCents == amountCents &&
                transaction.type == oppositeType &&
                transaction.linkedTransferId == null &&
                transaction.timestamp in startInclusive..endInclusive
        }

    override suspend fun linkAsTransfer(
        id: Long,
        linkedId: Long,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        rows[index] = rows[index].copy(type = TransactionType.TRANSFER, linkedTransferId = linkedId)
    }

    override suspend fun reassignAccount(
        sourceId: Long,
        targetId: Long,
    ) {
        rows.replaceAll { transaction ->
            if (transaction.accountId == sourceId) transaction.copy(accountId = targetId) else transaction
        }
    }

    override suspend fun reassignCounterAccount(
        sourceId: Long,
        targetId: Long,
    ) {
        rows.replaceAll { transaction ->
            if (transaction.counterAccountId == sourceId) transaction.copy(counterAccountId = targetId) else transaction
        }
    }

    override suspend fun clearCounterAccount(accountId: Long) {
        rows.replaceAll { transaction ->
            if (transaction.counterAccountId == accountId) transaction.copy(counterAccountId = null) else transaction
        }
    }

    override suspend fun deleteByAccountId(accountId: Long) {
        rows.removeAll { it.accountId == accountId }
    }

    override suspend fun deleteById(id: Long) {
        rows.removeAll { it.id == id }
    }

    override suspend fun updateCategorization(
        id: Long,
        cleanName: String,
        categoryId: Long,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        rows[index] = rows[index].copy(merchantClean = cleanName, categoryId = categoryId)
    }

    override suspend fun insert(transaction: TransactionEntity): Long {
        val id = if (transaction.id > 0) transaction.id else nextId++
        if (id >= nextId) nextId = id + 1
        rows += transaction.copy(id = id)
        return id
    }
}

internal class FakeMerchantRuleDao : MerchantRuleDao {
    val rows = mutableListOf<MerchantRuleEntity>()
    private var nextId = 1L

    override fun observeAll(): Flow<List<MerchantRuleEntity>> = flowOf(rows.toList())

    override suspend fun getAll(): List<MerchantRuleEntity> = rows.toList()

    override suspend fun findByKeyword(keyword: String): MerchantRuleEntity? =
        rows.find { it.keyword.equals(keyword, ignoreCase = true) }

    override suspend fun insert(rule: MerchantRuleEntity): Long {
        check(rows.none { it.keyword.equals(rule.keyword, ignoreCase = true) }) {
            "keyword already exists"
        }
        val id = if (rule.id > 0) rule.id else nextId++
        if (id >= nextId) nextId = id + 1
        rows += rule.copy(id = id)
        return id
    }

    override suspend fun upsert(rule: MerchantRuleEntity): Long {
        val index =
            rows.indexOfFirst {
                (rule.id != 0L && it.id == rule.id) || it.keyword.equals(rule.keyword, ignoreCase = true)
            }
        val id = if (index >= 0) rows[index].id else nextId++
        val stored = rule.copy(id = id)
        if (index >= 0) rows[index] = stored else rows += stored
        return id
    }

    override suspend fun deleteById(id: Long) {
        rows.removeAll { it.id == id }
    }

    override suspend fun deleteAll() {
        rows.clear()
    }
}

internal class FakeRecurringItemDao : RecurringItemDao {
    val rows = mutableListOf<RecurringItemEntity>()
    private var nextId = 1L

    override fun observeUpcoming(): Flow<List<RecurringItemEntity>> =
        flowOf(rows.filter { it.isActive }.sortedBy { it.nextDueTimestamp })

    override fun observeMonthlyCommitmentCents(): Flow<Long> =
        flowOf(
            rows.filter { it.isActive }.sumOf { item ->
                monthlyCommitmentCents(item.expectedAmountCents, item.billingCycleDays)
            },
        )

    override suspend fun findByKeyword(keyword: String): RecurringItemEntity? =
        rows.find { it.merchantKeyword.equals(keyword, ignoreCase = true) }

    override suspend fun dueBetween(
        now: Long,
        until: Long,
    ): List<RecurringItemEntity> =
        rows
            .filter { item ->
                item.isActive && item.nextDueTimestamp > now && item.nextDueTimestamp <= until
            }.sortedBy { it.nextDueTimestamp }

    override suspend fun insert(item: RecurringItemEntity): Long {
        val id = if (item.id > 0) item.id else nextId++
        if (id >= nextId) nextId = id + 1
        rows += item.copy(id = id)
        return id
    }

    override suspend fun update(item: RecurringItemEntity) {
        val index = rows.indexOfFirst { it.id == item.id }
        if (index >= 0) rows[index] = item
    }

    override suspend fun reassignAccount(
        sourceId: Long,
        targetId: Long,
    ) {
        rows.replaceAll { item ->
            if (item.accountId == sourceId) item.copy(accountId = targetId) else item
        }
    }

    override suspend fun deleteByAccountId(accountId: Long) {
        rows.removeAll { it.accountId == accountId }
    }

    override suspend fun getAll(): List<RecurringItemEntity> = rows.toList()

    override suspend fun deleteAll() {
        rows.clear()
    }

    override suspend fun setRemainingInstallments(
        id: Long,
        remaining: Int?,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        if (index < 0) return
        val active = if (remaining == 0) false else rows[index].isActive
        rows[index] = rows[index].copy(remainingInstallments = remaining, isActive = active)
    }

    override fun observeAll(): Flow<List<RecurringItemEntity>> =
        flowOf(rows.sortedWith(compareByDescending<RecurringItemEntity> { it.isActive }.thenBy { it.nextDueTimestamp }))

    override suspend fun setActive(
        id: Long,
        active: Boolean,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        if (index >= 0) rows[index] = rows[index].copy(isActive = active)
    }

    override suspend fun setReminderLeadDays(
        id: Long,
        days: Int,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        if (index >= 0) rows[index] = rows[index].copy(reminderLeadDays = days)
    }

    override suspend fun setTrialEndsAt(
        id: Long,
        trialEndsAt: Long?,
    ) {
        val index = rows.indexOfFirst { it.id == id }
        if (index >= 0) rows[index] = rows[index].copy(trialEndsAt = trialEndsAt)
    }
}
