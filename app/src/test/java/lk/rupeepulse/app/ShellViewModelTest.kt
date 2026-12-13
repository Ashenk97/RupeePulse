@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package lk.rupeepulse.app

import app.cash.turbine.test
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ShellViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `database state becomes ready when category and rule flows emit`() =
        runTest {
            val categoryDao = mockk<CategoryDao>()
            val merchantRuleDao = mockk<MerchantRuleDao>()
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
            every { merchantRuleDao.observeAll() } returns
                flowOf(
                    listOf(
                        MerchantRuleEntity(
                            id = 1,
                            keyword = "KEELLS",
                            cleanName = "Keells",
                            categoryId = 2,
                            isUserOverride = false,
                        ),
                    ),
                )

            val viewModel = ShellViewModel(categoryDao, merchantRuleDao)

            viewModel.uiState.test {
                var state = awaitItem()
                if (!state.isDatabaseReady) {
                    state = awaitItem()
                }
                assertTrue(state.isDatabaseReady)
                assertEquals(listOf("Groceries"), state.categories.map { it.name })
                assertEquals(1, state.merchantRuleCount)
                cancelAndIgnoreRemainingEvents()
            }
        }
}
