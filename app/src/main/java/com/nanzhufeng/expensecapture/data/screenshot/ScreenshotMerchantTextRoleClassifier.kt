package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer

/**
 * 商家候选生成前的统一文本角色所有者。
 *
 * OCR 是否插入空格、竖线或箭头只能改变排版，不能把履约、营销、地址或支付字段
 * 重新解释为商家。位置与多路 OCR 支持只在 [POTENTIAL_MERCHANT] 角色内生效。
 */
internal object ScreenshotMerchantTextRoleClassifier {
    fun classify(rawText: String): MerchantTextRole {
        val normalized = normalize(rawText)
        val compact = normalized.replace(layoutSeparatorPattern, "")
        val value = compact.trimEnd(*trailingNavigationCharacters)
        return when {
            value.isBlank() || !com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposer.isReadable(value) -> MerchantTextRole.NON_MERCHANT
            value.isOnlyPageActions() -> MerchantTextRole.PAGE_ACTION
            workflowStatusPattern.containsMatchIn(value) -> MerchantTextRole.WORKFLOW_STATUS
            value in setOf("食无忧", "号码保护", "安心权益") || value.isServicePromise() -> MerchantTextRole.SERVICE_PROMISE
            value.isPromotionOrBenefit() -> MerchantTextRole.PROMOTION_OR_BENEFIT
            value.isAddressOrContact() -> MerchantTextRole.ADDRESS_OR_CONTACT
            value.isPaymentField() -> MerchantTextRole.PAYMENT_FIELD
            value in platformOnlyLabels -> MerchantTextRole.PLATFORM_ONLY
            value.isOrderMetadata() -> MerchantTextRole.ORDER_METADATA
            value.isCourtesyOrRecommendation() -> MerchantTextRole.NON_MERCHANT
            else -> MerchantTextRole.POTENTIAL_MERCHANT
        }
    }

    fun canBecomeMerchant(rawText: String): Boolean =
        classify(rawText) == MerchantTextRole.POTENTIAL_MERCHANT

    /**
     * 所有最终裁决和旧待核对读取都使用同一候选出口，避免某个适配器或旧记录绕过
     * 文本角色过滤。这里只排除非商家角色和合并同一规范商家，不会在两个真实商家
     * 之间替用户选择。
     */
    fun distinctEligibleCandidates(rawValues: Iterable<String>): List<String> =
        rawValues.asSequence()
            .map(::cleanCandidateValue)
            .filter(String::isNotBlank)
            .filter(::canBecomeMerchant)
            .groupBy(MerchantNormalizer::normalize)
            .filterKeys(String::isNotBlank)
            .values
            .map(List<String>::first)
            .toList()

    private fun cleanCandidateValue(rawValue: String): String = rawValue
        .trim()
        .replace(merchantLabelPrefix, "")
        .trim()

    private fun String.isOnlyPageActions(): Boolean {
        var remainder = this
        var matched = false
        pageActionLabels.forEach { label ->
            if (remainder.contains(label)) {
                remainder = remainder.replace(label, "")
                matched = true
            }
        }
        remainder = remainder.trim(*actionSeparatorCharacters)
        return matched && remainder.isBlank()
    }

    private fun String.isServicePromise(): Boolean {
        val hasServiceHeading = startsWith("服务") || startsWith("保障")
        val hasOutcome = serviceOutcomeLabels.any(::contains)
        return hasServiceHeading && hasOutcome
    }

    private fun String.isPromotionOrBenefit(): Boolean =
        promotionLabels.any(::contains) ||
            (contains("红包") && promotionActionLabels.any(::contains)) ||
            promotionPattern.containsMatchIn(this)

    private fun String.isAddressOrContact(): Boolean =
        addressLabels.any(::contains) ||
            startsWith("送至") ||
            phonePattern.containsMatchIn(this) ||
            (contains("楼") && (contains("单元") || contains("室")))

    private fun String.isPaymentField(): Boolean =
        paymentLabels.any(::contains) ||
            (paymentToolLabels.any(::contains) && paymentActionLabels.any(::contains))

    private fun String.isOrderMetadata(): Boolean =
        orderMetadataLabels.any { label -> startsWith(label) } ||
            orderMetadataContainsLabels.any(::contains) ||
            orderCountPattern.matches(this)

    private fun String.isCourtesyOrRecommendation(): Boolean =
        courtesyLabels.any(::contains) ||
            recommendationLabels.any(::contains) ||
            returnPolicyLabels.any(::contains)

    private fun normalize(value: String): String = value
        .replace('費', '费')
        .replace('計', '计')
        .trim()

    private val layoutSeparatorPattern = Regex("""[\s|｜]+""")
    private val merchantLabelPrefix = Regex("^(?:商户全称|商家|收款方|商户)\\s*[:：]?\\s*")
    private val trailingNavigationCharacters = charArrayOf('>', '＞', '〉', '<', '＜', '‹', '⌄', '∨', 'v', 'V', '^', '︿', '⌃', 'へ', '。')
    private val actionSeparatorCharacters = trailingNavigationCharacters + charArrayOf(',', '，', '·', '•', '/')

    private val pageActionLabels = listOf(
        "点击展开", "点击收起", "展开更多", "展开详情", "展开商品", "收起更多", "收起详情", "收起商品",
        "查看权益", "查看详情", "查看订单", "查看物流", "查看全部", "申请退款", "联系商家", "再来一单",
        "去评价", "修改", "设置", "复制", "催单", "取消订单", "开发票", "改订单信息", "立即领取",
        "进入店铺", "进入商家", "进店", "展开", "收起", "客服", "联系卖家", "去申请", "去领奖", "查看评价"
    )
    private val workflowStatusPattern = Regex(
        "(?:正在(?:备餐|备货|拣货|打包|制作|出餐|配送|送货|派送)|[已己](?:开启|关闭|接单|完成|送达|取消|退款)|服务中|(?:骑士|骑手).{0,8}(?:赶往|取货|送货|配送|派送|送达))"
    )
    private val serviceOutcomeLabels = listOf("免单", "送达赔", "配送赔", "赔付", "可叠加红包")
    private val promotionLabels = listOf("外卖红包", "免单卡", "神券包", "集点返红包", "用户专享")
    private val promotionActionLabels = listOf("返", "领取", "叠加", "可用")
    private val promotionPattern = Regex("""(?:下|购)\d+单.*返\d*(?:元)?""")
    private val addressLabels = listOf(
        "收货信息", "收货地址", "配送地址", "送达地址", "取餐地址", "联系人", "联系电话", "订购人电话"
    )
    private val phonePattern = Regex("""(?<!\d)1[3-9]\d{9}(?!\d)""")
    private val paymentLabels = listOf("支付方式", "付款方式", "付款渠道", "退款方式")
    private val paymentToolLabels = listOf("支付宝", "微信支付", "花呗", "白条", "信用卡", "银行卡", "零钱", "财付通")
    private val paymentActionLabels = listOf("支付", "付款", "免密")
    private val platformOnlyLabels = setOf("淘宝闪购", "淘宝", "美团", "京东", "拼多多", "支付宝", "微信支付")
    private val orderMetadataLabels = listOf(
        "订单", "价格明细", "商品费用", "商品总额", "总优惠", "实付款", "实付", "合计",
        "发票", "配送骑士", "配送信息", "下单时间", "送达时间", "支付时间", "商品说明"
    )
    private val orderMetadataContainsLabels = listOf("蜂鸟准时达", "预计送达", "期待时间")
    private val orderCountPattern = Regex("^(?:共|合计)\\s*\\d+\\s*(?:件|个|份|项|单)$")
    private val courtesyLabels = listOf(
        "感谢您", "感謝您", "感谢你", "感謝你", "对美团的信任", "再次光临", "再次光臨", "期待再次"
    )
    private val recommendationLabels = listOf("猜你喜欢", "好物推荐", "为你推荐", "进入商家粉丝群", "进商家粉丝群")
    private val returnPolicyLabels = listOf("退货", "免运费")
}

internal enum class MerchantTextRole {
    POTENTIAL_MERCHANT,
    PAGE_ACTION,
    WORKFLOW_STATUS,
    SERVICE_PROMISE,
    PROMOTION_OR_BENEFIT,
    ADDRESS_OR_CONTACT,
    PAYMENT_FIELD,
    PLATFORM_ONLY,
    ORDER_METADATA,
    NON_MERCHANT
}
