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
    val ledgerNote: String = rawText,
    /** 模型截图草稿的分类在保存时不得被本地规则覆盖。 */
    val modelAuthoritative: Boolean = false,
    /** User confirmation is authoritative and must not run automatic preference scans again. */
    val manuallyConfirmed: Boolean = false,
    /** 原图中与 [merchant] 指向同一交易主体的别名；不作为账本展示字段。 */
    val merchantAliases: List<String> = emptyList(),
    /** 已确定的最终备注。null 保留旧入口兼容；空串表示明确清空。 */
    val userRemark: String? = null,
    val currencyCode: String = com.nanzhufeng.expensecapture.domain.finance.Money.currencyCode(region)
) {
    val includedInSpending: Boolean = eventType.includedInSpending
}
