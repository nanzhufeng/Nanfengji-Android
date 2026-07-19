package com.nanzhufeng.expensecapture.data.screenshot

/** 截图最终裁决只通知需要复核；提示渠道不参与字段或订单判断。 */
fun interface CaptureReviewPromptSink {
    fun present(taskKey: String, issue: String?)
}
