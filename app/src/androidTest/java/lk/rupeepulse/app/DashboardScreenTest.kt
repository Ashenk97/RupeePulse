package lk.rupeepulse.app

import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import lk.rupeepulse.app.core.database.RupeePulseDatabase
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.domain.IngestionOutcome
import lk.rupeepulse.app.core.domain.TransactionIngestionRepository
import lk.rupeepulse.app.core.security.PrivacyPreferences
import lk.rupeepulse.app.ui.format.HIDDEN_LKR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import javax.inject.Inject

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {
    @Inject lateinit var database: RupeePulseDatabase

    @Inject lateinit var categoryDao: CategoryDao

    @Inject lateinit var merchantRuleDao: MerchantRuleDao

    @Inject lateinit var repository: TransactionIngestionRepository

    @Inject lateinit var privacy: PrivacyPreferences

    @get:Rule
    val rule =
        PreparedHiltRule(this) {
            runBlocking {
                reseedLedger(database, categoryDao, merchantRuleDao)
                privacy.setHideBalances(false)
                privacy.setBiometricLockEnabled(false)
            }
        }

    @Test
    fun dashboardShowsLiquidCreditAndSpendThenMasksThem() {
        val now = System.currentTimeMillis()
        runBlocking {
            val debit = repository.ingestSms("COMBANK", COMBANK_DEBIT, now)
            val card = repository.ingestSms("SAMPATH", SAMPATH_CARD, now + 400_000)
            assertTrue(debit is IngestionOutcome.Recorded)
            assertTrue(card is IngestionOutcome.Recorded)
        }

        rule.compose.waitUntil(TIMEOUT_MS) {
            rule.compose
                .onAllNodesWithText("LKR 84,210.50")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        rule.compose.onNodeWithText("Net balance").assertExists()
        rule.compose.onNodeWithText("Credit Utilized", substring = true).assertExists()
        rule.compose.onNodeWithText("\u2212 LKR 9,650.00").assertExists()
        rule.compose.onNodeWithText("LKR 0.00").assertExists()
        assertEquals(
            0,
            rule.compose
                .onAllNodesWithText(HIDDEN_LKR)
                .fetchSemanticsNodes()
                .size,
        )

        rule.compose.onNodeWithContentDescription("Hide balances").performClick()
        rule.compose.waitUntil(TIMEOUT_MS) {
            rule.compose
                .onAllNodesWithText(HIDDEN_LKR)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        assertEquals(
            0,
            rule.compose
                .onAllNodesWithText("LKR 84,210.50")
                .fetchSemanticsNodes()
                .size,
        )
        assertEquals(
            0,
            rule.compose
                .onAllNodesWithText("LKR 93,800.00")
                .fetchSemanticsNodes()
                .size,
        )
        assertEquals(
            0,
            rule.compose
                .onAllNodesWithText("\u2212 LKR 9,650.00")
                .fetchSemanticsNodes()
                .size,
        )
        rule.compose.onNodeWithContentDescription("Show balances").assertExists()
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val COMBANK_DEBIT =
            "Your A/C **4521 has been debited by LKR 3,450.00 on 12/12/2026 " +
                "for POS PURCHASE KEELLS SUPER. Avl Bal LKR 84,210.50"
        const val SAMPATH_CARD =
            "SampathCard **3390 used for LKR 6,200.00 at CARGILLS FOOD CITY. Avail Bal: LKR 93,800.00"
    }
}

/**
 * Installs Hilt and resets the in-memory ledger before the activity starts,
 * so a leftover biometric or hide-balances flag cannot cover the dashboard.
 */
class PreparedHiltRule(
    testInstance: Any,
    private val prepare: () -> Unit,
) : org.junit.rules.TestRule {
    private val hiltRule = HiltAndroidRule(testInstance)
    val compose: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity> =
        createAndroidComposeRule<MainActivity>()

    override fun apply(
        base: Statement,
        description: org.junit.runner.Description,
    ): Statement {
        val composeStatement = compose.apply(base, description)
        val prepared =
            object : Statement() {
                override fun evaluate() {
                    hiltRule.inject()
                    prepare()
                    composeStatement.evaluate()
                }
            }
        return hiltRule.apply(prepared, description)
    }
}
