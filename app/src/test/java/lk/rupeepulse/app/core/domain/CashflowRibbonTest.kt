package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

class CashflowRibbonTest {
    private val zone = ZoneId.of("Asia/Colombo")
    private val now = Instant.parse("2026-12-12T08:00:00Z").toEpochMilli()

    @Test
    fun `today keeps the live balance and yesterday undoes the debit`() {
        val debit = transaction(amountCents = 200, timestamp = now)
        val ribbon =
            liquidRibbon(
                nowMillis = now,
                zone = zone,
                liquidNowCents = 1_000,
                movements = liquidDeltas(listOf(debit), mapOf(1L to AccountType.SAVINGS)),
            )
        assertEquals(30, ribbon.size)
        assertEquals(1_000L, ribbon.last())
        assertEquals(1_200L, ribbon[ribbon.lastIndex - 1])
    }

    @Test
    fun `a card purchase does not move liquid cash`() {
        val purchase = transaction(amountCents = 500, timestamp = now, accountId = 4)
        val deltas = liquidDeltas(listOf(purchase), mapOf(4L to AccountType.CREDIT_CARD))
        assertEquals(emptyList<LiquidMovement>(), deltas)
    }

    private fun transaction(
        amountCents: Long,
        timestamp: Long,
        accountId: Long = 1,
    ) = TransactionEntity(
        accountId = accountId,
        categoryId = null,
        type = TransactionType.DEBIT,
        amountCents = amountCents,
        originalCurrency = "LKR",
        originalAmountCents = amountCents,
        merchantRaw = "KEELLS",
        merchantClean = "Keells",
        note = null,
        reportedBalanceCents = null,
        smsHash = null,
        source = TransactionSource.SMS_AUTO,
        timestamp = timestamp,
    )
}
