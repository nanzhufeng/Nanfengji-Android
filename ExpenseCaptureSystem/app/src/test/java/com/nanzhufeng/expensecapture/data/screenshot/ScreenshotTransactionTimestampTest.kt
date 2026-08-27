package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ScreenshotTransactionTimestampTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val capturedAt = LocalDateTime.of(2026, 7, 13, 8, 45)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    @Test
    fun `order time outranks the screenshot capture time`() {
        val result = "下单时间 2026-07-12 13:52:00".extractScreenshotTransactionTimestamp(capturedAt, zone)

        assertEquals(ScreenshotTransactionTimeSource.ORDER_TIME, result.source)
        assertEquals(
            LocalDateTime.of(2026, 7, 12, 13, 52).atZone(zone).toInstant().toEpochMilli(),
            result.epochMillis
        )
    }

    @Test
    fun `Chinese payment date is an exact order time rather than screenshot time`() {
        val result = "支付时间 2026年6月21日 16:16:41".extractScreenshotTransactionTimestamp(capturedAt, zone)

        assertEquals(ScreenshotTransactionTimeSource.ORDER_TIME, result.source)
        assertEquals(
            LocalDateTime.of(2026, 6, 21, 16, 16, 41).atZone(zone).toInstant().toEpochMilli(),
            result.epochMillis
        )
    }

    @Test
    fun `expected time is accepted when order time is absent`() {
        val result = "期望时间 7月12日19:56-20:11".extractScreenshotTransactionTimestamp(capturedAt, zone)

        assertEquals(ScreenshotTransactionTimeSource.EXPECTED_TIME, result.source)
        assertEquals(
            LocalDateTime.of(2026, 7, 12, 19, 56).atZone(zone).toInstant().toEpochMilli(),
            result.epochMillis
        )
    }

    @Test
    fun `capture time is retained when no transaction time is visible`() {
        val result = "商品费用\n实付款 ¥27.65".extractScreenshotTransactionTimestamp(capturedAt, zone)

        assertEquals(ScreenshotTransactionTimeSource.CAPTURED_AT, result.source)
        assertEquals(capturedAt, result.epochMillis)
    }
}
