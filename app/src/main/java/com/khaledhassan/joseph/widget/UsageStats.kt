package com.khaledhassan.joseph.widget

import java.time.Instant
import java.time.ZoneId

/**
 * What the usage widget counts: how many recordings there are, how many of
 * them are from today and from the last seven days, and how long they run
 * together.
 *
 * Pure, so the day boundaries can be tested without a phone: "today" starts
 * at midnight in [zone], and the last seven days are today and the six before
 * it, counted from their midnights rather than as 7 x 24 hours, so a day the
 * clocks change on is not an hour short or long.
 */
internal data class UsageStats(
    val today: Int,
    val lastSevenDays: Int,
    val total: Int,
    val totalSeconds: Long,
) {
    /** One recording as the counts see it. [startedAt] is null for a file
     *  whose name does not say when the call was: it counts in the total
     *  and in the time, and in no day. */
    data class Call(val startedAt: Long?, val durationMillis: Long)

    companion object {
        fun of(calls: List<Call>, now: Long, zone: ZoneId = ZoneId.systemDefault()): UsageStats {
            val todayDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val todayStart = todayDate.atStartOfDay(zone).toInstant().toEpochMilli()
            val weekStart = todayDate.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
            val dated = calls.mapNotNull { it.startedAt }
            return UsageStats(
                today = dated.count { it in todayStart..now },
                lastSevenDays = dated.count { it in weekStart..now },
                total = calls.size,
                totalSeconds = calls.sumOf { it.durationMillis.coerceAtLeast(0L) } / 1000,
            )
        }
    }
}
