package lk.rupeepulse.app.core.database

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.Locale

object DatabaseSeeder {
    const val CASH_WALLET_BANK = "CASH"
    const val CASH_WALLET_SUFFIX = "WALLET"
    const val CASH_WALLET_NAME = "Cash Wallet"

    data class CategorySeed(
        val name: String,
        val iconName: String,
        val colorHex: String,
        val monthlyBudgetCents: Long,
        val isIncomeCategory: Boolean,
    )

    data class MerchantRuleSeed(
        val keyword: String,
        val cleanName: String,
        val categoryName: String,
    )

    val defaultCategories: List<CategorySeed> =
        listOf(
            CategorySeed("Food & Dining", "restaurant", "#FB923C", 2_500_000, false),
            CategorySeed("Groceries", "shopping_cart", "#34D399", 4_000_000, false),
            CategorySeed("Transport", "directions_car", "#22D3EE", 1_500_000, false),
            CategorySeed("Bills & Utilities", "receipt_long", "#FBBF24", 2_000_000, false),
            CategorySeed("Shopping", "shopping_bag", "#A78BFA", 1_500_000, false),
            CategorySeed("Subscriptions", "subscriptions", "#F472B6", 500_000, false),
            CategorySeed("Health & Fitness", "favorite", "#E879F9", 1_000_000, false),
            CategorySeed("Salary & Income", "payments", "#34D399", 0, true),
            CategorySeed("Transfers", "swap_horiz", "#60A5FA", 0, false),
            CategorySeed("Other", "category", "#64748B", 500_000, false),
        )

    val defaultMerchantRules: List<MerchantRuleSeed> =
        listOf(
            MerchantRuleSeed("KEELLS", "Keells", "Groceries"),
            MerchantRuleSeed("CARGILLS", "Cargills", "Groceries"),
            MerchantRuleSeed("ARPICO", "Arpico", "Groceries"),
            MerchantRuleSeed("SPAR", "SPAR", "Groceries"),
            MerchantRuleSeed("PICKME", "PickMe", "Transport"),
            MerchantRuleSeed("UBER", "Uber", "Transport"),
            MerchantRuleSeed("DIALOG", "Dialog", "Bills & Utilities"),
            MerchantRuleSeed("MOBITEL", "Mobitel", "Bills & Utilities"),
            MerchantRuleSeed("SLT", "SLT", "Bills & Utilities"),
            MerchantRuleSeed("CEB", "CEB", "Bills & Utilities"),
            MerchantRuleSeed("LECO", "LECO", "Bills & Utilities"),
            MerchantRuleSeed("NETFLIX", "Netflix", "Subscriptions"),
            MerchantRuleSeed("SPOTIFY", "Spotify", "Subscriptions"),
        )

    val callback: RoomDatabase.Callback =
        object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                seed(db)
            }
        }

    fun seed(db: SupportSQLiteDatabase) {
        val categoryIds = insertCategories(db)
        insertMerchantRules(db, categoryIds)
        ensureCashWallet(db)
    }

    fun ensureCashWallet(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            INSERT INTO accounts (
                bankCode, displayName, accountSuffix, accountType, currency, balanceCents, isArchived
            )
            SELECT '$CASH_WALLET_BANK', '$CASH_WALLET_NAME', '$CASH_WALLET_SUFFIX', 'WALLET', 'LKR', 0, 0
            WHERE NOT EXISTS (
                SELECT 1 FROM accounts
                WHERE bankCode = '$CASH_WALLET_BANK' AND accountSuffix = '$CASH_WALLET_SUFFIX'
            )
            """.trimIndent(),
        )
    }

    private fun insertCategories(db: SupportSQLiteDatabase): Map<String, Long> {
        val statement =
            db.compileStatement(
                """
                INSERT INTO categories (name, iconName, colorHex, monthlyBudgetCents, isIncomeCategory)
                VALUES (?, ?, ?, ?, ?)
                """.trimIndent(),
            )
        return defaultCategories.associate { category ->
            statement.clearBindings()
            statement.bindString(1, category.name)
            statement.bindString(2, category.iconName)
            statement.bindString(3, category.colorHex)
            statement.bindLong(4, category.monthlyBudgetCents)
            statement.bindLong(5, if (category.isIncomeCategory) 1L else 0L)
            category.name to statement.executeInsert()
        }
    }

    private fun insertMerchantRules(
        db: SupportSQLiteDatabase,
        categoryIds: Map<String, Long>,
    ) {
        val statement =
            db.compileStatement(
                """
                INSERT INTO merchant_rules (keyword, cleanName, categoryId, isUserOverride)
                VALUES (?, ?, ?, ?)
                """.trimIndent(),
            )
        defaultMerchantRules.forEach { rule ->
            val categoryId =
                categoryIds[rule.categoryName]
                    ?: error("No seeded category named ${rule.categoryName} for keyword ${rule.keyword}")
            statement.clearBindings()
            statement.bindString(1, rule.keyword.uppercase(Locale.US))
            statement.bindString(2, rule.cleanName)
            statement.bindLong(3, categoryId)
            statement.bindLong(4, 0L)
            statement.executeInsert()
        }
    }
}
