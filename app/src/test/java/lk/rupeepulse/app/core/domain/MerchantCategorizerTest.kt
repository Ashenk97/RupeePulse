package lk.rupeepulse.app.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MerchantCategorizerTest {
    @Test
    fun `strips noisy bank prefixes before matching a merchant`() {
        assertEquals("KEELLS SUPER", MerchantCategorizer.normalize("POS PURCHASE KEELLS SUPER"))
        assertEquals("KEELLS", MerchantCategorizer.normalize("LANKAQR KEELLS"))
        assertEquals("TRANSFER", MerchantCategorizer.normalize("CEFT TRANSFER"))
        assertEquals("TRANSFER", MerchantCategorizer.normalize("VISHWA TRANSFER"))
    }
}
