package lk.rupeepulse.app.core.domain

import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LedgerEditorTest {
    init {
        homeWidgetRefreshEnabled = false
    }

    private val accounts = FakeAccountDao()
    private val transactions = FakeTransactionDao()
    private val categories = FakeCategoryDao()
    private val rules = FakeMerchantRuleDao()
    private val editor =
        LedgerEditor(
            transactionRunner = ImmediateTransactionRunner,
            transactionDao = transactions,
            accountDao = accounts,
            ingestion =
                TransactionIngestionRepository(
                    transactionRunner = ImmediateTransactionRunner,
                    accountDao = accounts,
                    categoryDao = categories,
                    transactionDao = transactions,
                    merchantRuleDao = rules,
                    parser =
                        lk.rupeepulse.app.core.parser.rules
                            .SriLankanBankParser(),
                    currencyConverter = CurrencyConverter(InMemoryExchangeRateStore()),
                    merchantCategorizer = MerchantCategorizer(rules, categories),
                    recurringDetector = RecurringDetector(transactions, FakeRecurringItemDao()),
                    paydayStore = InMemoryPaydayStore(),
                    context = mockk(relaxed = true),
                ),
        )

    @Test
    fun `manual debit lowers the cash balance`() =
        runTest {
            val wallet = accounts.insert(account("CASH", "MAIN", AccountType.WALLET, 100_000))

            val id =
                editor.recordManual(
                    ManualEntry(
                        type = TransactionType.DEBIT,
                        amountCents = 25_000,
                        merchant = "",
                        accountId = wallet,
                        counterAccountId = null,
                        categoryId = null,
                        note = "tea",
                        timestamp = 1_700_000_000_000,
                    ),
                )

            val saved = transactions.getById(id)!!
            assertEquals("Cash", saved.merchantClean)
            assertEquals(75_000, accounts.getById(wallet)!!.balanceCents)
        }

    @Test
    fun `manual transfer moves cents between two accounts`() =
        runTest {
            val from = accounts.insert(account("COMBANK", "4521", AccountType.SAVINGS, 100_000))
            val to = accounts.insert(account("HNB", "1104", AccountType.CURRENT, 50_000))

            editor.recordManual(
                ManualEntry(
                    type = TransactionType.TRANSFER,
                    amountCents = 10_000,
                    merchant = "Rent move",
                    accountId = from,
                    counterAccountId = to,
                    categoryId = null,
                    note = null,
                    timestamp = 1_700_000_000_000,
                ),
            )

            assertEquals(90_000, accounts.getById(from)!!.balanceCents)
            assertEquals(60_000, accounts.getById(to)!!.balanceCents)
            assertEquals(to, transactions.rows.single().counterAccountId)
        }

    @Test
    fun `delete and undo restore a manual balance`() =
        runTest {
            val wallet = accounts.insert(account("CASH", "MAIN", AccountType.WALLET, 100_000))
            val id =
                editor.recordManual(
                    ManualEntry(
                        type = TransactionType.DEBIT,
                        amountCents = 25_000,
                        merchant = "Market",
                        accountId = wallet,
                        counterAccountId = null,
                        categoryId = null,
                        note = null,
                        timestamp = 1_700_000_000_000,
                    ),
                )

            val removed = editor.deleteForUndo(id)!!
            assertEquals(100_000, accounts.getById(wallet)!!.balanceCents)
            assertNull(transactions.getById(id))

            editor.restore(removed)
            assertEquals(75_000, accounts.getById(wallet)!!.balanceCents)
            assertEquals("Market", transactions.getById(id)!!.merchantClean)
        }

    @Test
    fun `deleting an sms row reverses the reported balance when nothing remains`() =
        runTest {
            val savings = accounts.insert(account("COMBANK", "4521", AccountType.SAVINGS, 8_421_050))
            val id =
                transactions.insert(
                    TransactionEntity(
                        accountId = savings,
                        categoryId = null,
                        type = TransactionType.DEBIT,
                        amountCents = 345_000,
                        originalCurrency = "LKR",
                        originalAmountCents = 345_000,
                        merchantRaw = "POS PURCHASE KEELLS SUPER",
                        merchantClean = "Keells",
                        note = null,
                        reportedBalanceCents = 8_421_050,
                        smsHash = "hash",
                        source = TransactionSource.SMS_AUTO,
                        timestamp = 1_700_000_000_000,
                        rawBody = "Your A/C **4521 has been debited",
                    ),
                )

            editor.deleteForUndo(id)
            assertEquals(8_766_050, accounts.getById(savings)!!.balanceCents)
        }

    @Test
    fun `saving with learn stores a user override`() =
        runTest {
            val other = categories.insert(category("Other"))
            val shopping = categories.insert(category("Shopping"))
            val savings = accounts.insert(account("COMBANK", "4521", AccountType.SAVINGS, 1_000))
            val id =
                transactions.insert(
                    TransactionEntity(
                        accountId = savings,
                        categoryId = other,
                        type = TransactionType.DEBIT,
                        amountCents = 50_000,
                        originalCurrency = "LKR",
                        originalAmountCents = 50_000,
                        merchantRaw = "POS PURCHASE BAREFOOT GALLERY",
                        merchantClean = "BAREFOOT GALLERY",
                        note = null,
                        reportedBalanceCents = 1_000,
                        smsHash = null,
                        source = TransactionSource.MANUAL,
                        timestamp = 1_700_000_000_000,
                    ),
                )

            editor.saveDetails(
                TransactionEdits(
                    id = id,
                    merchantClean = "Barefoot",
                    note = "gifts",
                    accountId = savings,
                    counterAccountId = null,
                    categoryId = shopping,
                    learnRule = true,
                ),
            )

            val rule = rules.rows.single()
            assertEquals("BAREFOOT GALLERY", rule.keyword)
            assertEquals("Barefoot", rule.cleanName)
            assertEquals(shopping, rule.categoryId)
            assertTrue(rule.isUserOverride)
            assertEquals("Barefoot", transactions.getById(id)!!.merchantClean)
            assertEquals("gifts", transactions.getById(id)!!.note)
            assertEquals(1_000, accounts.getById(savings)!!.balanceCents)
        }

    private fun account(
        bank: String,
        suffix: String,
        type: AccountType,
        balance: Long,
    ) = AccountEntity(
        bankCode = bank,
        displayName = "$bank **$suffix",
        accountSuffix = suffix,
        accountType = type,
        balanceCents = balance,
    )

    private fun category(name: String) =
        CategoryEntity(
            name = name,
            iconName = "category",
            colorHex = "#9CA3AF",
            monthlyBudgetCents = 0,
            isIncomeCategory = false,
        )
}
