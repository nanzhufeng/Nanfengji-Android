package com.nanzhufeng.expensecapture.domain.subscription

import java.time.LocalDate
import java.time.YearMonth

data class SubscriptionDueOccurrence(
    val periodKey: String,
    val scheduledDate: LocalDate
)

object SubscriptionSchedule {
    fun dueOccurrences(
        cadence: SubscriptionCadence,
        billingMonth: Int?,
        billingDay: Int,
        effectiveStart: LocalDate,
        today: LocalDate
    ): List<SubscriptionDueOccurrence> {
        validate(cadence, billingMonth, billingDay)
        if (today.isBefore(effectiveStart)) return emptyList()
        return when (cadence) {
            SubscriptionCadence.MONTHLY -> monthlyOccurrences(billingDay, effectiveStart, today)
            SubscriptionCadence.YEARLY -> yearlyOccurrences(checkNotNull(billingMonth), billingDay, effectiveStart, today)
        }
    }

    fun nextDueDate(
        cadence: SubscriptionCadence,
        billingMonth: Int?,
        billingDay: Int,
        effectiveStart: LocalDate,
        today: LocalDate
    ): LocalDate {
        validate(cadence, billingMonth, billingDay)
        return when (cadence) {
            SubscriptionCadence.MONTHLY -> {
                var month = YearMonth.from(maxOf(effectiveStart, today))
                while (true) {
                    val candidate = billingDate(month, billingDay)
                    if (!candidate.isBefore(effectiveStart) && candidate.isAfter(today)) return candidate
                    month = month.plusMonths(1)
                }
                error("无法计算下次月度扣款日")
            }
            SubscriptionCadence.YEARLY -> {
                var year = maxOf(effectiveStart.year, today.year)
                while (true) {
                    val candidate = billingDate(YearMonth.of(year, checkNotNull(billingMonth)), billingDay)
                    if (!candidate.isBefore(effectiveStart) && candidate.isAfter(today)) return candidate
                    year += 1
                }
                error("无法计算下次年度扣款日")
            }
        }
    }

    private fun monthlyOccurrences(
        billingDay: Int,
        effectiveStart: LocalDate,
        today: LocalDate
    ): List<SubscriptionDueOccurrence> {
        val result = mutableListOf<SubscriptionDueOccurrence>()
        var month = YearMonth.from(effectiveStart)
        val end = YearMonth.from(today)
        while (!month.isAfter(end)) {
            val date = billingDate(month, billingDay)
            if (!date.isBefore(effectiveStart) && !date.isAfter(today)) {
                result += SubscriptionDueOccurrence("%04d-%02d".format(month.year, month.monthValue), date)
            }
            month = month.plusMonths(1)
        }
        return result
    }

    private fun yearlyOccurrences(
        billingMonth: Int,
        billingDay: Int,
        effectiveStart: LocalDate,
        today: LocalDate
    ): List<SubscriptionDueOccurrence> {
        val result = mutableListOf<SubscriptionDueOccurrence>()
        for (year in effectiveStart.year..today.year) {
            val date = billingDate(YearMonth.of(year, billingMonth), billingDay)
            if (!date.isBefore(effectiveStart) && !date.isAfter(today)) {
                result += SubscriptionDueOccurrence(year.toString(), date)
            }
        }
        return result
    }

    private fun billingDate(month: YearMonth, billingDay: Int): LocalDate =
        month.atDay(minOf(billingDay, month.lengthOfMonth()))

    private fun validate(cadence: SubscriptionCadence, billingMonth: Int?, billingDay: Int) {
        require(billingDay in 1..31) { "扣款日必须在 1 到 31 日之间" }
        if (cadence == SubscriptionCadence.YEARLY) {
            require(billingMonth in 1..12) { "年付计划必须选择扣款月份" }
        }
    }
}
