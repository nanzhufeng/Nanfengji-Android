package com.nanzhufeng.expensecapture.data.subscription

import com.nanzhufeng.expensecapture.data.db.SubscriptionDao
import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionSchedule
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class SubscriptionPlanRepositoryImpl(
    private val subscriptionDao: SubscriptionDao,
    private val clock: Clock = Clock.systemDefaultZone()
) : SubscriptionPlanRepository {
    override fun observePlans(): Flow<List<SubscriptionPlanEntity>> = subscriptionDao.observePlans()

    override suspend fun save(plan: SubscriptionPlanEntity): Long {
        val today = LocalDate.now(clock)
        val merchant = plan.merchant.trim()
        require(merchant.isNotBlank()) { "请输入商家或平台" }
        require(plan.amount.isFinite() && plan.amount > 0.0) { "金额必须大于 0" }
        require(plan.l1Category != com.nanzhufeng.expensecapture.domain.model.L1Category.INCOME) { "订阅计划只能选择支出分类" }
        SubscriptionSchedule.nextDueDate(
            cadence = plan.cadence,
            billingMonth = plan.billingMonth,
            billingDay = plan.billingDay,
            effectiveStart = LocalDate.ofEpochDay(plan.effectiveStartEpochDay),
            today = today
        )
        val now = clock.millis()
        val saved = plan.copy(
            planKey = plan.planKey.ifBlank { UUID.randomUUID().toString() },
            displayName = merchant,
            merchant = merchant,
            normalizedMerchant = MerchantNormalizer.normalize(merchant),
            note = plan.note.trim(),
            updatedAt = now
        )
        return if (saved.id == 0L) {
            subscriptionDao.insertPlan(saved.copy(createdAt = now))
        } else {
            subscriptionDao.updatePlan(saved)
            saved.id
        }
    }

    override suspend fun pause(id: Long) {
        val plan = checkNotNull(subscriptionDao.findPlanById(id)) { "订阅计划不存在" }
        subscriptionDao.updatePauseState(id, true, plan.effectiveStartEpochDay, clock.millis())
    }

    override suspend fun resume(id: Long) {
        checkNotNull(subscriptionDao.findPlanById(id)) { "订阅计划不存在" }
        subscriptionDao.updatePauseState(id, false, LocalDate.now(clock).toEpochDay(), clock.millis())
    }

    override suspend fun archive(id: Long) {
        checkNotNull(subscriptionDao.findPlanById(id)) { "订阅计划不存在" }
        subscriptionDao.archivePlan(id, clock.millis())
    }
}
