package com.nanzhufeng.expensecapture.viewmodel

import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionReconcileResult
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionPlanRepository
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SubscriptionPlansViewModelTest {
    @Test
    fun savedPlanIsImmediatelyAvailableWhileDueLedgerReconciliationIsStillRunning() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val viewModel = SubscriptionPlansViewModel(
            repository = FakeSubscriptionPlanRepository(emptyList(), savedId = 55L),
            reconcile = { gate.await(); SubscriptionReconcileResult(emptyList(), 0, 0) },
            dispatcher = StandardTestDispatcher(testScheduler), operationDispatcher = StandardTestDispatcher(testScheduler))
        viewModel.save(plan(0, 11))
        runCurrent()
        assertEquals(55L, viewModel.uiState.value.saveResult?.savedPlanId)
        assertEquals(false, viewModel.uiState.value.isSaving)
        gate.complete(Unit)
        advanceUntilIdle()
    }

    @Test
    fun reconciliationFailureNeverTurnsAnAlreadySavedPlanIntoSaveFailure() = runTest {
        val viewModel = SubscriptionPlansViewModel(
            repository = FakeSubscriptionPlanRepository(emptyList(), savedId = 56L),
            reconcile = { error("模拟后续生成失败") }, dispatcher = StandardTestDispatcher(testScheduler), operationDispatcher = StandardTestDispatcher(testScheduler))
        viewModel.save(plan(0, 11))
        advanceUntilIdle()
        assertEquals(56L, viewModel.uiState.value.saveResult?.savedPlanId)
        org.junit.Assert.assertTrue(viewModel.uiState.value.message.orEmpty().contains("已保存"))
    }

    @Test
    fun activePlansAreSortedByNextDueDateAndPausedPlansAreSeparate() = runTest {
        val repository = FakeSubscriptionPlanRepository(
            listOf(plan(id = 1, billingDay = 20), plan(id = 2, billingDay = 5), plan(id = 3, billingDay = 8, paused = true))
        )
        val viewModel = SubscriptionPlansViewModel(
            repository = repository,
            clock = Clock.fixed(Instant.parse("2026-07-11T10:00:00Z"), ZoneOffset.UTC),
            dispatcher = StandardTestDispatcher(testScheduler), operationDispatcher = StandardTestDispatcher(testScheduler)
        )

        advanceUntilIdle()

        assertEquals(listOf(1L, 2L), viewModel.uiState.value.active.map { it.id })
        assertEquals(listOf(3L), viewModel.uiState.value.paused.map { it.id })
    }

    @Test
    fun savingDuePlanReportsCreatedLedgerRows() = runTest {
        val viewModel = SubscriptionPlansViewModel(
            repository = FakeSubscriptionPlanRepository(emptyList(), savedId = 55L),
            clock = Clock.fixed(Instant.parse("2026-07-11T10:00:00Z"), ZoneOffset.UTC),
            reconcile = {
                SubscriptionReconcileResult(
                    createdExpenseIds = listOf(701L),
                    alreadyRecordedPeriods = 0,
                    skippedPausedPlans = 0
                )
            },
            dispatcher = StandardTestDispatcher(testScheduler), operationDispatcher = StandardTestDispatcher(testScheduler)
        )

        viewModel.save(plan(id = 0, billingDay = 11))
        advanceUntilIdle()

        assertEquals(55L, viewModel.uiState.value.saveResult?.savedPlanId)
        assertEquals(listOf(701L), viewModel.uiState.value.saveResult?.createdExpenseIds)
    }

    @Test
    fun savingFuturePlanReportsNextDueDateWithoutLedgerRows() = runTest {
        val viewModel = SubscriptionPlansViewModel(
            repository = FakeSubscriptionPlanRepository(emptyList(), savedId = 66L),
            clock = Clock.fixed(Instant.parse("2026-07-11T10:00:00Z"), ZoneOffset.UTC),
            reconcile = {
                SubscriptionReconcileResult(
                    createdExpenseIds = emptyList(),
                    alreadyRecordedPeriods = 0,
                    skippedPausedPlans = 0
                )
            },
            dispatcher = StandardTestDispatcher(testScheduler), operationDispatcher = StandardTestDispatcher(testScheduler)
        )

        viewModel.save(plan(id = 0, billingDay = 15))
        advanceUntilIdle()

        assertEquals(66L, viewModel.uiState.value.saveResult?.savedPlanId)
        assertEquals(LocalDate.of(2026, 7, 15), viewModel.uiState.value.saveResult?.nextDueDate)
        assertEquals(emptyList<Long>(), viewModel.uiState.value.saveResult?.createdExpenseIds)
    }

    private fun plan(id: Long, billingDay: Int, paused: Boolean = false) = SubscriptionPlanEntity(
        id = id,
        planKey = "plan-$id",
        displayName = "Plan $id",
        merchant = "Merchant $id",
        normalizedMerchant = "merchant$id",
        amount = 20.0,
        region = Region.CN,
        currencyCode = "CNY",
        accountName = "",
        l2Category = "AI",
        note = "",
        cadence = SubscriptionCadence.MONTHLY,
        billingMonth = null,
        billingDay = billingDay,
        effectiveStartEpochDay = 20_280L,
        paused = paused
    )

    private class FakeSubscriptionPlanRepository(
        initial: List<SubscriptionPlanEntity>,
        private val savedId: Long = 0L
    ) : SubscriptionPlanRepository {
        private val rows = MutableStateFlow(initial)
        override fun observePlans(): Flow<List<SubscriptionPlanEntity>> = rows
        override suspend fun save(plan: SubscriptionPlanEntity): Long = savedId.takeIf { it != 0L } ?: plan.id
        override suspend fun pause(id: Long) = Unit
        override suspend fun resume(id: Long) = Unit
        override suspend fun archive(id: Long) = Unit
    }
}
