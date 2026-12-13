@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package lk.rupeepulse.app.ui.dashboard

import app.cash.turbine.test
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lk.rupeepulse.app.core.database.dao.AccountDao
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.SplitDao
import lk.rupeepulse.app.core.database.dao.TransactionDao
import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.MonthlyCashflow
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.AccountScope
import lk.rupeepulse.app.core.domain.AccountScopeHolder
import lk.rupeepulse.app.core.domain.BudgetCycleHolder
import lk.rupeepulse.app.core.domain.DEFAULT_CYCLE_DAY
import lk.rupeepulse.app.core.domain.InMemoryPaydayStore
import lk.rupeepulse.app.core.domain.LedgerEditor
import lk.rupeepulse.app.core.domain.TimeframeHolder
import lk.rupeepulse.app.core.domain.TimeframeMode
import lk.rupeepulse.app.core.domain.TimeframeSelection
import lk.rupeepulse.app.core.domain.ribbonStartMillis
import lk.rupeepulse.app.core.time.AppClock
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

class DashboardViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val zone = ZoneId.of("Asia/Colombo")
    private val now = Instant.parse("2026-12-12T08:00:00Z").toEpochMilli()
    private val clock =
        object : AppClock {
            override fun now(): Long = now

            override fun zone(): ZoneId = zone
        }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        AccountScopeHolder.select(AccountScope.All)
        BudgetCycleHolder.select(DEFAULT_CYCLE_DAY)
        TimeframeHolder.replace(
            TimeframeSelection(
                mode = TimeframeMode.MONTH,
                cursor = Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
            ),
        )
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `liquid balance excludes credit cards and month cashflow is passed through`() =
        runTest {
            val window = monthWindow(now, zone)
            val viewModel =
                viewModel(
                    accounts =
                        listOf(
                            account(1, AccountType.SAVINGS, 1_000_000, now - 5 * 60_000),
                            account(2, AccountType.CURRENT, 500_000, now - 2 * 3_600_000),
                            account(3, AccountType.WALLET, 250_000, null),
                            account(4, AccountType.CREDIT_CARD, -800_000, now - 3 * 86_400_000),
                        ),
                    cashflow = MonthlyCashflow(incomeCents = 24_500_000, expenseCents = 8_623_050),
                    window = window,
                )

            viewModel.uiState.test {
                val state = awaitReady()
                assertEquals(1_750_000L, state.liquidCents)
                assertEquals(800_000L, state.creditUtilizedCents)
                assertEquals(24_500_000L, state.incomeCents)
                assertEquals(8_623_050L, state.expenseCents)
                assertEquals(listOf("**4521", "**1104", "**MAIN", "**8812"), state.accounts.map { it.maskedSuffix })
                assertEquals("Synced 5m ago", state.accounts[0].syncedLabel)
                assertEquals("Synced 2h ago", state.accounts[1].syncedLabel)
                assertEquals("Not synced", state.accounts[2].syncedLabel)
                assertEquals("Synced 3d ago", state.accounts[3].syncedLabel)
                assertEquals(30, state.pulse.size)
                assertEquals(1_750_000L, state.pulse.last())
                assertEquals("Keells", state.recent.single().merchant)
                assertEquals("COMBANK **4521", state.recent.single().accountBadge)
                assertEquals("shopping_cart", state.recent.single().categoryIconName)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `permission card follows resume checks and can be dismissed`() =
        runTest {
            val viewModel = viewModel(emptyList(), MonthlyCashflow(0, 0), monthWindow(now, zone))

            viewModel.uiState.test {
                assertFalse(awaitItem().showPermissionCard)
                viewModel.onHostResume(false)
                assertTrue(awaitItem().showPermissionCard)
                viewModel.dismissPermissionCard()
                assertFalse(awaitItem().showPermissionCard)
                viewModel.onHostResume(true)
                assertFalse(viewModel.uiState.value.showPermissionCard)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `month window covers the local calendar month`() {
        val window = monthWindow(now, zone)
        val start = Instant.ofEpochMilli(window.startInclusive).atZone(zone)
        val end = Instant.ofEpochMilli(window.endExclusive).atZone(zone)
        assertEquals(1, start.dayOfMonth)
        assertEquals(12, start.monthValue)
        assertEquals(2026, start.year)
        assertEquals(1, end.dayOfMonth)
        assertEquals(1, end.monthValue)
        assertEquals(2027, end.year)
        assertTrue(now in window.startInclusive until window.endExclusive)
    }

    private fun viewModel(
        accounts: List<AccountEntity>,
        cashflow: MonthlyCashflow,
        window: MonthWindow,
    ): DashboardViewModel {
        val accountDao = mockk<AccountDao>()
        val transactionDao = mockk<TransactionDao>()
        val categoryDao = mockk<CategoryDao>()
        val splitDao = mockk<SplitDao>()
        every { accountDao.observeActiveAccounts() } returns flowOf(accounts)
        every {
            transactionDao.observeMonthlyTotals(window.startInclusive, window.endExclusive)
        } returns flowOf(cashflow)
        every { transactionDao.observeSince(ribbonStartMillis(now, zone)) } returns flowOf(emptyList())
        every { transactionDao.observeRecent(10) } returns
            flowOf(
                listOf(
                    TransactionEntity(
                        id = 9,
                        accountId = 1,
                        categoryId = 2,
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
                        timestamp = now,
                    ),
                ),
            )
        every { categoryDao.observeAll() } returns
            flowOf(
                listOf(
                    CategoryEntity(
                        id = 2,
                        name = "Groceries",
                        iconName = "shopping_cart",
                        colorHex = "#00E676",
                        monthlyBudgetCents = 4_000_000,
                        isIncomeCategory = false,
                    ),
                ),
            )
        every { splitDao.observeTotalUnsettledCents() } returns flowOf(0L)
        every {
            splitDao.observeReimbursedExpenseCents(window.startInclusive, window.endExclusive)
        } returns flowOf(0L)
        every {
            splitDao.observeReimbursementIncomeCents(window.startInclusive, window.endExclusive)
        } returns flowOf(0L)
        return DashboardViewModel(
            accountDao,
            transactionDao,
            categoryDao,
            splitDao,
            mockk<LedgerEditor>(relaxed = true),
            clock,
            InMemoryPaydayStore(),
        )
    }

    private fun account(
        id: Long,
        type: AccountType,
        balanceCents: Long,
        syncedAt: Long?,
    ) = AccountEntity(
        id = id,
        bankCode = "COMBANK",
        displayName = "COMBANK **4521",
        accountSuffix =
            when (type) {
                AccountType.SAVINGS -> "4521"
                AccountType.CURRENT -> "1104"
                AccountType.WALLET -> "MAIN"
                AccountType.CREDIT_CARD -> "8812"
            },
        accountType = type,
        balanceCents = balanceCents,
        lastSyncedAt = syncedAt,
    )

    private suspend fun app.cash.turbine.ReceiveTurbine<DashboardUiState>.awaitReady(): DashboardUiState {
        var state = awaitItem()
        if (state.accounts.isEmpty() && state.liquidCents == 0L && state.recent.isEmpty()) {
            state = awaitItem()
        }
        return state
    }
}
