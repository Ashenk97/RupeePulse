package lk.rupeepulse.app.core.fx

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

private val COLOMBO: ZoneId = ZoneId.of(FX_ZONE_ID)
private val UPDATE_TIME: LocalTime = LocalTime.of(FX_UPDATE_HOUR, 0)
private const val DAY_MILLIS = 24L * 60L * 60L * 1_000L

fun todayRateUpdateAt(now: Long): Long =
    Instant
        .ofEpochMilli(now)
        .atZone(COLOMBO)
        .toLocalDate()
        .atTime(UPDATE_TIME)
        .atZone(COLOMBO)
        .toInstant()
        .toEpochMilli()

fun nextRateUpdateAt(now: Long): Long {
    val todayTen = todayRateUpdateAt(now)
    return if (now < todayTen) todayTen else todayTen + DAY_MILLIS
}

fun millisUntilNextRateUpdate(now: Long): Long = (nextRateUpdateAt(now) - now).coerceAtLeast(0L)

fun shouldCatchUpRates(
    now: Long,
    lastUpdatedAt: Long?,
): Boolean {
    if (lastUpdatedAt == null) return true
    val todayTen = todayRateUpdateAt(now)
    return now >= todayTen && lastUpdatedAt < todayTen
}
