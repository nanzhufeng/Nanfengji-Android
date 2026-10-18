package com.nanzhufeng.expensecapture.ui.home

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

enum class SpendingCalendarGranularity(val label: String) {
    DAY("日"), WEEK("周"), MONTH("月"), YEAR("年")
}

enum class SpendingDisplayMode(val label: String) {
    AMOUNT("金额"), PERCENTAGE("百分比")
}

data class SpendingPeriodItem(
    val label: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val amount: Double,
    val percentage: Double
)

data class SpendingCalendarDetailRange(val startDate: LocalDate, val endDate: LocalDate)

fun SpendingPeriodItem.detailRange(): SpendingCalendarDetailRange =
    SpendingCalendarDetailRange(startDate, endDate)

data class SpendingCalendarResult(val items: List<SpendingPeriodItem>, val total: Double) {
    val size: Int get() = items.size
}

internal fun spendingCalendarColumnCount(granularity: SpendingCalendarGranularity): Int = when (granularity) {
    SpendingCalendarGranularity.DAY -> 7
    SpendingCalendarGranularity.WEEK -> 3
    SpendingCalendarGranularity.MONTH -> 4
    SpendingCalendarGranularity.YEAR -> 5
}

internal fun spendingCalendarRowCount(
    items: List<SpendingPeriodItem>,
    granularity: SpendingCalendarGranularity
): Int {
    val columns = spendingCalendarColumnCount(granularity)
    val leadingBlanks = if (granularity == SpendingCalendarGranularity.DAY) {
        items.firstOrNull()?.startDate?.dayOfWeek?.value?.minus(1) ?: 0
    } else 0
    val trailingBlanks = (columns - ((leadingBlanks + items.size) % columns)) % columns
    return ((leadingBlanks + items.size + trailingBlanks) / columns).coerceAtLeast(1)
}

data class SpendingCalendarDateRange(
    val startDate: LocalDate,
    val endDate: LocalDate
)

/**
 * Owns every visible period boundary used by the spending calendar.
 *
 * A month cycle runs from February through the following January. A year
 * cycle always contains ten calendar years whose first year ends in 7 and
 * whose last year ends in 6, for example 2017-2026.
 */
object SpendingCalendarCyclePolicy {
    private const val MonthsPerCycle = 12
    private const val YearsPerCycle = 10
    private const val FirstYearLastDigit = 7

    fun visibleRange(
        granularity: SpendingCalendarGranularity,
        anchorDate: LocalDate
    ): SpendingCalendarDateRange = when (granularity) {
        SpendingCalendarGranularity.DAY, SpendingCalendarGranularity.WEEK ->
            SpendingCalendarDateRange(
                anchorDate.withDayOfMonth(1),
                anchorDate.withDayOfMonth(anchorDate.lengthOfMonth())
            )
        SpendingCalendarGranularity.MONTH -> {
            val start = monthCycleStart(anchorDate)
            val lastMonth = start.plusMonths((MonthsPerCycle - 1).toLong())
            SpendingCalendarDateRange(start, lastMonth.withDayOfMonth(lastMonth.lengthOfMonth()))
        }
        SpendingCalendarGranularity.YEAR -> {
            val startYear = decadeStartYear(anchorDate.year)
            SpendingCalendarDateRange(
                LocalDate.of(startYear, 1, 1),
                LocalDate.of(startYear + YearsPerCycle - 1, 12, 31)
            )
        }
    }

    fun monthStarts(anchorDate: LocalDate): List<LocalDate> {
        val start = monthCycleStart(anchorDate)
        return List(MonthsPerCycle) { offset -> start.plusMonths(offset.toLong()) }
    }

    fun years(anchorDate: LocalDate): IntRange {
        val start = decadeStartYear(anchorDate.year)
        return start..(start + YearsPerCycle - 1)
    }

    fun title(
        granularity: SpendingCalendarGranularity,
        anchorDate: LocalDate
    ): String = when (granularity) {
        SpendingCalendarGranularity.DAY, SpendingCalendarGranularity.WEEK ->
            "${anchorDate.year}年${anchorDate.monthValue}月"
        SpendingCalendarGranularity.MONTH -> {
            val range = visibleRange(granularity, anchorDate)
            "${range.startDate.year}年${range.startDate.monthValue}月-" +
                "${range.endDate.year}年${range.endDate.monthValue}月"
        }
        SpendingCalendarGranularity.YEAR -> {
            val range = visibleRange(granularity, anchorDate)
            "${range.startDate.year}-${range.endDate.year}年"
        }
    }

    fun previousAnchor(
        granularity: SpendingCalendarGranularity,
        anchorDate: LocalDate
    ): LocalDate = shiftAnchor(granularity, anchorDate, direction = -1)

    fun nextAnchor(
        granularity: SpendingCalendarGranularity,
        anchorDate: LocalDate
    ): LocalDate = shiftAnchor(granularity, anchorDate, direction = 1)

    private fun monthCycleStart(anchorDate: LocalDate): LocalDate {
        val startYear = if (anchorDate.monthValue >= 2) anchorDate.year else anchorDate.year - 1
        return LocalDate.of(startYear, 2, 1)
    }

    private fun decadeStartYear(year: Int): Int =
        year - Math.floorMod(year - FirstYearLastDigit, YearsPerCycle)

    private fun shiftAnchor(
        granularity: SpendingCalendarGranularity,
        anchorDate: LocalDate,
        direction: Int
    ): LocalDate = when (granularity) {
        SpendingCalendarGranularity.DAY, SpendingCalendarGranularity.WEEK ->
            anchorDate.plusMonths(direction.toLong())
        SpendingCalendarGranularity.MONTH ->
            anchorDate.plusYears(direction.toLong())
        SpendingCalendarGranularity.YEAR ->
            anchorDate.plusYears(direction.toLong() * YearsPerCycle)
    }
}

/**
 * Keeps the bar chart comparable between months without allowing an outlier
 * to make ordinary daily spending visually disappear.
 */
object SpendingBarScale {
    private const val LegacyReferenceAmount = 8_000.0

    fun axisMaximum(maxAmount: Double): Double {
        val target = maxAmount.coerceAtLeast(1.0) / 0.86
        val magnitude = 10.0.pow(floor(log10(target)))
        val normalized = target / magnitude
        val multiplier = when {
            normalized <= 1.0 -> 1.0
            normalized <= 2.0 -> 2.0
            normalized <= 2.5 -> 2.5
            normalized <= 5.0 -> 5.0
            else -> 10.0
        }
        return multiplier * magnitude
    }

    fun visualRatio(amount: Double): Double = visualRatio(amount, LegacyReferenceAmount)

    fun visualRatio(amount: Double, axisMaximum: Double): Double = when {
        amount <= 0.0 -> 0.0
        else -> {
            val normalized = (amount / axisMaximum.coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
            (0.03 + 0.97 * normalized.pow(0.72)).coerceAtMost(1.0)
        }
    }

    fun axisTicks(axisMaximum: Double): List<Double> = listOf(0.0, axisMaximum * 0.25, axisMaximum * 0.5, axisMaximum)
}

object SpendingChartAxisLabel {
    fun forItem(item: SpendingPeriodItem, granularity: SpendingCalendarGranularity): String = when (granularity) {
        SpendingCalendarGranularity.DAY -> item.startDate.dayOfMonth.toString()
        SpendingCalendarGranularity.WEEK, SpendingCalendarGranularity.MONTH, SpendingCalendarGranularity.YEAR -> item.label
    }
}

object SpendingCalendarAggregator {
    fun items(
        dailyAmounts: Map<LocalDate, Double>,
        granularity: SpendingCalendarGranularity,
        anchorDate: LocalDate
    ): SpendingCalendarResult {
        val period = visibleRange(granularity, anchorDate)
        val rangeStart = period.startDate
        val rangeEnd = period.endDate
        val amounts = dailyAmounts.filterKeys { date -> date in rangeStart..rangeEnd }
        val rawItems = when (granularity) {
            SpendingCalendarGranularity.DAY -> generateSequence(rangeStart) { date ->
                date.plusDays(1).takeIf { !it.isAfter(rangeEnd) }
            }.map { date ->
                RawSpendingPeriod(date.dayOfMonth.toString(), date, date, amounts[date] ?: 0.0)
            }.toList()
            SpendingCalendarGranularity.WEEK -> {
                val firstWeekStart = rangeStart.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                generateSequence(firstWeekStart) { it.plusWeeks(1) }
                    .takeWhile { !it.isAfter(rangeEnd) }
                    .mapIndexed { index, weekStart ->
                        val weekEnd = weekStart.plusDays(6)
                        val visibleStart = maxOf(weekStart, rangeStart)
                        val visibleEnd = minOf(weekEnd, rangeEnd)
                        RawSpendingPeriod("第${index + 1}周", visibleStart, visibleEnd, amounts.filterKeys { it in visibleStart..visibleEnd }.values.sum())
                    }.toList()
            }
            SpendingCalendarGranularity.MONTH -> SpendingCalendarCyclePolicy.monthStarts(anchorDate).map { start ->
                val end = start.withDayOfMonth(start.lengthOfMonth())
                RawSpendingPeriod("${start.monthValue}月", start, end, amounts.filterKeys { it in start..end }.values.sum())
            }
            SpendingCalendarGranularity.YEAR -> SpendingCalendarCyclePolicy.years(anchorDate).map { year ->
                val start = LocalDate.of(year, 1, 1)
                val end = LocalDate.of(year, 12, 31)
                RawSpendingPeriod("${year}年", start, end, amounts.filterKeys { it in start..end }.values.sum())
            }
        }
        val total = rawItems.sumOf { it.amount }
        return SpendingCalendarResult(rawItems.map { item ->
            SpendingPeriodItem(item.label, item.startDate, item.endDate, item.amount, if (total > 0.0) item.amount / total * 100.0 else 0.0)
        }, total)
    }

    fun visibleRange(
        granularity: SpendingCalendarGranularity,
        anchorDate: LocalDate
    ): SpendingCalendarDateRange =
        SpendingCalendarCyclePolicy.visibleRange(granularity, anchorDate)

    private data class RawSpendingPeriod(val label: String, val startDate: LocalDate, val endDate: LocalDate, val amount: Double)
}
