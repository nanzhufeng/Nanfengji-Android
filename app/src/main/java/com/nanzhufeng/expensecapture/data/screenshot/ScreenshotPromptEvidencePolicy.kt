package com.nanzhufeng.expensecapture.data.screenshot

/**
 * 只决定“这是否像一张值得及时反馈的订单页”，不决定平台、字段或是否入账。
 *
 * 配送中的订单常常还没有展示实付金额。首提示因此按不同页面角色的交叉印证启动，
 * 最终写账仍由完整 OCR 与 ScreenshotAnalysisEngine 的严格裁决负责。
 */
internal object ScreenshotPromptEvidencePolicy {
    fun hasCorroboratedOrderRoles(rawText: String): Boolean {
        val text = rawText.normalizePromptText()
        val hasLifecycle = lifecycleSignals.any(text::contains) ||
            lifecyclePatterns.any { pattern -> pattern.containsMatchIn(text) }
        if (!hasLifecycle) return false

        val supportingRoles = listOf(
            actionSignals.any(text::contains),
            fulfillmentSignals.any(text::contains) ||
                fulfillmentPatterns.any { pattern -> pattern.containsMatchIn(text) },
            commerceSignals.any(text::contains),
            platformSignals.any(text::contains)
        ).count { it }

        return supportingRoles >= MIN_SUPPORTING_ROLES
    }

    private fun String.normalizePromptText(): String = replace('騎', '骑')
        .replace('聯', '联')
        .replace('繫', '系')
        .replace('預', '预')
        .replace('訂', '订')
        .replace('單', '单')
        .replace('費', '费')
        .replace('計', '计')
        .replace(Regex("\\s+"), "")

    private const val MIN_SUPPORTING_ROLES = 2

    private val lifecycleSignals = listOf(
        "商家正在备餐",
        "商家已出餐",
        "订单助手",
        "订单配送中",
        "订单待取餐",
        "订单已完成",
        "交易成功",
        "支付成功",
        "退款成功"
    )
    private val lifecyclePatterns = listOf(
        Regex("骑[士手].{0,10}(?:赶往商家|配送中|取餐|送达)"),
        Regex("(?:待|正在|已)(?:备餐|出餐|取餐|配送|送达)")
    )
    private val actionSignals = listOf(
        "改订单信息",
        "修改订单",
        "联系商家",
        "联系骑士",
        "联系骑手",
        "催单",
        "取消订单",
        "申请退款",
        "查看订单",
        "订单详情"
    )
    private val fulfillmentSignals = listOf(
        "预计送达",
        "预计到达",
        "送至",
        "配送服务",
        "距商家",
        "取餐码",
        "收货地址"
    )
    private val fulfillmentPatterns = listOf(
        Regex("预计\\d{1,2}[:：]\\d{2}[-至~～]\\d{1,2}[:：]\\d{2}"),
        Regex("距商家\\d+(?:米|m|km|公里)")
    )
    private val commerceSignals = listOf(
        "商品费用",
        "价格明细",
        "实付",
        "合计",
        "订单号",
        "付款方式",
        "支付方式"
    )
    private val platformSignals = listOf(
        "美团外卖",
        "淘宝闪购",
        "饿了么",
        "京东",
        "拼多多",
        "抖音商城",
        "高德打车",
        "滴滴出行"
    )
}
