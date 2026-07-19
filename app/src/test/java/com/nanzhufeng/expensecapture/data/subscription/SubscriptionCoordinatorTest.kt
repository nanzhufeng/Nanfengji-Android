package com.nanzhufeng.expensecapture.data.subscription

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.SubscriptionDao
import com.nanzhufeng.expensecapture.data.db.SubscriptionOccurrenceEntity
import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import com.nanzhufeng.expensecapture.data.repository.ExpenseRepository
import com.nanzhufeng.expensecapture.test.RecordingLedgerMutationService
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionCoordinatorTest {
    @Test
    fun reconcileTwiceCreatesOneExpenseForEachDuePeriod() = runBlocking {
        val plans = FakeSubscriptionDao(
            plan = SubscriptionPlanEntity(
                id = 7,
                planKey = "plan-chatgpt",
                displayName = "ChatGPT Plus",
                merchant = "OpenAI",
                normalizedMerchant = "openai",
                amount = 20.0,
                l1Category = L1Category.DIGITAL_SERVICE,
                region = Region.CN,
                currencyCode = "CNY",
                accountName = "",
                l2Category = "AI",
                note = "ChatGPT Plus",
                cadence = SubscriptionCadence.MONTHLY,
                billingMonth = null,
                billingDay = 5,
                effectiveStartEpochDay = LocalDate.of(2026, 4, 3).toEpochDay()
            )
        )
        val mutations = RecordingLedgerMutationService()
        val coordinator = SubscriptionCoordinator(
            subscriptionDao = plans,
            expenseRepository = FakeExpenseRepository(),
            mutations = mutations,
            clock = Clock.fixed(Instant.parse("2026-07-11T10:00:00Z"), ZoneOffset.UTC)
        )

        val first = coordinator.reconcile()
        val second = coordinator.reconcile()

        assertEquals(4, first.createdExpenseIds.size)
        assertEquals(0, second.createdExpenseIds.size)
        assertEquals(8, mutations.subscriptionDrafts.size)
        assertTrue(plans.occurrences.isEmpty())
        assertTrue(mutations.subscriptionDrafts.all { it.l1Category == L1Category.DIGITAL_SERVICE })
        assertTrue(mutations.subscriptionDrafts.all { it.userRemark == "OpenAI · ChatGPT Plus" })
    }

    private class FakeSubscriptionDao(
        private val plan: SubscriptionPlanEntity
    ) : SubscriptionDao {
        val occurrences = mutableListOf<SubscriptionOccurrenceEntity>()

        override fun observePlans(): Flow<List<SubscriptionPlanEntity>> = flowOf(listOf(plan))
        override suspend fun listRunnablePlans(): List<SubscriptionPlanEntity> = listOf(plan)
        override suspend fun allPlans(): List<SubscriptionPlanEntity> = listOf(plan)
        override suspend fun findPlanById(id: Long): SubscriptionPlanEntity? = plan.takeIf { it.id == id }
        override suspend fun findPlanByKey(planKey: String): SubscriptionPlanEntity? = plan.takeIf { it.planKey == planKey }
        override suspend fun insertPlan(plan: SubscriptionPlanEntity): Long = plan.id
        override suspend fun updatePlan(plan: SubscriptionPlanEntity) = Unit
        override suspend fun updatePauseState(id: Long, paused: Boolean, effectiveStartEpochDay: Long, updatedAt: Long) = Unit
        override suspend fun archivePlan(id: Long, archivedAt: Long) = Unit
        override suspend fun insertOccurrenceIgnore(occurrence: SubscriptionOccurrenceEntity): Long {
            if (occurrences.any { it.planId == occurrence.planId && it.periodKey == occurrence.periodKey }) return -1L
            val saved = occurrence.copy(id = occurrences.size + 1L)
            occurrences += saved
            return saved.id
        }
        override suspend fun updateOccurrenceExpenseId(occurrenceId: Long, expenseId: Long) {
            val index = occurrences.indexOfFirst { it.id == occurrenceId }
            occurrences[index] = occurrences[index].copy(expenseId = expenseId)
        }
        override suspend fun occurrencesForPlan(planId: Long): List<SubscriptionOccurrenceEntity> = occurrences.filter { it.planId == planId }
        override suspend fun allOccurrences(): List<SubscriptionOccurrenceEntity> = occurrences
        override suspend fun findOccurrenceByExpenseId(expenseId: Long): SubscriptionOccurrenceEntity? = occurrences.firstOrNull { it.expenseId == expenseId }
        override suspend fun deleteAllOccurrences(): Int = occurrences.size.also { occurrences.clear() }
        override suspend fun deleteAllPlans(): Int = 1
    }

    private class FakeExpenseRepository : ExpenseRepository {
        override fun observeRecentExpenses(limit: Int): Flow<List<ExpenseEntity>> = flowOf(emptyList())
        override suspend fun listAll(): List<ExpenseEntity> = emptyList()
        override suspend fun findExpense(id: Long): ExpenseEntity? = null
    }
}
