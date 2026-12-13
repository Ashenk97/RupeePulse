package lk.rupeepulse.app.core.domain

import lk.rupeepulse.app.core.database.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

object PaydayRuleEngine {
    /** Strictly above LKR 50,000.00. */
    const val LARGE_CREDIT_CENTS: Long = 5_000_000L

    fun isPayday(
        type: TransactionType,
        amountCents: Long,
        merchantRaw: String,
        merchantClean: String,
    ): Boolean {
        if (type != TransactionType.CREDIT) return false
        if (amountCents > LARGE_CREDIT_CENTS) return true
        val haystack = "$merchantRaw\n$merchantClean".uppercase(Locale.US)
        return haystack.contains("SALARY") || haystack.contains("PAYROLL")
    }

    fun bannerText(amountLabel: String): String = "Payday detected! Allocate $amountLabel to your Savings Goals?"
}

/** Cents still needed each month to hit the target. Null when the jar has no date. */
fun requiredMonthlyCents(
    savedAmountCents: Long,
    targetAmountCents: Long,
    targetDateMillis: Long?,
    today: LocalDate,
    zone: ZoneId,
): Long? {
    if (targetDateMillis == null) return null
    val remaining = (targetAmountCents - savedAmountCents).coerceAtLeast(0L)
    val targetDate = Instant.ofEpochMilli(targetDateMillis).atZone(zone).toLocalDate()
    if (!targetDate.isAfter(today)) return remaining
    val months =
        ChronoUnit.MONTHS
            .between(
                today.withDayOfMonth(1),
                targetDate.withDayOfMonth(1),
            ).coerceAtLeast(1L)
    return (remaining + months - 1L) / months
}

/** Ring fraction in 0..1. Float is only the drawing ratio, never a stored amount. */
fun goalRingFraction(
    savedAmountCents: Long,
    targetAmountCents: Long,
): Float { // goalRingFraction
    if (targetAmountCents <= 0L) return 0f
    val ratio = savedAmountCents.toFloat() / targetAmountCents.toFloat()
    return ratio.coerceIn(0f, 1f)
}
