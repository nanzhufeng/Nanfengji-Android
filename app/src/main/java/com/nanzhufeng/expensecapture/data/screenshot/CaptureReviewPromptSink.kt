package com.nanzhufeng.expensecapture.data.screenshot

/** 截图最终裁决只通知需要复核；提示渠道不参与字段或订单判断。 */
interface CaptureReviewPromptSink {
    fun present(taskKey: String, issue: String?)

    /**
     * 智能模型已经给出完整草稿时，先让用户看见、能修改，再由同一复核写入路径自动确认。
     * 默认实现保持普通待核对行为，避免非 UI 渠道意外自动写账。
     */
    fun presentAutoCommit(taskKey: String, detail: String, delayMillis: Long) = present(taskKey, detail)
}
