package com.nanzhufeng.expensecapture.data.screenshot

/**
 * 只决定“这是否像一张值得及时反馈的订单页”，不决定平台、字段或是否入账。
 *
 * 配送中的订单常常还没有展示实付金额。首提示因此按不同页面角色的交叉印证启动，
 * 最终写账仍由完整 OCR 与 ScreenshotAnalysisEngine 的严格裁决负责。
 */
internal object ScreenshotPromptEvidencePolicy {
    /** 来源应用已通过后仍须识别交易页面结构；金额、支付词或平台名称不单独放行。 */
    fun isBillingPage(rawText: String): Boolean {
        val text = rawText.replace('單', '单').replace('賬', '账').replace('詳', '详')
            .replace('額', '额').replace('費', '费').replace('計', '计')
        val lines = text.lineSequence().map(String::trim).filter(String::isNotBlank).toList()
        if (lines.isEmpty()) return false
        // 聊天输入区、商品购买区说明当前页面不是订单/账单；不把对话里的交易文字当页面。
        if (lines.any { it in setOf("发送", "按住 说话", "按住说话", "聊天详情", "加入购物车", "立即购买") }) return false
        val heading = lines.take(12).any { billingHeading.matches(it.replace(" ", "")) }
        if (!heading) {
            // 配送详情有时没有固定标题，必须由履约、生命周期和订单操作共同证明。
            val roles = ScreenshotTransactionRoleClassifier.classify(text)
            return roles.has(ScreenshotTransactionRole.LIFECYCLE) &&
                roles.has(ScreenshotTransactionRole.FULFILLMENT) &&
                roles.has(ScreenshotTransactionRole.ACTION) && hasCorroboratedOrderRoles(text)
        }
        if (hasCorroboratedOrderRoles(text)) return true
        val hasMoney = Regex("[¥￥]\\s*[-+−]?\\s*\\d+|[-+−]\\s*\\d+\\.\\d{2}|\\d+\\.\\d{2}\\s*元").containsMatchIn(text)
        val detailFields = listOf("交易时间", "交易日期", "交易类型", "交易摘要", "收款方", "对方户名", "对方账户", "付款方式", "支付方式", "交易单号", "订单号")
            .count(text::contains)
        return hasMoney && detailFields >= 2
    }

    private val billingHeading = Regex("[<‹〈返回]{0,4}(?:账单(?:详情)?|我的账单|交易(?:详情|明细)|收支明细|账户明细|电子回单|订单(?:详情|信息|已送达|已完成|配送中)|支付(?:详情|成功)|付款(?:详情|成功)|收款成功|转账(?:详情|成功)|退款(?:详情|成功)|还款详情|行程(?:详情|结束)|费用详情|商家正在备餐|商家已出餐|已送达|已完成)[>›〉…！!]{0,3}")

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
