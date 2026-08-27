package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.evidence.EvidenceStorageSummary

const val evidenceStorageClearConfirmationText =
    "流水和 OCR 保留，以后完整备份不再包含这些原图。"

data class EvidenceStorageManagementUiState(
    val summary: EvidenceStorageSummary = EvidenceStorageSummary(),
    val clearableAssetIds: List<String> = emptyList(),
    val clearableCount: Int = 0,
    val clearableBytes: Long = 0L,
    val isLoading: Boolean = false,
    val isClearing: Boolean = false,
    val showConfirmation: Boolean = false,
    val resultMessage: String = ""
) {
    val busy: Boolean get() = isLoading || isClearing
    val canRequestClear: Boolean get() = !busy && clearableCount > 0
}
