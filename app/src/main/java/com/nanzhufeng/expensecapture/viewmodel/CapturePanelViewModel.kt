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
import com.nanzhufeng.expensecapture.domain.model.displayLabel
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
    return listOf(SourceType.ONE_SHOT_CAPTURE, SourceType.CSV, SourceType.IMAGE, SourceType.MANUAL)
        .mapNotNull(bySource::get)
}

private fun SourceType.recordMode(): String = when (this) {
    SourceType.ALIPAY, SourceType.WECHAT_PAY, SourceType.BANK_CARD, SourceType.CREDIT_CARD -> "通知读取 / CSV"
    SourceType.JD_BAITIAO, SourceType.MEITUAN_MONTHLY_PAY -> "消费计入，还款排除"
    SourceType.CSV, SourceType.XLSX -> "CSV / XLSX"
    SourceType.ONE_SHOT_CAPTURE -> "主动采集"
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
        SourceType.ONE_SHOT_CAPTURE,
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
    nowMillis: () -> Long = System::currentTimeMillis,
    maxRefreshIntervalMillis: Long = 60_000L,
    delayMillis: suspend (Long) -> Unit = { delay(it) }
): Flow<LocalDate> = flow {
    require(maxRefreshIntervalMillis >= 250L)
    while (true) {
        val now = Instant.ofEpochMilli(nowMillis()).atZone(zoneId)
        emit(now.toLocalDate())
        val nextDayStartMillis = now.toLocalDate()
            .plusDays(1)
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()
        val untilNextDay = (nextDayStartMillis - nowMillis()).coerceAtLeast(250L)
        delayMillis(minOf(untilNextDay, maxRefreshIntervalMillis))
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

    private val actions = LedgerActionRunner(viewModelScope)
    val actionResults = actions.results
    val pendingActions = actions.pending

    fun markNotificationSourceSettingsReturned(platform: NotificationSourcePlatform) {
        notificationSourceSetupRepository.markSettingsGuided(platform.name)
    }

    fun correctCategory(expenseId: Long, category: L1Category) {
        actions.run(expenseId) { mutations.correctCategory(expenseId, category) }
    }

    suspend fun saveExpense(draft: ExpenseEditorDraft): LedgerMutationResult =
        mutations.saveEditorDraft(draft)

    fun duplicateExpense(expenseId: Long) {
        actions.run(expenseId) { mutations.duplicate(expenseId) }
    }

    fun markRefund(expenseId: Long) {
        actions.run(expenseId) { mutations.markFullRefund(expenseId) }
    }

    fun deleteExpense(expenseId: Long) {
        actions.run(expenseId) { mutations.delete(expenseId) }
    }
}
