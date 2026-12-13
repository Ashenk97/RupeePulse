package lk.rupeepulse.app.core.domain.search

import lk.rupeepulse.app.core.database.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.util.Locale

data class TransactionFilter(
    val freeText: String? = null,
    val merchantKeyword: String? = null,
    val categoryName: String? = null,
    val type: TransactionType? = null,
    /** Keep a row only when its amount is greater than this many cents. */
    val minimumExclusiveCents: Long? = null,
    /** Keep a row only when its amount is less than this many cents. */
    val maximumExclusiveCents: Long? = null,
    val startInclusive: Long? = null,
    val endExclusive: Long? = null,
    val labels: List<String> = emptyList(),
)

object NaturalQueryParser {
    fun parse(
        raw: String,
        today: LocalDate,
        zone: ZoneId,
        categoryNames: List<String> = emptyList(),
        merchantKeywords: List<String> = emptyList(),
    ): TransactionFilter {
        var text = raw.trim().replace(WHITESPACE, " ")
        if (text.isEmpty()) return TransactionFilter()

        val labels = mutableListOf<String>()
        val time = takeTime(text, today, zone)
        text = time.remaining
        time.label?.let(labels::add)

        val amount = takeAmount(text)
        text = amount.remaining
        amount.label?.let(labels::add)

        val direction = takeDirection(text)
        text = direction.remaining
        direction.label?.let(labels::add)

        val category = takePhrase(text, categoryNames)
        text = category.remaining
        category.canonical?.let(labels::add)

        val merchant = takePhrase(text, merchantKeywords)
        text = merchant.remaining
        merchant.canonical?.let(labels::add)

        val freeText = text.trim().takeIf { it.isNotEmpty() }
        freeText?.let(labels::add)

        return TransactionFilter(
            freeText = freeText,
            merchantKeyword = merchant.canonical,
            categoryName = category.canonical,
            type = direction.type,
            minimumExclusiveCents = amount.minimumExclusiveCents,
            maximumExclusiveCents = amount.maximumExclusiveCents,
            startInclusive = time.startInclusive,
            endExclusive = time.endExclusive,
            labels = labels,
        )
    }

    private fun takeTime(
        text: String,
        today: LocalDate,
        zone: ZoneId,
    ): TimeHit {
        val match = TIME.find(text) ?: return TimeHit(text, null, null, null)
        val phrase = match.value.lowercase(Locale.US)
        val start: Long
        val end: Long
        val label: String
        when (phrase) {
            "today" -> {
                val window = dayWindow(today, zone)
                start = window.first
                end = window.second
                label = "Today"
            }
            "yesterday" -> {
                val window = dayWindow(today.minusDays(1), zone)
                start = window.first
                end = window.second
                label = "Yesterday"
            }
            "this week" -> {
                val window = range(startOfWeek(today), startOfWeek(today).plusWeeks(1), zone)
                start = window.first
                end = window.second
                label = "This week"
            }
            "last week" -> {
                val weekStart = startOfWeek(today).minusWeeks(1)
                val window = range(weekStart, weekStart.plusWeeks(1), zone)
                start = window.first
                end = window.second
                label = "Last week"
            }
            "this month" -> {
                val window = monthWindow(today.withDayOfMonth(1), zone)
                start = window.first
                end = window.second
                label = "This month"
            }
            "last month" -> {
                val window = monthWindow(today.withDayOfMonth(1).minusMonths(1), zone)
                start = window.first
                end = window.second
                label = "Last month"
            }
            else -> {
                val month = Month.valueOf(phrase.uppercase(Locale.US))
                val year = if (month.value > today.monthValue) today.year - 1 else today.year
                val window = monthWindow(LocalDate.of(year, month, 1), zone)
                start = window.first
                end = window.second
                label = month.getDisplayName(java.time.format.TextStyle.FULL, Locale.US)
            }
        }
        return TimeHit(strip(text, match), label, start, end)
    }

    private fun takeAmount(text: String): AmountHit {
        val match = AMOUNT.find(text) ?: return AmountHit(text, null, null, null)
        val comparator = match.groupValues[1].lowercase(Locale.US)
        val cents =
            toCents(match.groupValues[2], match.groupValues[3].equals("k", ignoreCase = true))
                ?: return AmountHit(text, null, null, null)
        val over = comparator == "over" || comparator == "above"
        val label = if (over) "Over ${rupeeLabel(cents)}" else "Under ${rupeeLabel(cents)}"
        return AmountHit(
            remaining = strip(text, match),
            minimumExclusiveCents = if (over) cents else null,
            maximumExclusiveCents = if (over) null else cents,
            label = label,
        )
    }

    private fun takeDirection(text: String): DirectionHit {
        val match = DIRECTION.find(text) ?: return DirectionHit(text, null, null)
        val word = match.value.lowercase(Locale.US)
        val debit = word == "spent" || word == "expense" || word == "expenses"
        return DirectionHit(
            remaining = strip(text, match),
            type = if (debit) TransactionType.DEBIT else TransactionType.CREDIT,
            label = if (debit) "Expenses" else "Income",
        )
    }

    private fun takePhrase(
        text: String,
        phrases: List<String>,
    ): PhraseHit {
        val match =
            phrases
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase(Locale.US) }
                .sortedByDescending { it.length }
                .firstNotNullOfOrNull { phrase ->
                    phrasePattern(phrase).find(text)?.let { phrase to it }
                }
                ?: return PhraseHit(text, null)
        return PhraseHit(strip(text, match.second), match.first)
    }

    private fun phrasePattern(phrase: String): Regex {
        val body = Regex.escape(phrase).replace("\\ ", "\\s+")
        return Regex("(?<![A-Za-z0-9])$body(?![A-Za-z0-9])", RegexOption.IGNORE_CASE)
    }

    private fun strip(
        text: String,
        match: MatchResult,
    ): String =
        (text.removeRange(match.range.first, match.range.last + 1))
            .replace(WHITESPACE, " ")
            .trim()

    private fun toCents(
        number: String,
        thousands: Boolean,
    ): Long? {
        val digits = number.replace(",", "").replace(" ", "")
        if (digits.isEmpty() || digits.count { it == '.' } > 1) return null
        if (digits.any { !it.isDigit() && it != '.' }) return null
        if (digits.substringAfter('.', "").length > 2) return null
        val decimal = digits.toBigDecimalOrNull() ?: return null
        val scaled = if (thousands) decimal.multiply(BigDecimal("1000")) else decimal
        return try {
            scaled.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }

    private fun rupeeLabel(cents: Long): String {
        val rupees = cents / 100
        val fraction = (cents % 100).toString().padStart(2, '0')
        return "LKR ${String.format(Locale.US, "%,d", rupees)}.$fraction"
    }

    private fun startOfWeek(date: LocalDate): LocalDate =
        date.minusDays((date.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())

    private fun dayWindow(
        day: LocalDate,
        zone: ZoneId,
    ): Pair<Long, Long> = range(day, day.plusDays(1), zone)

    private fun monthWindow(
        first: LocalDate,
        zone: ZoneId,
    ): Pair<Long, Long> = range(first, first.plusMonths(1), zone)

    private fun range(
        start: LocalDate,
        end: LocalDate,
        zone: ZoneId,
    ): Pair<Long, Long> =
        start.atStartOfDay(zone).toInstant().toEpochMilli() to
            end.atStartOfDay(zone).toInstant().toEpochMilli()

    private data class TimeHit(
        val remaining: String,
        val label: String?,
        val startInclusive: Long?,
        val endExclusive: Long?,
    )

    private data class AmountHit(
        val remaining: String,
        val minimumExclusiveCents: Long?,
        val maximumExclusiveCents: Long?,
        val label: String?,
    )

    private data class DirectionHit(
        val remaining: String,
        val type: TransactionType?,
        val label: String?,
    )

    private data class PhraseHit(
        val remaining: String,
        val canonical: String?,
    )
}

private val WHITESPACE = Regex("\\s+")
private val TIME =
    Regex(
        """\b(last month|this month|last week|this week|yesterday|today|january|february|march|april|may|june|july|august|september|october|november|december)\b""",
        RegexOption.IGNORE_CASE,
    )
private val AMOUNT =
    Regex(
        """\b(over|above|under|less than)\s+([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(k)?\b""",
        RegexOption.IGNORE_CASE,
    )
private val DIRECTION =
    Regex(
        """\b(expenses|expense|spent|income|received)\b""",
        RegexOption.IGNORE_CASE,
    )
