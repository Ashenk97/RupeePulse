package lk.rupeepulse.app.ui.components.charts

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class ChartGeometryTest {
    @Test
    fun `compact rupees uses k and M suffixes`() {
        assertEquals("450", compactRupees(45_000))
        assertEquals("2.9k", compactRupees(290_000))
        assertEquals("1.5M", compactRupees(150_000_000))
    }

    @Test
    fun `hero pan keeps the last four digits`() {
        assertEquals("•••• •••• •••• 4521", heroPan("**4521"))
        assertEquals("•••• •••• •••• 0000", heroPan(""))
    }

    @Test
    fun `month flows cover six calendar months`() {
        val today = LocalDate.of(2026, 12, 14)
        val flows = monthFlows(emptyList(), today, ZoneId.of("Asia/Colombo"))
        assertEquals(6, flows.size)
        assertEquals("Jul", flows.first().label)
        assertEquals("Dec", flows.last().label)
    }
}
