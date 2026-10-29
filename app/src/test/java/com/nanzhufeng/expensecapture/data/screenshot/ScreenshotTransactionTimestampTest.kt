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
    @Test
    fun `date only keeps image date and uses capture clock instead of capture date`() {
        for (text in listOf("交易时间：2026-10-24", "交易日期 2026年10月24日", "支付时间 2026/10/24")) {
            val result = text.extractScreenshotTransactionTimestamp(capturedAt, zone)
            assertEquals(text, LocalDateTime.of(2026, 10, 24, 8, 45)
                .atZone(zone).toInstant().toEpochMilli(), result.epochMillis)
            assertEquals("ORDER_DATE", result.source.name)
        }
    }

    @Test
    fun `invalid explicit clock is not silently accepted as date only`() {
        for (text in listOf("交易时间 2026-10-24 25:10", "交易时间 2026-02-30", "交易时间 2026-10-24T25:10:00")) {
            val result = text.extractScreenshotTransactionTimestamp(capturedAt, zone)
            assertEquals(ScreenshotTransactionTimeSource.CAPTURED_AT, result.source)
        }
    }

    @Test fun `yearless ride time always uses recording year including future month and day`() {
        val recording = LocalDateTime.of(2026, 10, 25, 11, 45).atZone(zone).toInstant().toEpochMilli()
        val result = "交易时间：10.24 11:01:05".extractScreenshotTransactionTimestamp(recording, zone)
        assertEquals(LocalDateTime.of(2026, 10, 24, 11, 1, 5).atZone(zone).toInstant().toEpochMilli(), result.epochMillis)
        assertEquals("ORDER_TIME_INFERRED_YEAR", result.source.name)
        val january = LocalDateTime.of(2026, 1, 1, 9, 0).atZone(zone).toInstant().toEpochMilli()
        val previousYear = "交易时间：12-31 23:30:00".extractScreenshotTransactionTimestamp(january, zone)
        assertEquals(LocalDateTime.of(2026, 12, 31, 23, 30).atZone(zone).toInstant().toEpochMilli(), previousYear.epochMillis)
    }

}
