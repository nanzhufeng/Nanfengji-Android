package com.nanzhufeng.expensecapture.domain.model

data class ParsedExpenseEvent(
    val amount: Double,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val l1Category: L1Category,
    val l2Category: String = "",
    val region: Region,
    val timestamp: Long,
    val sourceType: SourceType,
    val eventType: EventType,
    val confidence: Double,
    /** 面向账本的简短备注；原始 OCR 仍由 rawText 和证据层保留。 */
    val ledgerNote: String = rawText
) {
    val includedInSpending: Boolean = eventType.includedInSpending
}
