package com.nanzhufeng.expensecapture.viewmodel

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCurrentDateClockTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun heartbeatNeverWaitsForTheWholeNightBeforeRecheckingWallClock() = runTest {
        var nowMillis = Instant.parse("2026-07-28T14:00:00Z").toEpochMilli()
        val delays = mutableListOf<Long>()

        val dates = currentDateFlow(
            zoneId = zone,
            nowMillis = { nowMillis },
            maxRefreshIntervalMillis = 60_000L,
            delayMillis = { duration ->
                delays += duration
                nowMillis = Instant.parse("2026-07-28T16:00:10Z").toEpochMilli()
            }
        ).take(2).toList()

        assertEquals(listOf(LocalDate.of(2026, 7, 28), LocalDate.of(2026, 7, 29)), dates)
        assertTrue("墙上时间检查不得依赖整夜长延时", delays.single() <= 60_000L)
    }

    @Test
    fun foregroundRefreshReadsWallClockImmediately() {
        var nowMillis = Instant.parse("2026-07-28T14:00:00Z").toEpochMilli()
        val clock = AppCurrentDateClock(zone, nowMillis = { nowMillis })
        assertEquals(LocalDate.of(2026, 7, 28), clock.currentDate.value)

        nowMillis = Instant.parse("2026-07-28T16:00:10Z").toEpochMilli()
        clock.refresh()

        assertEquals(LocalDate.of(2026, 7, 29), clock.currentDate.value)
    }
}
