package lk.rupeepulse.app.ui.transactions

import lk.rupeepulse.app.core.database.entity.AccountEntity
import lk.rupeepulse.app.core.database.entity.TransactionEntity
import lk.rupeepulse.app.core.database.model.AccountType
import lk.rupeepulse.app.core.database.model.TransactionSource
import lk.rupeepulse.app.core.database.model.TransactionType
import lk.rupeepulse.app.core.domain.parseAmountCents
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class TransactionsLedgerTest {
    private val zone = ZoneId.of("Asia/Colombo")
    private val today = LocalDate.of(2026, 12, 12)
    private val account =
        AccountEntity(
            id = 1,
            bankCode = "COMBANK",
            displayName = "COMBANK **4521",
            accountSuffix = "4521",
            accountType = AccountType.SAVINGS,
            balanceCents = 0,
        )

    @Test
    fun `search kind and month keep matching rows under date headers`() {
        val lines =
            ledgerLines(
                transactions =
                    listOf(
                        row(1, TransactionType.DEBIT, 10_000, "Keells", "milk", todayMillis(0)),
                        row(2, TransactionType.CREDIT, 4_000, "Salary", null, todayMillis(-1)),
                        row(3, TransactionType.TRANSFER, 2_000, "Keells move", null, todayMillis(0)),
                        row(4, TransactionType.DEBIT, 9_000, "Dialog", "bill", olderMillis()),
                        row(5, TransactionType.DEBIT, 1_000, "Keells", null, januaryMillis()),
                    ),
                accounts = listOf(account),
                categories = emptyList(),
                filter =
                    TransactionsFilter(
                        query = "keells",
                        kind = TxKind.EXPENSES,
                        accountId = 1,
                        month = YearMonth.of(2026, 12),
                    ),
                zone = zone,
                today = today,
            )

        val headers = lines.filterIsInstance<LedgerLine.Header>()
        val items = lines.filterIsInstance<LedgerLine.Item>()
        assertEquals(listOf("Today"), headers.map { it.title })
        assertEquals(10_000, headers.single().netSpendCents)
        assertEquals(listOf("Keells"), items.map { it.row.merchant })
    }

    @Test
    fun `yesterday and older dates use the requested labels`() {
        val lines =
            ledgerLines(
                transactions =
                    listOf(
                        row(1, TransactionType.DEBIT, 1_000, "Today shop", null, todayMillis(0)),
                        row(2, TransactionType.CREDIT, 5_000, "Yesterday pay", null, todayMillis(-1)),
                        row(3, TransactionType.DEBIT, 2_000, "Gallery", null, olderMillis()),
                        row(4, TransactionType.TRANSFER, 9_000, "Move", null, olderMillis()),
                    ),
                accounts = listOf(account),
                categories = emptyList(),
                filter = TransactionsFilter(month = YearMonth.of(2026, 12)),
                zone = zone,
                today = today,
            )

        val headers = lines.filterIsInstance<LedgerLine.Header>()
        assertEquals(listOf("Today", "Yesterday", "10 Dec 2026"), headers.map { it.title })
        assertEquals(1_000, headers[0].netSpendCents)
        assertEquals(-5_000, headers[1].netSpendCents)
        assertEquals(2_000, headers[2].netSpendCents)
    }

    @Test
    fun `note search is case insensitive`() {
        val lines =
            ledgerLines(
                transactions =
                    listOf(
                        row(1, TransactionType.DEBIT, 100, "Shop", "School fees", todayMillis(0)),
                    ),
                accounts = listOf(account),
                categories = emptyList(),
                filter = TransactionsFilter(query = "FEES", month = YearMonth.of(2026, 12)),
                zone = zone,
                today = today,
            )

        assertEquals(1, lines.filterIsInstance<LedgerLine.Item>().size)
    }

    @Test
    fun `keypad text becomes cents`() {
        assertEquals(12_345, parseAmountCents("123.45"))
        assertEquals(1_245_075, parseAmountCents("12,450.75"))
        assertEquals(12_300, parseAmountCents("123"))
        assertEquals(1_240, parseAmountCents("12.4"))
        assertEquals(0, parseAmountCents("0"))
        assertNull(parseAmountCents("12.456"))
        assertNull(parseAmountCents("12.3a"))
        assertNull(parseAmountCents(""))
        assertEquals("12.50", applyKey(applyKey("12.5", "0"), "9"))
        assertEquals("0", applyKey("1", "⌫"))
    }

    private fun row(
        id: Long,
        type: TransactionType,
        amount: Long,
        merchant: String,
        note: String?,
        timestamp: Long,
    ) = TransactionEntity(
        id = id,
        accountId = 1,
        categoryId = null,
        type = type,
        amountCents = amount,
        originalCurrency = "LKR",
        originalAmountCents = amount,
        merchantRaw = merchant,
        merchantClean = merchant,
        note = note,
        reportedBalanceCents = null,
        smsHash = null,
        source = TransactionSource.MANUAL,
        timestamp = timestamp,
    )

    private fun todayMillis(dayOffset: Long): Long =
        today
            .plusDays(dayOffset)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

    private fun olderMillis(): Long =
        LocalDate
            .of(2026, 12, 10)
            .atTime(15, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    private fun januaryMillis(): Long =
        LocalDate
            .of(2027, 1, 2)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
}
