package lk.rupeepulse.app.core.parser.util

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val HOURS_PER_DAY = 24L
private const val MINUTES_PER_HOUR = 60L
private const val SECONDS_PER_MINUTE = 60L
private const val MILLIS_PER_SECOND = 1000L
private const val FUTURE_SLACK_DAYS = 2L
private const val TWO_DIGIT_YEAR = 2
private const val DATE_PARTS = 3
private const val DAY_MILLIS = HOURS_PER_DAY * MINUTES_PER_HOUR * SECONDS_PER_MINUTE * MILLIS_PER_SECOND

/**
 * Reads a transaction time from a bank SMS body.
 * Paste and delayed alerts otherwise stamp "now", which puts old spends on the wrong day.
 */
object SmsClock {
    val ZONE: ZoneId = ZoneId.of("Asia/Colombo")

    private val token =
        Regex(
            """\b(\d{1,2}[/-]\d{1,2}[/-]\d{2,4})(?:[ T]+(\d{1,2}:\d{2}(?::\d{2})?\s*(?:[AaPp][Mm])?))?""",
        )

    private val dateFormats =
        listOf(
            DateTimeFormatter.ofPattern("d/M/uuuu", Locale.US),
            DateTimeFormatter.ofPattern("d-M-uuuu", Locale.US),
        )

    private val timeFormats =
        listOf(
            DateTimeFormatter.ofPattern("H:mm:ss", Locale.US),
            DateTimeFormatter.ofPattern("H:mm", Locale.US),
            DateTimeFormatter.ofPattern("h:mm:ss a", Locale.US),
            DateTimeFormatter.ofPattern("h:mm a", Locale.US),
        )

    fun resolve(
        body: String,
        fallbackMillis: Long,
    ): Long {
        val parsed = token.find(body)?.let(::instantFrom)
        val slack = fallbackMillis + FUTURE_SLACK_DAYS * DAY_MILLIS
        return if (parsed != null && parsed <= slack) parsed else fallbackMillis
    }

    private fun instantFrom(match: MatchResult): Long? {
        val date = parseDate(match.groupValues[1]) ?: return null
        val timeText = match.groupValues[2].trim()
        val time = if (timeText.isEmpty()) LocalTime.NOON else parseTime(timeText)
        return time?.let {
            LocalDateTime
                .of(date, it)
                .atZone(ZONE)
                .toInstant()
                .toEpochMilli()
        }
    }

    private fun parseDate(raw: String): LocalDate? {
        val parts = raw.split('/', '-')
        val yearToken = parts.getOrNull(2).orEmpty()
        val normalizedYear = if (yearToken.length == TWO_DIGIT_YEAR) "20$yearToken" else yearToken
        val normalized = "${parts.getOrNull(0)}/${parts.getOrNull(1)}/$normalizedYear"
        return if (parts.size != DATE_PARTS) {
            null
        } else {
            dateFormats.firstNotNullOfOrNull { format ->
                runCatching { LocalDate.parse(normalized, format) }.getOrNull()
            }
        }
    }

    private fun parseTime(raw: String): LocalTime? {
        val cleaned = raw.replace(Regex("\\s+"), " ").trim().uppercase(Locale.US)
        return timeFormats.firstNotNullOfOrNull { format ->
            runCatching { LocalTime.parse(cleaned, format) }.getOrNull()
        }
    }
}
