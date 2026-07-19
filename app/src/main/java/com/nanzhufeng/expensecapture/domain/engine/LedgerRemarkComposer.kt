package com.nanzhufeng.expensecapture.domain.engine

/** 生成账本中可直接展示的商品、服务或必要用途备注。 */
object LedgerRemarkComposer {
    private val genericPageWords = setOf(
        "商品费用",
        "实付款",
        "账单详情",
        "全部账单",
        "支付方式",
        "订单信息",
        "消费提醒",
        "点击查看"
    )

    fun compose(productOrService: String?, foreignFaceValue: String? = null): String {
        val item = productOrService?.trim().orEmpty()
        if (item.isBlank() || item in genericPageWords) return ""
        val faceValue = foreignFaceValue
            ?.trim()
            ?.takeIf { it.matches(Regex("\\d+(?:\\.\\d{1,2})?美元")) }
        return faceValue?.let { "$item（$it）" } ?: item
    }

    fun fromOcrEvidence(rawText: String): String {
        val productOrService = when {
            rawText.contains("Apple Gift Card", ignoreCase = true) -> "Apple Gift Card"
            rawText.contains("Gift Card", ignoreCase = true) || rawText.contains("GiftCard", ignoreCase = true) -> "Gift Card"
            rawText.contains("水电") || rawText.contains("电费") || rawText.contains("水费") -> "水电缴费"
            rawText.contains("话费") -> "话费充值"
            rawText.contains("打车") || rawText.contains("实时单") -> "打车行程"
            else -> null
        }
        val faceValue = Regex("(\\d+(?:[.．]\\d{1,2})?)\\s*美元")
            .find(rawText)
            ?.groupValues
            ?.getOrNull(1)
            ?.replace('．', '.')
            ?.let { "${it}美元" }
        return compose(productOrService, faceValue)
    }
}
