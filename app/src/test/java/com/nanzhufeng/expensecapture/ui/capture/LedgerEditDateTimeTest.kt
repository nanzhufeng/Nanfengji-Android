package com.nanzhufeng.expensecapture.ui.capture

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerEditDateTimeTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun `saving another field preserves original timestamp seconds`() {
        val original = LocalDateTime.of(2026, 6, 16, 9, 39, 52)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        assertEquals(
            original,
            LedgerEditDateTime.parseEditedOrOriginal(
                LedgerEditDateTime.format(original, zone),
                original,
                zone
            )
        )
    }

    @Test
    fun `an explicitly changed minute still saves the requested minute`() {
        val original = LocalDateTime.of(2026, 6, 16, 9, 39, 52)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val expected = LocalDateTime.of(2026, 6, 16, 9, 40)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        assertEquals(
            expected,
            LedgerEditDateTime.parseEditedOrOriginal("2026-06-16 09:40:00", original, zone)
        )
    }

    @Test
    fun `time editor changes time while preserving selected date`() {
        assertEquals(
            "2026-07-12 01:55:53",
            LedgerEditDateTime.withTimePreservingDate("2026-07-12 00:42:12", "01:55:53")
        )
        assertEquals(null, LedgerEditDateTime.withTimePreservingDate("2026-07-12 00:42:12", "25:61:00"))
    }
}
