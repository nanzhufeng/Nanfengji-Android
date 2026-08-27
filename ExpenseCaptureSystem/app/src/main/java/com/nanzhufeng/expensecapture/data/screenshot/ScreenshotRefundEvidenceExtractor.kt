package com.nanzhufeng.expensecapture.data.screenshot

/** 退款状态只决定事件类型；截图本身仍按可见商户和金额进入账本。 */
internal object ScreenshotRefundEvidenceExtractor {
    fun isRefund(rawText: String): Boolean {
        val normalized = rawText.replace('費', '费').replace('計', '计')
        return listOf("退款成功", "退款完成", "退款已到账").any(normalized::contains)
    }
}
