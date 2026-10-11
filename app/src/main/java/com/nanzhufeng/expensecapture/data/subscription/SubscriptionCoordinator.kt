package com.nanzhufeng.expensecapture.data.subscription

import com.nanzhufeng.expensecapture.data.db.SubscriptionDao
import com.nanzhufeng.expensecapture.data.repository.ExpenseRepository
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationService
import com.nanzhufeng.expensecapture.domain.ledger.mutation.SubscriptionOccurrenceDraft
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionSchedule
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

data class SubscriptionReconcileResult(
    val createdExpenseIds: List<Long>,
    val alreadyRecordedPeriods: Int,
    val skippedPausedPlans: Int
)

class SubscriptionCoordinator(
    private val subscriptionDao: SubscriptionDao,
    private val expenseRepository: ExpenseRepository,
    private val mutations: LedgerMutationService,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    suspend fun reconcile(now: Instant = clock.instant()): SubscriptionReconcileResult {
        val createdExpenseIds = mutableListOf<Long>()
        var alreadyRecordedPeriods = 0
        val zone = clock.zone
        val today = now.atZone(zone).toLocalDate()
        subscriptionDao.listRunnablePlans().forEach { plan ->
            val dueOccurrences = SubscriptionSchedule.dueOccurrences(
                cadence = plan.cadence,
                billingMonth = plan.billingMonth,
                billingDay = plan.billingDay,
                effectiveStart = LocalDate.ofEpochDay(plan.effectiveStartEpochDay),
                today = today
            )
            dueOccurrences.forEach { due ->
                when (val result = mutations.recordSubscriptionOccurrence(
                    plan.toOccurrenceDraft(due.periodKey, due.scheduledDate, zone)
                )) {
                    is LedgerMutationResult.Created -> createdExpenseIds += result.expenseId
                    is LedgerMutationResult.Duplicate -> alreadyRecordedPeriods += 1
                    is LedgerMutationResult.Rejected -> error("订阅周期写入失败：${result.reason}")
                    else -> error("订阅周期写入返回了不支持的结果：$result")
                }
            }
        }
        return SubscriptionReconcileResult(
            createdExpenseIds = createdExpenseIds,
            alreadyRecordedPeriods = alreadyRecordedPeriods,
            skippedPausedPlans = 0
        )
    }

    suspend fun findCapturedMatch(event: ParsedExpenseEvent): Long? {
        if (event.eventType != EventType.EXPENSE) return null
        if (event.normalizedMerchant.isBlank()) return null
        val eventCurrency = event.currencyCode
        val plansById = mutableMapOf<Long, com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity?>()
        return subscriptionDao.allOccurrences().firstNotNullOfOrNull { occurrence ->
            if (plansById.getOrPut(occurrence.planId) { subscriptionDao.findPlanById(occurrence.planId) } == null) {
                return@firstNotNullOfOrNull null
            }
            // A plan can change after billing; the persisted occurrence row owns past payment facts.
            if (abs(occurrence.scheduledAt - event.timestamp) > MATCH_WINDOW_MS) {
                return@firstNotNullOfOrNull null
            }
            expenseRepository.findExpense(occurrence.expenseId)
                ?.takeIf {
                    it.source == SourceType.SUBSCRIPTION_PLAN && !it.hiddenFromDefaultViews &&
                        it.eventType == event.eventType && it.currencyCode == eventCurrency &&
                        it.normalizedMerchant == event.normalizedMerchant &&
                        abs(it.amount - event.amount) <= AMOUNT_TOLERANCE &&
                        abs(it.timestamp - event.timestamp) <= MATCH_WINDOW_MS
                }
                ?.id
        }
    }

    private fun com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity.toOccurrenceDraft(
        periodKey: String,
        scheduledDate: LocalDate,
        zone: ZoneId
    ): SubscriptionOccurrenceDraft {
        val conciseNote = listOf(merchant, displayName, note)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" · ")
        return SubscriptionOccurrenceDraft(
            planId = id,
            periodKey = periodKey,
            scheduledAt = scheduledDate.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
            amount = amount,
            merchant = merchant,
            normalizedMerchant = normalizedMerchant,
            rawText = conciseNote,
            userRemark = conciseNote,
            l1Category = l1Category,
            l2Category = l2Category,
            region = region,
            currencyCode = currencyCode,
            accountName = accountName,
            planKey = planKey
        )
    }

    private companion object {
        const val AMOUNT_TOLERANCE = 0.01
        const val MATCH_WINDOW_MS = 3L * 24 * 60 * 60 * 1000
    }
}
