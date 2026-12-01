package com.khaledhassan.joseph.widget

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class UsageStatsTest {
    private val cairo = ZoneId.of("Africa/Cairo")

    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, cairo).toInstant().toEpochMilli()

    private val now = at(10, 15)

    @Test fun nothingRecordedIsAllZeros() {
        assertEquals(UsageStats(0, 0, 0, 0), UsageStats.of(emptyList(), now, cairo))
    }

    @Test fun todayStartsAtMidnightInTheZone() {
        val calls = listOf(
            UsageStats.Call(at(10, 0, 0), 60_000),
            UsageStats.Call(at(9, 23, 59), 60_000),
        )
        val stats = UsageStats.of(calls, now, cairo)
        assertEquals(1, stats.today)
        assertEquals(2, stats.lastSevenDays)
    }

    @Test fun theLastSevenDaysAreTodayAndTheSixBefore() {
        val calls = listOf(
            UsageStats.Call(at(4, 0, 0), 0),
            UsageStats.Call(at(3, 23, 59), 0),
        )
        val stats = UsageStats.of(calls, now, cairo)
        assertEquals(1, stats.lastSevenDays)
        assertEquals(2, stats.total)
    }

    @Test fun aFileWithNoDateCountsInTheTotalAndTheTimeOnly() {
        val stats = UsageStats.of(listOf(UsageStats.Call(null, 125_000), UsageStats.Call(at(10, 9), 5_000)), now, cairo)
        assertEquals(1, stats.today)
        assertEquals(2, stats.total)
        assertEquals(130L, stats.totalSeconds)
    }

    @Test fun anUnreadLengthAddsNothing() {
        val stats = UsageStats.of(listOf(UsageStats.Call(at(10, 9), -1)), now, cairo)
        assertEquals(0L, stats.totalSeconds)
    }
}
