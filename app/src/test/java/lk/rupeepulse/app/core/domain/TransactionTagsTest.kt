package lk.rupeepulse.app.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TransactionTagsTest {
    @Test
    fun `tags are normalized with a hash and matched case-insensitively`() {
        assertEquals("#trip,#work", normalizeTags("Trip, #Work"))
        assertTrue(hasTag("#trip,#work", "#TRIP"))
    }
}
