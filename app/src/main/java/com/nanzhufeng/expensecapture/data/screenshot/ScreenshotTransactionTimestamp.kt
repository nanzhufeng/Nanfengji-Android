package com.nanzhufeng.expensecapture.data.screenshot

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** 截图中的消费时间只取页面直接展示的字段；没有字段时保留截图采集时刻。 */
internal enum class ScreenshotTransactionTimeSource(val priority: Int) {
    CAPTURED_AT(0),
    EXPECTED_TIME(1),
    ORDER_DATE_INFERRED_YEAR(1),
    ORDER_TIME_INFERRED_YEAR(2),
    ORDER_DATE(2),
    ORDER_TIME(3)
}

internal data class ScreenshotTransactionTimestamp(
    val epochMillis: Long,
    val source: ScreenshotTransactionTimeSource
)

internal fun String.extractScreenshotTransactionTimestamp(
    capturedAt: Long,
    zoneId: ZoneId = ZoneId.systemDefault()
): ScreenshotTransactionTimestamp {
    labeledFullDateTime()?.let { value ->
        return ScreenshotTransactionTimestamp(value.atZone(zoneId).toInstant().toEpochMilli(), ScreenshotTransactionTimeSource.ORDER_TIME)
    }
    labeledDateOnly()?.let { date ->
        val captureClock = java.time.Instant.ofEpochMilli(capturedAt).atZone(zoneId).toLocalTime().withNano(0)
        return ScreenshotTransactionTimestamp(date.atTime(captureClock).atZone(zoneId).toInstant().toEpochMilli(),
            ScreenshotTransactionTimeSource.ORDER_DATE)
    }
    labeledMonthDay(capturedAt, zoneId)?.let { return it }
    expectedMonthDayTime(capturedAt, zoneId)?.let { value ->
        return ScreenshotTransactionTimestamp(value.atZone(zoneId).toInstant().toEpochMilli(), ScreenshotTransactionTimeSource.EXPECTED_TIME)
    }
    return ScreenshotTransactionTimestamp(capturedAt, ScreenshotTransactionTimeSource.CAPTURED_AT)
}

/** Model dates use the same parser, retaining date precision instead of inventing an exact order time. */
internal fun String.modelTransactionTimestamp(capturedAt: Long, yearVisible: Boolean? = null): ScreenshotTransactionTimestamp? {
    val visibleText = if (yearVisible == false) replaceFirst(Regex("^\\s*\\d{4}[-/.年]"), "") else this
    return "交易时间：$visibleText".extractScreenshotTransactionTimestamp(capturedAt).takeIf {
        it.source in setOf(ScreenshotTransactionTimeSource.ORDER_TIME, ScreenshotTransactionTimeSource.ORDER_DATE) ||
            (yearVisible != true && it.source in setOf(ScreenshotTransactionTimeSource.ORDER_TIME_INFERRED_YEAR,
                ScreenshotTransactionTimeSource.ORDER_DATE_INFERRED_YEAR))
    }
}

private fun String.labeledMonthDay(capturedAt: Long, zoneId: ZoneId): ScreenshotTransactionTimestamp? {
    val match = Regex(
        "(?:下单时间|支付时间|付款时间|转账时间|交易时间|交易日期|支付日期|付款日期)\\s*(?:[:：|｜]\\s*)?(\\d{1,2})[-/.月](\\d{1,2})日?(?:[ T]+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?[ \\t]*(?=\\r?\\n|$)"
    ).find(this) ?: return null
    val recording = java.time.Instant.ofEpochMilli(capturedAt).atZone(zoneId)
    return try {
        val date = LocalDate.of(recording.year, match.groupValues[1].toInt(), match.groupValues[2].toInt())
        val hasClock = match.groupValues[3].isNotEmpty()
        val clock = if (hasClock) java.time.LocalTime.of(match.groupValues[3].toInt(),
            match.groupValues[4].toInt(), match.groupValues[5].toIntOrNull() ?: 0)
            else recording.toLocalTime().withNano(0)
        ScreenshotTransactionTimestamp(date.atTime(clock).atZone(zoneId).toInstant().toEpochMilli(),
            if (hasClock) ScreenshotTransactionTimeSource.ORDER_TIME_INFERRED_YEAR else ScreenshotTransactionTimeSource.ORDER_DATE_INFERRED_YEAR)
    } catch (_: DateTimeException) { null }
}

private fun String.labeledDateOnly(): LocalDate? {
    val match = Regex(
        "(?:下单时间|支付时间|付款时间|转账时间|交易时间|交易日期|支付日期|付款日期)\\s*(?:[:：|｜]\\s*)?(\\d{4})[-/.年](\\d{1,2})[-/.月](\\d{1,2})日?[ \\t]*(?=\\r?\\n|$)"
    ).find(this) ?: return null
    return try {
        LocalDate.of(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
    } catch (_: DateTimeException) { null }
}

private fun String.labeledFullDateTime(): LocalDateTime? {
    val separated = Regex(
        "(?:下单时间|支付时间|付款时间|转账时间|交易时间)\\s*(?:[:：|｜]\\s*)?(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})\\s+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?"
    ).find(this)
    val chinese = Regex(
        "(?:下单时间|支付时间|付款时间|转账时间|交易时间)\\s*(?:[:：|｜]\\s*)?(\\d{4})年\\s*(\\d{1,2})月\\s*(\\d{1,2})日\\s*(\\d{1,2}):(\\d{2})(?::(\\d{2}))?"
    ).find(this)
    val match = separated ?: chinese ?: return null
    return localDateTimeOrNull(
        year = match.groupValues[1].toIntOrNull(),
        month = match.groupValues[2].toIntOrNull(),
        day = match.groupValues[3].toIntOrNull(),
        hour = match.groupValues[4].toIntOrNull(),
        minute = match.groupValues[5].toIntOrNull(),
        second = match.groupValues[6].toIntOrNull() ?: 0
    )
}

private fun String.expectedMonthDayTime(capturedAt: Long, zoneId: ZoneId): LocalDateTime? {
    val match = Regex(
        "(?:期望时间|预计送达|送达时间)\\s*[:：]?\\s*(\\d{1,2})月(\\d{1,2})日\\s*(\\d{1,2}):(\\d{2})"
    ).find(this) ?: return null
    val month = match.groupValues[1].toIntOrNull() ?: return null
    val day = match.groupValues[2].toIntOrNull() ?: return null
    val hour = match.groupValues[3].toIntOrNull() ?: return null
    val minute = match.groupValues[4].toIntOrNull() ?: return null
    val capturedYear = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(capturedAt), zoneId).year
    return (capturedYear - 1..capturedYear + 1)
        .mapNotNull { year -> localDateTimeOrNull(year, month, day, hour, minute, 0) }
        .minByOrNull { value -> abs(value.atZone(zoneId).toInstant().toEpochMilli() - capturedAt) }
}

private fun localDateTimeOrNull(
    year: Int?,
    month: Int?,
    day: Int?,
    hour: Int?,
    minute: Int?,
    second: Int
): LocalDateTime? {
    if (year == null || month == null || day == null || hour == null || minute == null) return null
    return try {
        LocalDateTime.of(year, month, day, hour, minute, second)
    } catch (_: DateTimeException) {
        null
    }
}
