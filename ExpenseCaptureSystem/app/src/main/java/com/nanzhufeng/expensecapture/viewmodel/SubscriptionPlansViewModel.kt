package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionPlanRepository
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionReconcileResult
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionSchedule
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class SubscriptionPlansUiState(
    val active: List<SubscriptionPlanEntity> = emptyList(),
    val paused: List<SubscriptionPlanEntity> = emptyList(),
    val nearestDueDate: LocalDate? = null,
    val message: String? = null,
    val saveResult: SubscriptionSaveResult? = null,
    val isSaving: Boolean = false
)

data class SubscriptionSaveResult(
    val draftPlanId: Long,
    val savedPlanId: Long,
    val createdExpenseIds: List<Long>,
    val nextDueDate: LocalDate
)

class SubscriptionPlansViewModel(
    private val repository: SubscriptionPlanRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val reconcile: suspend () -> SubscriptionReconcileResult = {
        SubscriptionReconcileResult(emptyList(), alreadyRecordedPeriods = 0, skippedPausedPlans = 0)
    },
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) : ViewModel() {
    private val _uiState = MutableStateFlow(SubscriptionPlansUiState())
    val uiState: StateFlow<SubscriptionPlansUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(dispatcher) {
            repository.observePlans().collectLatest { plans ->
                val today = LocalDate.now(clock)
                val active = plans.filterNot { it.paused }
                    .sortedBy { plan ->
                        SubscriptionSchedule.nextDueDate(
                            cadence = plan.cadence,
                            billingMonth = plan.billingMonth,
                            billingDay = plan.billingDay,
                            effectiveStart = LocalDate.ofEpochDay(plan.effectiveStartEpochDay),
                            today = today
                        )
                    }
                _uiState.value = _uiState.value.copy(
                    active = active,
                    paused = plans.filter { it.paused }.sortedBy { it.displayName },
                    nearestDueDate = active.firstOrNull()?.let { plan ->
                        SubscriptionSchedule.nextDueDate(
                            cadence = plan.cadence,
                            billingMonth = plan.billingMonth,
                            billingDay = plan.billingDay,
                            effectiveStart = LocalDate.ofEpochDay(plan.effectiveStartEpochDay),
                            today = today
                        )
                    }
                )
            }
        }
    }

    fun save(plan: SubscriptionPlanEntity) {
        viewModelScope.launch(dispatcher) {
            _uiState.value = _uiState.value.copy(isSaving = true, message = null, saveResult = null)
            _uiState.value = try {
                val savedPlanId = repository.save(plan)
                val reconcileResult = reconcile()
                val nextDueDate = SubscriptionSchedule.nextDueDate(
                    cadence = plan.cadence,
                    billingMonth = plan.billingMonth,
                    billingDay = plan.billingDay,
                    effectiveStart = LocalDate.ofEpochDay(plan.effectiveStartEpochDay),
                    today = LocalDate.now(clock)
                )
                val result = SubscriptionSaveResult(
                    draftPlanId = plan.id,
                    savedPlanId = savedPlanId,
                    createdExpenseIds = reconcileResult.createdExpenseIds,
                    nextDueDate = nextDueDate
                )
                _uiState.value.copy(
                    message = if (result.createdExpenseIds.isNotEmpty()) {
                        "计划已保存，已同步生成 ${result.createdExpenseIds.size} 条到期订阅流水。"
                    } else {
                        "计划已保存；下次扣款 ${nextDueDate.monthValue}月${nextDueDate.dayOfMonth}日，届时自动写入流水。"
                    },
                    saveResult = result,
                    isSaving = false
                )
            } catch (error: Exception) {
                _uiState.value.copy(message = error.message ?: "订阅计划操作失败", isSaving = false)
            }
        }
    }

    fun pause(id: Long) = launchAction("已暂停定期扣款") { repository.pause(id) }

    fun resume(id: Long) = launchAction("已恢复定期扣款", reconcileAfter = true) { repository.resume(id) }

    fun archive(id: Long) = launchAction("已归档定期扣款") { repository.archive(id) }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }

    private fun launchAction(
        successMessage: String,
        reconcileAfter: Boolean = false,
        action: suspend () -> Unit
    ) {
        viewModelScope.launch(dispatcher) {
            _uiState.value = _uiState.value.copy(
                message = try {
                    action()
                    if (reconcileAfter) reconcile()
                    successMessage
                } catch (error: Exception) {
                    error.message ?: "订阅计划操作失败"
                }
            )
        }
    }
}
