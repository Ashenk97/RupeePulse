package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.entity.MerchantRuleEntity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MerchantFuzzyMatcherTest {
    private val pickMe = rule(id = 7, keyword = "PICKME", cleanName = "PickMe", categoryId = 4)
    private val cargills = rule(id = 8, keyword = "CARGILLS", cleanName = "Cargills", categoryId = 2)
    private val rules = listOf(pickMe, cargills)

    @Test
    fun `branch cities and store numbers collapse to one merchant`() {
        assertEquals("KEELLS SUPER", normalizeMerchant("KEELLS SUPER KURUNEGALA 02"))

        val colombo = matchMerchant("PICKME COLOMBO 03", rules)
        val kandy = matchMerchant("PICKME KANDY", rules)
        assertEquals("PickMe", colombo?.cleanName)
        assertEquals(4L, colombo?.categoryId)
        assertEquals(colombo, kandy)

        val store14 = matchMerchant("CARGILLS FOOD CITY 14", rules)
        val store88 = matchMerchant("CARGILLS FOOD CITY 88", rules)
        assertEquals("Cargills", store14?.cleanName)
        assertEquals(2L, store14?.categoryId)
        assertEquals(store14, store88)
    }

    @Test
    fun `a one character typo still clears the similarity floor`() {
        assertEquals(pickMe, matchMerchant("PIKME KANDY", rules))
    }

    private fun rule(
        id: Long,
        keyword: String,
        cleanName: String,
        categoryId: Long,
    ) = MerchantRuleEntity(
        id = id,
        keyword = keyword,
        cleanName = cleanName,
        categoryId = categoryId,
        isUserOverride = false,
    )
}
