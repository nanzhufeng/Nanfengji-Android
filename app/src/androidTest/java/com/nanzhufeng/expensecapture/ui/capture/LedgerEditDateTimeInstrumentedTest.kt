package com.nanzhufeng.expensecapture.ui.capture

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LedgerEditDateTimeInstrumentedTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun formatsAndParsesDateTimeForEditDateField() {
        val timestamp = LocalDateTime.of(2025, 12, 23, 20, 55)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val text = LedgerEditDateTime.format(timestamp, zone)

        assertEquals("2025-12-23 20:55", text)
        assertEquals(timestamp, LedgerEditDateTime.parseOrFallback(text, 0L, zone))
    }

    @Test
    fun dateShortcutPreservesExistingTime() {
        val text = LedgerEditDateTime.withDatePreservingTime(
            value = "2025-12-23 20:55",
            date = LocalDate.of(2026, 5, 11),
            zoneId = zone
        )

        assertEquals("2026-05-11 20:55", text)
    }
}
