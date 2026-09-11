package com.nanzhufeng.expensecapture.domain.capture.review

/**
 * 待核对页的编辑入口由原始待办事实决定，不能因 UI 的推荐预填变完整而把编辑区藏掉。
 */
internal object CaptureReviewEditingPolicy {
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
