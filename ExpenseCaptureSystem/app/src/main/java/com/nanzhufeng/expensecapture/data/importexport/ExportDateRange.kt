package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import java.time.LocalDate
import java.time.ZoneId

data class ExportDateRange(
    val startInclusive: Long?,
    val endExclusive: Long?,
    val label: String
) {
    fun filter(rows: List<ExpenseEntity>): List<ExpenseEntity> = rows.filter { row ->
        (startInclusive == null || row.timestamp >= startInclusive) &&
            (endExclusive == null || row.timestamp < endExclusive)
    }

    companion object {
        fun all() = ExportDateRange(null, null, "全部")

        fun month(date: LocalDate, zone: ZoneId): ExportDateRange =
            custom(date.withDayOfMonth(1), date.withDayOfMonth(date.lengthOfMonth()), zone).copy(label = "本月")

        fun year(date: LocalDate, zone: ZoneId): ExportDateRange =
            custom(LocalDate.of(date.year, 1, 1), LocalDate.of(date.year, 12, 31), zone).copy(label = "今年")

        fun custom(start: LocalDate, end: LocalDate, zone: ZoneId): ExportDateRange {
            require(!end.isBefore(start)) { "结束日期不能早于开始日期" }
            return ExportDateRange(
                startInclusive = start.atStartOfDay(zone).toInstant().toEpochMilli(),
                endExclusive = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                label = "$start 至 $end"
            )
        }
    }
}
