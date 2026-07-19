package com.nanzhufeng.expensecapture.domain.subscription

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class SubscriptionScheduleTest {
    @Test
    fun monthlyDay31UsesFebruaryLastDay() {
        assertEquals(
            listOf(SubscriptionDueOccurrence("2026-02", LocalDate.of(2026, 2, 28))),
            SubscriptionSchedule.dueOccurrences(
                cadence = SubscriptionCadence.MONTHLY,
                billingMonth = null,
                billingDay = 31,
                effectiveStart = LocalDate.of(2026, 2, 1),
                today = LocalDate.of(2026, 2, 28)
            )
        )
    }

    @Test
    fun yearlyFebruary29UsesFebruaryLastDayInNonLeapYear() {
        assertEquals(
            listOf(SubscriptionDueOccurrence("2027", LocalDate.of(2027, 2, 28))),
            SubscriptionSchedule.dueOccurrences(
                cadence = SubscriptionCadence.YEARLY,
                billingMonth = 2,
                billingDay = 29,
                effectiveStart = LocalDate.of(2027, 1, 1),
                today = LocalDate.of(2027, 2, 28)
            )
        )
    }

    @Test
    fun overdueMonthsAreReturnedOncePerMonthFromEffectiveStart() {
        assertEquals(
            listOf("2026-04", "2026-05", "2026-06", "2026-07"),
            SubscriptionSchedule.dueOccurrences(
                cadence = SubscriptionCadence.MONTHLY,
                billingMonth = null,
                billingDay = 5,
                effectiveStart = LocalDate.of(2026, 4, 3),
                today = LocalDate.of(2026, 7, 11)
            ).map(SubscriptionDueOccurrence::periodKey)
        )
    }

    @Test
    fun nextDueDateMovesToNextPeriodWhenCurrentPeriodIsAlreadyDue() {
        assertEquals(
            LocalDate.of(2026, 8, 5),
            SubscriptionSchedule.nextDueDate(
                cadence = SubscriptionCadence.MONTHLY,
                billingMonth = null,
                billingDay = 5,
                effectiveStart = LocalDate.of(2026, 4, 3),
                today = LocalDate.of(2026, 7, 11)
            )
        )
    }
}
