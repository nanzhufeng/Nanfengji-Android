package com.nanzhufeng.expensecapture.domain.capture.review

/**
 * 待核对页的编辑入口由原始待办事实决定，不能因 UI 的推荐预填变完整而把编辑区藏掉。
 */
internal object CaptureReviewEditingPolicy {
    fun statusMessage(
        case: CaptureReviewCase,
        currentDraft: CaptureReviewDraft,
        catalog: com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
    ): String {
        val missing = currentDraft.missingRequiredFields(catalog)
        if (missing.isNotEmpty()) return "请补充或修正：${missing.joinToString("、", transform = ::captureReviewFieldLabel)}。已识别的信息已保留。"
        return if (case.reasonCode == CaptureReviewIssueCode.MODEL_FAILURE ||
            case.issues.any { it.code == CaptureReviewIssueCode.MODEL_FAILURE } ||
            case.reasonCode in setOf(CaptureReviewIssueCode.MISSING_AMOUNT, CaptureReviewIssueCode.MISSING_MERCHANT)) {
            "当前信息已齐全，请核对后确认录入。"
        } else case.reasonMessage
    }

    fun shouldShowEditor(
        storedDraft: CaptureReviewDraft,
        prefilledDraft: CaptureReviewDraft,
        hasMultipleCandidates: Boolean
    ): Boolean = !storedDraft.canConfirmDirectly ||
        storedDraft != prefilledDraft ||
        hasMultipleCandidates

    fun shouldSubmitEditedDraft(
        storedDraft: CaptureReviewDraft,
        prefilledDraft: CaptureReviewDraft,
        editing: Boolean
    ): Boolean = editing || storedDraft != prefilledDraft
}

fun captureReviewFieldLabel(field: String): String = when (field) {
    "merchant" -> "商户"
    "amount" -> "金额"
    "category" -> "分类"
    "timestamp" -> "交易时间"
    "eventType" -> "收支类型"
    else -> field
}
