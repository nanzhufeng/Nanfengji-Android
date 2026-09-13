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

    private val pageText = Regex("^(?:客服|去申请|去领奖|号码保护|食无忧|安心权益|联系(?:卖家|商家|客服)|查看(?:物流|详情|订单)|申请售后|申请退款|再来一单|去评价|复制|收起|展开商品|订单(?:编号|号)|交易(?:单号|号)|物流(?:信息|单号)|收货(?:地址|人)|配送(?:信息|地址)|支付方式|实付款|合计|数量)(?:$|[\\s：:(（]|[0-9])")

    fun isReadable(value: String): Boolean {
        if (value.any { it == '\uFFFD' || it.isISOControl() && !it.isWhitespace() } ||
            "锟斤拷" in value || value.contains(Regex("(?:Ã.|Â.|â€){2,}"))) return false
        val letters = value.count(Char::isLetter)
        return letters >= 2 && value.count { it.isLetterOrDigit() } * 2 >= value.count { !it.isWhitespace() }
    }

    /** 文本模型的商品摘要至少要与原始证据有词语交集，不能用全无来源的名称覆盖订单。 */
    fun groundedInEvidence(value: String?, rawText: String): String {
        val item = compose(value)
        if (item.isBlank()) return ""
        fun compact(text: String) = text.lowercase().filter(Char::isLetterOrDigit)
        val evidence = compact(rawText)
        val normalized = compact(item)
        return item.takeIf {
            normalized.length >= 2 && normalized.windowed(2).any { token ->
                token.any(Char::isLetter) && token in evidence
            }
        }.orEmpty()
    }

    fun compose(productOrService: String?, foreignFaceValue: String? = null): String {
        val item = productOrService?.trim().orEmpty()
        if (item.isBlank() || item in genericPageWords || !isReadable(item) ||
            pageText.containsMatchIn(item)) return ""
        val faceValue = foreignFaceValue
            ?.trim()
            ?.takeIf { it.matches(Regex("\\d+(?:\\.\\d{1,2})?美元")) }
        return faceValue?.let { "$item（$it）" } ?: item
    }

    /**
     * 订单页的“商品说明／缴费说明”是面向用户的结构化服务事实，优先于整页 OCR 猜测。
     * 清除字段前缀、充值动作与交易号，避免把内部流水号写进账本备注。
     */
    fun fromStructuredProductHints(productHints: List<String>): String = productHints
        .asSequence()
        .map(::normalizeStructuredProductHint)
        .map { compose(it) }
        .firstOrNull(String::isNotBlank)
        .orEmpty()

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

    private fun normalizeStructuredProductHint(value: String): String = value
        .replace('：', ':')
        .replace(Regex("^(?:商品说明|商品|缴费说明)\\s*:?\\s*"), "")
        .replace(Regex("^充值\\s*:\\s*"), "")
        .replace(Regex("[，,;；]\\s*(?:(?:业务)?交易号|订单号)\\s*:.*$"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
}
