package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import kotlin.math.roundToLong

/**
 * 从订单详情截图保留的 OCR 原文中提取可复核的订单线索。
 * 商户 OCR 只是订单内容的一部分，不能单独作为重复判定依据。
 */
internal data class ScreenshotOrderEvidence(
    val amountCents: Long,
    val platform: ScreenshotPlatform?,
    val orderId: String?,
    val itemCount: Int?,
    val deliveryAddress: String?,
    val journeySignature: String?,
    val productSignatures: Set<String>
) {
    companion object {
        fun from(rawText: String, event: ParsedExpenseEvent): ScreenshotOrderEvidence? =
            from(rawText, event.amount)

        fun from(rawText: String, amount: Double?): ScreenshotOrderEvidence? {
            val amountCents = amount?.times(100)?.roundToLong() ?: return null
            val lines = rawText.lines().map(String::trim).filter(String::isNotBlank)
            // OCR 经常把“订单编号”和数字拆成相邻两行；订单号仍优先于金额判重。
            val orderId = Regex(
                "(?:订单号|订单号码|订单编号|订单編号|交易单号|商户单号)[ \\t]*[:：]?[ \\t]*(?:\\r?\\n[ \\t]*)?" +
                    "([A-Za-z0-9][A-Za-z0-9 \\t-]{5,})"
            )
                .find(rawText)?.groupValues?.getOrNull(1)
                ?.replace(Regex("[ \\t]"), "")
            val itemCount = Regex("共\\s*(\\d+)\\s*件")
                .find(rawText)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val deliveryAddress = lines.firstNotNullOfOrNull { line ->
                Regex("(?:配送地址|收货地址|送达地址)\\s*[:：]?\\s*(.{4,80})")
                    .find(line)?.groupValues?.getOrNull(1)
                    ?.normalizeAddress()
                    ?.takeIf(String::isNotBlank)
            }
            val hasOrderPageStructure = rawText.contains("订单信息") &&
                rawText.contains("商品费") &&
                Regex("[合台][计計]").containsMatchIn(rawText)
            val journeySignature = ScreenshotRideOrderEvidenceExtractor.journeySignature(rawText)
            if (orderId == null && itemCount == null && !hasOrderPageStructure && journeySignature == null) return null
            return ScreenshotOrderEvidence(
                amountCents = amountCents,
                platform = platformOf(rawText),
                orderId = orderId,
                itemCount = itemCount,
                deliveryAddress = deliveryAddress,
                journeySignature = journeySignature,
                productSignatures = lines.mapNotNull { line -> line.toProductSignature() }.toSet()
            )
        }

        private fun String.toProductSignature(): String? {
            val source = trim()
            if (source.length !in 4..80 || source.endsWith('>') || source.endsWith('＞') || source.endsWith('〉')) return null
            if (ignoredProductSignatureLabels.any(source::contains)) return null
            if (currencyAmountPattern.containsMatchIn(source)) return null
            val normalized = source
                .lowercase()
                .filter { it.isLetterOrDigit() || it in '\u4e00'..'\u9fff' }
            return normalized.takeIf { it.length >= 6 }
        }

        private fun platformOf(rawText: String): ScreenshotPlatform? = when {
            rawText.contains("美团") -> ScreenshotPlatform.MEITUAN
            rawText.contains("支付宝") -> ScreenshotPlatform.ALIPAY
            rawText.contains("微信") -> ScreenshotPlatform.WECHAT_PAY
            rawText.contains("京东") || rawText.contains("白条") -> ScreenshotPlatform.JD
            rawText.contains("淘宝闪购") || rawText.contains("淘宝订单") -> ScreenshotPlatform.TAOBAO
            rawText.contains("拼多多") -> ScreenshotPlatform.PINDUODUO
            rawText.contains("滴滴") -> ScreenshotPlatform.DIDI
            rawText.contains("高德") || ScreenshotRideOrderEvidenceExtractor.isGaodeRidePage(rawText) ->
                ScreenshotPlatform.GAODE
            rawText.contains("中国银行") || rawText.contains("银行卡") -> ScreenshotPlatform.BANK_CARD
            else -> null
        }

        private fun String.normalizeAddress(): String =
            filter { it.isLetterOrDigit() || it in '\u4e00'..'\u9fff' }

        private val currencyAmountPattern = Regex("[¥￥Yy]\\s*\\d")
        private val ignoredProductSignatureLabels = listOf(
            "订单", "实付", "合计", "支付", "商品费用", "规格", "数量", "打包费", "配送费",
            "退货", "免运费", "保障", "会员", "感谢", "感謝", "再次光临", "再次光臨", "申请售后",
            "联系商家", "联系骑手", "更多", "展开商品", "专属权益", "本单已", "送达"
        )
    }
}
