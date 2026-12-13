package lk.rupeepulse.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import lk.rupeepulse.app.core.database.RupeePulseDatabase
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.domain.IngestionOutcome
import lk.rupeepulse.app.core.domain.TransactionIngestionRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class SmsIngestionTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject lateinit var database: RupeePulseDatabase

    @Inject lateinit var repository: TransactionIngestionRepository

    @Inject lateinit var accountDao: AccountDao

    @Inject lateinit var categoryDao: CategoryDao

    @Inject lateinit var transactionDao: TransactionDao

    @Inject lateinit var merchantRuleDao: MerchantRuleDao

    @Before
    fun setUp() {
        hiltRule.inject()
        runBlocking { reseedLedger(database, categoryDao, merchantRuleDao) }
    }

    @Test
    fun fiveBankAlertsCreateAccountsCategorizeMerchantsAndIgnoreReplays() =
        runBlocking {
            val recorded =
                SAMPLES.map { sample ->
                    repository.ingestSms(sample.sender, sample.body, sample.timestamp)
                }
            assertTrue(recorded.all { it is IngestionOutcome.Recorded })

            val replay = repository.ingestSms(HNB_DIALOG.sender, HNB_DIALOG.body, HNB_DIALOG.timestamp)
            assertTrue(replay is IngestionOutcome.Duplicate)
            assertEquals(5, transactionDao.getAll().size)

            val accounts = accountDao.getAll()
            assertEquals(4, accounts.size)
            val combank = accounts.single { it.bankCode == "COMBANK" && it.accountSuffix == "4521" }
            assertEquals(AccountType.SAVINGS, combank.accountType)
            assertEquals(26_921_050L, combank.balanceCents)
            val sampath = accounts.single { it.bankCode == "SAMPATH" }
            assertEquals(AccountType.CREDIT_CARD, sampath.accountType)
            assertEquals("3390", sampath.accountSuffix)
            assertEquals(9_380_000L, sampath.balanceCents)
            val hnb = accounts.single { it.bankCode == "HNB" }
            assertEquals("7723", hnb.accountSuffix)
            assertEquals(3_140_025L, hnb.balanceCents)
            val seylan = accounts.single { it.bankCode == "SEYLAN" }
            assertEquals("2288", seylan.accountSuffix)
            assertEquals(1_800_000L, seylan.balanceCents)

            val categories = categoryDao.getAll().associateBy { it.id }

            suspend fun categoryOf(merchant: String): String {
                val transaction = transactionDao.getAll().single { it.merchantClean == merchant }
                return categories.getValue(transaction.categoryId!!).name
            }
            assertEquals("Groceries", categoryOf("Keells"))
            assertEquals("Groceries", categoryOf("Cargills"))
            assertEquals("Bills & Utilities", categoryOf("Dialog"))
            assertEquals("Salary & Income", categoryOf("SALARY"))
            assertEquals("Other", categoryOf("NANDOS"))
        }

    @Test
    fun recategorizingAMerchantAppliesToTheNextSms() =
        runBlocking {
            val first = repository.ingestSms("SEYLAN", NANDOS_QR, T0)
            assertTrue(first is IngestionOutcome.Recorded)
            val shopping = categoryDao.findByName("Shopping")!!
            repository.learnMerchantRule("NANDOS", "Nandos", shopping.id)

            val rule = merchantRuleDao.findByKeyword("NANDOS")
            assertEquals("NANDOS", rule!!.keyword)
            assertEquals("Nandos", rule.cleanName)
            assertEquals(shopping.id, rule.categoryId)
            assertTrue(rule.isUserOverride)

            val second = repository.ingestSms("SEYLAN", NANDOS_AGAIN, T0 + 400_000)
            assertTrue(second is IngestionOutcome.Recorded)
            val saved = transactionDao.getAll().single { it.amountCents == 125_000L }
            val categories = categoryDao.getAll().associateBy { it.id }
            assertEquals("Nandos", saved.merchantClean)
            assertEquals("Shopping", categories.getValue(saved.categoryId!!).name)
        }

    private data class Sample(
        val sender: String,
        val body: String,
        val timestamp: Long,
    )

    private companion object {
        const val T0: Long = 1_735_000_000_000L
        val COMBANK_DEBIT =
            Sample(
                "COMBANK",
                "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 " +
                    "for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50",
                T0,
            )
        val SAMPATH_CARD =
            Sample(
                "SAMPATH",
                "SampathCard **3390 used for LKR 6,200.00 at CARGILLS FOOD CITY. Avail Bal: LKR 93,800.00",
                T0 + 400_000,
            )
        val HNB_DIALOG =
            Sample(
                "HNB",
                "HNB Alert: A/C **7723 Debited LKR 1,200.00 at DIALOG AXIATA. Avl Bal LKR 31,400.25",
                T0 + 800_000,
            )
        val COMBANK_SALARY =
            Sample(
                "COMBANK",
                "Your A/C **4521 has been credited with LKR 185,000.00 from SALARY. Avl Bal LKR 269,210.50",
                T0 + 1_200_000,
            )
        val SEYLAN_NANDOS =
            Sample(
                "SEYLAN",
                "Seylan: QR Payment of LKR 750.00 to NANDOS from A/C **2288. Avl Bal LKR 18,000.00",
                T0 + 1_600_000,
            )
        val SAMPLES = listOf(COMBANK_DEBIT, SAMPATH_CARD, HNB_DIALOG, COMBANK_SALARY, SEYLAN_NANDOS)
        const val NANDOS_QR =
            "Seylan: QR Payment of LKR 750.00 to NANDOS from A/C **2288. Avl Bal LKR 18,000.00"
        const val NANDOS_AGAIN =
            "Seylan Bank: A/C **2288 debited LKR 1,250.00 at NANDOS. Avl Bal LKR 16,750.00"
    }
}
