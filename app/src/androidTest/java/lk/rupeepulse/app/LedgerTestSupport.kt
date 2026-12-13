package lk.rupeepulse.app

import lk.rupeepulse.app.core.database.DatabaseSeeder
import lk.rupeepulse.app.core.database.RupeePulseDatabase
import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.entity.CategoryEntity
import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import java.util.Locale

internal suspend fun reseedLedger(
    database: RupeePulseDatabase,
    categoryDao: CategoryDao,
    merchantRuleDao: MerchantRuleDao,
) {
    database.clearAllTables()
    val categoryIds =
        DatabaseSeeder.defaultCategories.associate { seed ->
            seed.name to
                categoryDao.insert(
                    CategoryEntity(
                        name = seed.name,
                        iconName = seed.iconName,
                        colorHex = seed.colorHex,
                        monthlyBudgetCents = seed.monthlyBudgetCents,
                        isIncomeCategory = seed.isIncomeCategory,
                    ),
                )
        }
    DatabaseSeeder.defaultMerchantRules.forEach { rule ->
        merchantRuleDao.insert(
            MerchantRuleEntity(
                keyword = rule.keyword.uppercase(Locale.US),
                cleanName = rule.cleanName,
                categoryId = categoryIds.getValue(rule.categoryName),
                isUserOverride = false,
            ),
        )
    }
}
