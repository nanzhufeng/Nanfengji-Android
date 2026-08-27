package com.nanzhufeng.expensecapture.ui.capture

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object LedgerEditDateTime {
    val formatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val minuteFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun format(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDateTime().format(formatter)

    fun parseOrFallback(value: String, fallbackTimestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long {
        val dateTime = parseDisplay(value)
            ?: runCatching {
                LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE)
                    .atTime(Instant.ofEpochMilli(fallbackTimestamp).atZone(zoneId).toLocalTime().minutePrecision())
            }.getOrNull()
            ?: return fallbackTimestamp
        return dateTime.atZone(zoneId).toInstant().toEpochMilli()
    }

    /** 编辑其他字段时不能因为界面只展示到分钟，就悄悄丢掉原始秒数。 */
    fun parseEditedOrOriginal(
        value: String,
        originalTimestamp: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long = if (value == format(originalTimestamp, zoneId)) {
        originalTimestamp
    } else {
        parseOrFallback(value, originalTimestamp, zoneId)
    }

    fun withDatePreservingTime(value: String, date: LocalDate, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val time = parseDisplay(value)?.toLocalTime()
            ?: LocalTime.now(zoneId).minutePrecision()
        return LocalDateTime.of(date, time).format(formatter)
    }

    fun withTimePreservingDate(value: String, timeText: String): String? {
        val date = parseDisplay(value)?.toLocalDate()
            ?: return null
        val time = listOf("HH:mm:ss", "HH:mm")
            .firstNotNullOfOrNull { pattern ->
                runCatching { LocalTime.parse(timeText, DateTimeFormatter.ofPattern(pattern)) }.getOrNull()
            }
            ?: return null
        return LocalDateTime.of(date, time.withNano(0)).format(formatter)
    }

    fun parseDisplay(value: String): LocalDateTime? =
        runCatching { LocalDateTime.parse(value, formatter) }.getOrNull()
            ?: runCatching { LocalDateTime.parse(value, minuteFormatter) }.getOrNull()

    private fun LocalTime.minutePrecision(): LocalTime = withSecond(0).withNano(0)
}
