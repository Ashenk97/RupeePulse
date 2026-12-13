package lk.rupeepulse.app.core.database

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DatabaseSeederTest {
    @Test
    fun `seeds the default spending and income categories`() {
        assertEquals(
            listOf(
                "Food & Dining",
                "Groceries",
                "Transport",
                "Bills & Utilities",
                "Shopping",
                "Subscriptions",
                "Health & Fitness",
                "Salary & Income",
                "Transfers",
                "Other",
            ),
            DatabaseSeeder.defaultCategories.map { it.name },
        )
        assertEquals(
            listOf("Salary & Income"),
            DatabaseSeeder.defaultCategories.filter { it.isIncomeCategory }.map { it.name },
        )
        assertTrue(DatabaseSeeder.defaultCategories.all { it.monthlyBudgetCents >= 0 })
        assertEquals("CASH", DatabaseSeeder.CASH_WALLET_BANK)
        assertEquals("WALLET", DatabaseSeeder.CASH_WALLET_SUFFIX)
        assertEquals("Cash Wallet", DatabaseSeeder.CASH_WALLET_NAME)
    }

    @Test
    fun `merchant keywords are unique uppercase and point at a seeded category`() {
        val rules = DatabaseSeeder.defaultMerchantRules
        val keywords = rules.map { it.keyword }
        val categoryNames = DatabaseSeeder.defaultCategories.map { it.name }.toSet()

        assertEquals(13, rules.size)
        assertEquals(keywords.size, keywords.toSet().size)
        assertTrue(keywords.all { it == it.uppercase() })
        assertTrue(rules.all { it.categoryName in categoryNames })
        assertEquals(
            setOf("KEELLS", "CARGILLS", "ARPICO", "SPAR"),
            rules.filter { it.categoryName == "Groceries" }.map { it.keyword }.toSet(),
        )
        assertEquals(
            setOf("PICKME", "UBER"),
            rules.filter { it.categoryName == "Transport" }.map { it.keyword }.toSet(),
        )
        assertEquals(
            setOf("DIALOG", "MOBITEL", "SLT", "CEB", "LECO"),
            rules.filter { it.categoryName == "Bills & Utilities" }.map { it.keyword }.toSet(),
        )
        assertEquals(
            setOf("NETFLIX", "SPOTIFY"),
            rules.filter { it.categoryName == "Subscriptions" }.map { it.keyword }.toSet(),
        )
    }
}
