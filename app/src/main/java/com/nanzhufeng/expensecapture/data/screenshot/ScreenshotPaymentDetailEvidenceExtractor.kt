package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.Region

/**
 * 支付宝等账单详情常将商户和负号金额拆成多行。
 * 该提取器只接受页面直接可见的唯一证据，供所有截图入口复用。
 */
internal object ScreenshotPaymentDetailEvidenceExtractor {
    fun extract(rawText: String, capturedAt: Long): ScreenshotEvidenceContribution? {
        val signedAmounts = Regex(
            "(?m)(?:^|\\n)\\s*[-−–—]\\s*[¥￥]?\\s*" +
                "((?:\\d{1,3}(?:[,，]\\d{3})+|\\d+)(?:[.．]\\d{1,2}))\\s*(?=\\n|$)"
        ).findAll(rawText)
            .mapNotNull { it.groupValues.getOrNull(1)?.parsePaymentAmount() }
        val labeledAmounts = Regex(
            "(?:支付金额|付款金额|交易金额|实付)\\s*[:：]?\\s*[¥￥]?\\s*" +
                "((?:\\d{1,3}(?:[,，]\\d{3})+|\\d+)(?:[.．]\\d{1,2}))"
        ).findAll(rawText)
            .mapNotNull { it.groupValues.getOrNull(1)?.parsePaymentAmount() }
        val amounts = (signedAmounts + labeledAmounts).distinct().toList()
        if (amounts.size != 1) return null

        val explicitMerchants = Regex(
            "(?m)^[ \\t|｜]*(?:商[户戶]全称|收款方(?:全称)?|商[户戶](?!单号))[ \\t]*(?:[:：|｜][ \\t]*)?([^\\n|｜]{2,48})$"
        )
            .findAll(rawText)
            .mapNotNull { it.groupValues.getOrNull(1)?.cleanPaymentMerchant() }
        val amountAdjacentMerchants = Regex(
            "(?m)^\\s*([^\\n]{2,48})\\s*\\n\\s*[-−–—]\\s*[¥￥]?\\s*" +
                "(?:\\d{1,3}(?:[,，]\\d{3})+|\\d+)(?:[.．]\\d{1,2})\\s*$"
        ).findAll(rawText)
            .mapNotNull { it.groupValues.getOrNull(1)?.cleanPaymentMerchant() }
        val qrRecipientMerchants = Regex(
            "(?m)^\\s*扫(?:二维码)?付款\\s*[-−–—]?\\s*给\\s*([^\\n]{1,48})$"
        ).findAll(rawText)
            .mapNotNull { match ->
                match.groupValues.getOrNull(1)
                    ?.cleanPaymentMerchant()
                    ?.takeUnless { it.isOcrPlaceholderMerchant() }
                    ?: "扫码付款"
            }
        val merchants = (
            (explicitMerchants + amountAdjacentMerchants).filter { it.isInstitutionMerchant() } +
                qrRecipientMerchants
            )
            .distinct()
            .toList()
        if (merchants.size != 1) return null

        val amount = amounts.single()
        val merchant = merchants.single()
        val source = ScreenshotContributionSource.PAYMENT_DETAIL
        val timestamp = rawText.extractScreenshotTransactionTimestamp(capturedAt)
        val productHints = Regex(
            "(?m)^[ \\t|｜]*(?:商品说明|商品|缴费说明)(?!费用)[ \\t]*(?:[:：|｜][ \\t]*)?([^\\n|｜]{2,80})$"
        ).findAll(rawText)
            .mapNotNull { it.groupValues.getOrNull(1)?.trim()?.takeIf(String::isNotBlank) }
            .distinct()
            .toList()
        return ScreenshotEvidenceContribution(
            fields = buildList {
                add(ScreenshotFieldContribution.Merchant(merchant, source, -10, listOf(merchant)))
                add(ScreenshotFieldContribution.SettlementAmount(amount, source, -10, amounts.map(Double::toString)))
                add(
                    ScreenshotFieldContribution.Timestamp(
                        timestamp.epochMillis,
                        timestamp.source,
                        source,
                        -10,
                        emptyList()
                    )
                )
                productHints.forEach { product ->
                    add(ScreenshotFieldContribution.ProductHint(product, source, -10, listOf(product)))
                }
                add(
                    ScreenshotFieldContribution.EventTypeValue(
                        if (rawText.isStoredValuePurchase() || rawText.isTransferRecord()) {
                            EventType.TRANSFER
                        } else {
                            EventType.EXPENSE
                        },
                        source,
                        -10,
                        emptyList()
                    )
                )
                add(
                    ScreenshotFieldContribution.RegionValue(
                        rawText.settlementRegion(),
                        source,
                        -10,
                        emptyList()
                    )
                )
                paymentPlatform(rawText)?.let { platform ->
                    add(ScreenshotFieldContribution.Platform(platform, source, -10, listOf(platform.name)))
                }
            }
        )
    }

    private fun paymentPlatform(rawText: String): ScreenshotPlatform? = when {
        rawText.contains("支付宝") || rawText.contains("花呗") -> ScreenshotPlatform.ALIPAY
        rawText.contains("微信支付") || rawText.contains("财付通") -> ScreenshotPlatform.WECHAT_PAY
        rawText.contains("白条") || rawText.contains("京东") -> ScreenshotPlatform.JD
        rawText.contains("银行卡") || rawText.contains("信用卡") -> ScreenshotPlatform.BANK_CARD
        else -> null
    }

    private fun String.isInstitutionMerchant(): Boolean =
        length in 2..48 &&
            (listOf("公司", "商户", "供电", "燃气", "物业", "超市", "餐厅", "餐馆", "咖啡", "奶茶", "酒店", "宾馆", "影院", "医院", "学校", "平台", "门店")
                .any(::contains) || Regex("(?i)\\b(?:shop|store|market|services?|inc|ltd)\\b").containsMatchIn(this))

    private fun String.cleanPaymentMerchant(): String? = trim()
        .trim('|', '｜')
        .trim()
        .replace("料技集团", "科技集团")
        .takeIf(String::isNotBlank)

    private fun String.parsePaymentAmount(): Double? = replace('．', '.')
        .replace(",", "")
        .replace("，", "")
        .toDoubleOrNull()

    private fun String.isOcrPlaceholderMerchant(): Boolean =
        all { char -> !char.isLetterOrDigit() && char !in '\u4e00'..'\u9fff' }

    private fun String.isStoredValuePurchase(): Boolean =
        listOf("Gift Card", "GiftCard", "礼品卡", "充值卡", "储值卡").any { contains(it, ignoreCase = true) }

    /** 商品面值不是支付币种；优先按实际结算金额旁的币种裁决。 */
    private fun String.settlementRegion(): Region = when {
        contains("人民币") || contains("元(") || contains("元（") || contains('¥') || contains('￥') -> Region.CN
        contains('$') || contains("美元") -> Region.US
        else -> Region.CN
    }

    private fun String.isTransferRecord(): Boolean =
        contains("转账时间") ||
            contains("转账单号") ||
            contains("二维码收款") ||
            contains("发起群收款")

}

internal fun String.hasSpecificConsumptionContent(): Boolean =
    listOf("商品费用", "餐饮", "外卖", "奶茶", "饮品", "咖啡", "打车", "出行", "超市", "电影", "话费", "水电", "电费", "水费", "燃气", "缴费", "住宿", "Gift Card", "GiftCard", "礼品卡", "充值卡")
        .any(::contains)
