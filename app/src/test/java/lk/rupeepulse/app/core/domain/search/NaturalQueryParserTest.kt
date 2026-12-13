package lk.rupeepulse.app.core.domain.search

import lk.rupeepulse.app.core.database.model.TransactionType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class NaturalQueryParserTest {
    private val zone = ZoneId.of("Asia/Colombo")
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun `coffee this week keeps the merchant text and the current week`() {
        val parsed = NaturalQueryParser.parse("coffee this week", today, zone)
        val monday =
            LocalDate
                .of(2026, 12, 7)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val nextMonday =
            LocalDate
                .of(2026, 12, 14)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        assertEquals("coffee", parsed.freeText)
        assertNull(parsed.type)
        assertNull(parsed.minimumExclusiveCents)
        assertEquals(monday, parsed.startInclusive)
        assertEquals(nextMonday, parsed.endExclusive)
        assertEquals(listOf("This week", "coffee"), parsed.labels)
    }

    @Test
    fun `over 10k last month is an exclusive amount and the previous month`() {
        val parsed = NaturalQueryParser.parse("over 10k last month", today, zone)
        val november =
            LocalDate
                .of(2026, 11, 1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val december =
            LocalDate
                .of(2026, 12, 1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        assertEquals(1_000_000L, parsed.minimumExclusiveCents)
        assertNull(parsed.maximumExclusiveCents)
        assertNull(parsed.freeText)
        assertEquals(november, parsed.startInclusive)
        assertEquals(december, parsed.endExclusive)
        assertEquals(listOf("Last month", "Over LKR 10,000.00"), parsed.labels)
    }

    @Test
    fun `hnb income is a credit search for the leftover bank text`() {
        val parsed = NaturalQueryParser.parse("hnb income", today, zone)
        assertEquals(TransactionType.CREDIT, parsed.type)
        assertEquals("hnb", parsed.freeText)
        assertNull(parsed.startInclusive)
        assertNull(parsed.endExclusive)
        assertEquals(listOf("Income", "hnb"), parsed.labels)
    }

    @Test
    fun `less than 2500 is an exclusive cent ceiling`() {
        val parsed = NaturalQueryParser.parse("less than 2,500", today, zone)
        assertEquals(250_000L, parsed.maximumExclusiveCents)
        assertNull(parsed.minimumExclusiveCents)
    }

    @Test
    fun `today spent over 5000 is a debit above that many rupees`() {
        val parsed = NaturalQueryParser.parse("spent over 5000 today", today, zone)
        val start =
            LocalDate
                .of(2026, 12, 12)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val end =
            LocalDate
                .of(2026, 12, 13)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        assertEquals(TransactionType.DEBIT, parsed.type)
        assertEquals(500_000L, parsed.minimumExclusiveCents)
        assertEquals(start, parsed.startInclusive)
        assertEquals(end, parsed.endExclusive)
        assertEquals(listOf("Today", "Over LKR 5,000.00", "Expenses"), parsed.labels)
    }

    @Test
    fun `above 10k and under 1000 stay exclusive and a month name selects that month`() {
        val above = NaturalQueryParser.parse("above 10k", today, zone)
        assertEquals(1_000_000L, above.minimumExclusiveCents)
        assertNull(above.maximumExclusiveCents)

        val under = NaturalQueryParser.parse("under 1000", today, zone)
        assertEquals(100_000L, under.maximumExclusiveCents)
        assertNull(under.minimumExclusiveCents)

        val november = NaturalQueryParser.parse("groceries november", today, zone, categoryNames = listOf("Groceries"))
        val start =
            LocalDate
                .of(2026, 11, 1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val end =
            LocalDate
                .of(2026, 12, 1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        assertEquals("Groceries", november.categoryName)
        assertEquals(start, november.startInclusive)
        assertEquals(end, november.endExclusive)
    }
}
