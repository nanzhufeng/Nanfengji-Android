package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nanzhufeng.expensecapture.data.notification.NotificationSourcePlatform
import com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetup
import com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupRepository
import com.nanzhufeng.expensecapture.data.repository.LedgerQueryRepository
import com.nanzhufeng.expensecapture.data.repository.LedgerSourceStatus
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationService
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CapturePanelUiState(
    val sourceStatuses: List<SourceStatus> = emptyList(),
    val notificationSourceSetups: List<NotificationSourceSetup> = emptyList()
)

data class SourceStatus(
    val source: SourceType,
    val label: String,
    val count: Int,
    val latestTimestamp: Long?,
    val mode: String
)

fun List<SourceStatus>.recordMethodStatuses(): List<SourceStatus> {
    val bySource = associateBy { it.source }
    return listOf(SourceType.CSV, SourceType.IMAGE, SourceType.MANUAL)
        .mapNotNull(bySource::get)
}

fun SourceType.displayLabel(): String = when (this) {
    SourceType.ALIPAY -> "支付宝"
    SourceType.WECHAT_PAY -> "微信"
    SourceType.BANK_CARD -> "银行卡"
    SourceType.CREDIT_CARD -> "信用卡"
    SourceType.JD_BAITIAO -> "京东白条"
    SourceType.MEITUAN_MONTHLY_PAY -> "美团"
    SourceType.TAOBAO -> "淘宝"
    SourceType.PINDUODUO -> "拼多多"
    SourceType.CSV, SourceType.XLSX -> "表格导入"
    SourceType.IMAGE -> "图片导入"
    SourceType.MANUAL -> "手动记账"
    SourceType.SUBSCRIPTION_PLAN -> "订阅计划"
    SourceType.UNKNOWN -> "未知来源"
}

private fun SourceType.recordMode(): String = when (this) {
    SourceType.ALIPAY, SourceType.WECHAT_PAY, SourceType.BANK_CARD, SourceType.CREDIT_CARD -> "通知读取 / CSV"
    SourceType.JD_BAITIAO, SourceType.MEITUAN_MONTHLY_PAY -> "消费计入，还款排除"
    SourceType.CSV, SourceType.XLSX -> "CSV / XLSX"
    SourceType.IMAGE -> "OCR 识别"
    SourceType.MANUAL -> "手动录入"
    SourceType.SUBSCRIPTION_PLAN -> "自动扣款计划"
    else -> "待识别"
}

private fun SourceType.statusGroup(): SourceType = if (this == SourceType.XLSX) SourceType.CSV else this

private fun buildSourceStatuses(rows: List<LedgerSourceStatus>): List<SourceStatus> {
    val grouped = rows.groupBy { it.source.statusGroup() }
    return listOf(
        SourceType.WECHAT_PAY,
        SourceType.ALIPAY,
        SourceType.BANK_CARD,
        SourceType.CREDIT_CARD,
        SourceType.JD_BAITIAO,
        SourceType.MEITUAN_MONTHLY_PAY,
        SourceType.CSV,
        SourceType.IMAGE,
        SourceType.MANUAL
    ).map { source ->
        val sourceRows = grouped[source].orEmpty()
        SourceStatus(
            source = source,
            label = source.displayLabel(),
            count = sourceRows.sumOf(LedgerSourceStatus::recordCount),
            latestTimestamp = sourceRows.mapNotNull(LedgerSourceStatus::latestTimestamp).maxOrNull(),
            mode = source.recordMode()
        )
    }
}

internal fun capturePanelUiStates(
    sourceStatuses: Flow<List<LedgerSourceStatus>>,
    notificationSourceSetups: Flow<List<NotificationSourceSetup>>
): Flow<CapturePanelUiState> = combine(sourceStatuses, notificationSourceSetups) { statuses, setups ->
    CapturePanelUiState(
        sourceStatuses = buildSourceStatuses(statuses),
        notificationSourceSetups = setups
    )
}

internal fun currentDateFlow(
    zoneId: ZoneId = ZoneId.systemDefault(),
    nowMillis: () -> Long = System::currentTimeMillis
): Flow<LocalDate> = flow {
    while (true) {
        val now = Instant.ofEpochMilli(nowMillis()).atZone(zoneId)
        emit(now.toLocalDate())
        val nextDayStartMillis = now.toLocalDate()
            .plusDays(1)
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
        delay((nextDayStartMillis - nowMillis()).coerceAtLeast(250L) + 50L)
    }
}.distinctUntilChanged()

class CapturePanelViewModel(
    repository: LedgerQueryRepository,
    private val mutations: LedgerMutationService,
    private val notificationSourceSetupRepository: NotificationSourceSetupRepository
) : ViewModel() {
    val uiState: StateFlow<CapturePanelUiState> = capturePanelUiStates(
        repository.observeSourceStatuses(),
        notificationSourceSetupRepository.observeSources()
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CapturePanelUiState())

    fun markNotificationSourceSettingsReturned(platform: NotificationSourcePlatform) {
        notificationSourceSetupRepository.markSettingsGuided(platform.name)
    }

    fun correctCategory(expenseId: Long, category: L1Category) {
        viewModelScope.launch { mutations.correctCategory(expenseId, category) }
    }

    suspend fun saveExpense(draft: ExpenseEditorDraft): LedgerMutationResult =
        mutations.saveEditorDraft(draft)

    fun duplicateExpense(expenseId: Long) {
        viewModelScope.launch { mutations.duplicate(expenseId) }
    }

    fun markRefund(expenseId: Long) {
        viewModelScope.launch { mutations.markFullRefund(expenseId) }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch { mutations.delete(expenseId) }
    }
}
