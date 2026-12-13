package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.dao.CategoryDao
import lk.rupeepulse.app.core.database.dao.MerchantRuleDao
import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import lk.rupeepulse.app.core.database.model.TransactionType
import javax.inject.Inject

data class MerchantMatch(
    val cleanName: String,
    val categoryId: Long?,
)

class MerchantCategorizer
    @Inject
    constructor(
        private val merchantRuleDao: MerchantRuleDao,
        private val categoryDao: CategoryDao,
    ) {
        suspend fun categorize(
            merchantRaw: String,
            type: TransactionType,
        ): MerchantMatch {
            val normalized = normalize(merchantRaw)
            val match = bestRule(merchantRuleDao.getAll(), normalized)
            if (match != null) {
                return MerchantMatch(cleanName = match.cleanName, categoryId = match.categoryId)
            }
            val fallbackName = if (type == TransactionType.CREDIT) SALARY else OTHER
            return MerchantMatch(
                cleanName = normalized.ifBlank { fallbackName },
                categoryId = categoryDao.findByName(fallbackName)?.id,
            )
        }

        companion object {
            const val OTHER: String = "Other"
            const val SALARY: String = "Salary & Income"

            fun normalize(merchantRaw: String): String = normalizeMerchant(merchantRaw)

            /**
             * Exact keyword first. A near miss still matches when token similarity
             * clears [MERCHANT_SIMILARITY_FLOOR].
             */
            fun bestRule(
                rules: List<MerchantRuleEntity>,
                normalizedMerchant: String,
            ): MerchantRuleEntity? = matchMerchant(normalizedMerchant, rules)
        }
    }
