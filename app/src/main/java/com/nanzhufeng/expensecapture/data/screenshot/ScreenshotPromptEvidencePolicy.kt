package com.nanzhufeng.expensecapture.data.screenshot

/**
 * 只决定“这是否像一张值得及时反馈的订单页”，不决定平台、字段或是否入账。
 *
 * 配送中的订单常常还没有展示实付金额。首提示因此按不同页面角色的交叉印证启动，
 * 最终写账仍由完整 OCR 与 ScreenshotAnalysisEngine 的严格裁决负责。
 */
internal object ScreenshotPromptEvidencePolicy {
    fun hasCorroboratedOrderRoles(rawText: String): Boolean {
        val evidence = ScreenshotTransactionRoleClassifier.classify(rawText)
        val supportingRoles = evidence.roles - ScreenshotTransactionRole.LIFECYCLE
        val hasTransactionField = evidence.has(ScreenshotTransactionRole.MERCHANT) ||
            evidence.has(ScreenshotTransactionRole.SETTLEMENT) ||
            evidence.has(ScreenshotTransactionRole.FULFILLMENT)

        return when {
            !hasTransactionField -> false
            evidence.has(ScreenshotTransactionRole.LIFECYCLE) -> supportingRoles.size >= 2
            evidence.has(ScreenshotTransactionRole.ORDER_IDENTITY) -> supportingRoles.size >= 3
            else -> setOf(
                ScreenshotTransactionRole.MERCHANT,
                ScreenshotTransactionRole.SETTLEMENT,
                ScreenshotTransactionRole.PAYMENT_METHOD
            ).all(evidence::has)
        }
    }
}
