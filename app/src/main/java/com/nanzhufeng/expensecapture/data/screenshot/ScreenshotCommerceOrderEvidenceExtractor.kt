package com.nanzhufeng.expensecapture.data.screenshot

/** 京东与商城订单页的严格字段提取，供统一截图分析与备注生成共同调用。 */
internal object ScreenshotCommerceOrderEvidenceExtractor {
    fun extract(rawText: String, capturedAt: Long): ScreenshotEvidenceContribution? =
        extractJdOrder(rawText, capturedAt)
            ?: extractMarketplaceOrder(rawText, capturedAt)
            ?: extractCompletedRechargeOrder(rawText, capturedAt)

    fun isJdOrderPage(rawText: String): Boolean {
        val normalized = rawText.normalizeLabels()
        return normalized.contains("京东") &&
            normalized.contains("实付款") &&
            normalized.contains("订单编号") &&
            Regex("支付[方万]式").containsMatchIn(normalized) &&
            Regex("(?:合计|台计)\\s*[¥￥]\\s*\\d+(?:[.．]\\d{1,2})?").containsMatchIn(normalized)
    }

    fun isMarketplaceOrderPage(rawText: String): Boolean {
        val normalized = rawText.normalizeLabels()
        return normalized.contains("实付款") &&
            normalized.contains("官方旗舰店") &&
            Regex("订单(?:编号|編号|号)").containsMatchIn(normalized)
    }

    fun jdProduct(rawText: String): String? {
        val lines = rawText.lines().map(String::trim).filter(String::isNotBlank)
        val merchantIndex = lines.indexOfFirst { line ->
            line.contains("京东") && (line.contains('>') || line.contains('＞'))
        }
        if (merchantIndex < 0) return null
        return lines.drop(merchantIndex + 1)
            .map { line -> line.replace(Regex("[¥￥]\\s*\\d+(?:[.．]\\d{1,2})?"), "").trim() }
            .firstOrNull { line ->
                line.length >= 3 &&
                    listOf("实付款", "订单编号", "支付方式", "合计", "共减", "退款", "售后", "送朋友", "加购物车", "数量")
                        .none(line::contains)
            }
            ?.take(48)
    }

    fun marketplaceProduct(rawText: String): String? = rawText.lines()
        .map(String::trim)
        .firstNotNullOfOrNull { line ->
            Regex("^[【\\[]([^】\\]]{2,32})[】\\]]\\s*([^\\n]{2,64})")
                .find(line)
                ?.let { match ->
                    listOf(match.groupValues[1], match.groupValues[2])
                        .joinToString(" ")
                        .replace(Regex("[¥￥]\\s*\\d+(?:[.．]\\d{1,2})?.*"), "")
                        .trim()
                        .replace(Regex("[.。…]+$"), "")
                        .trim()
                        .takeIf { it.length >= 3 }
                }
        }

    private fun extractJdOrder(rawText: String, capturedAt: Long): ScreenshotEvidenceContribution? {
        if (!isJdOrderPage(rawText)) return null
        val totalTokens = Regex("(?:合计|台计)\\s*[¥￥]\\s*(\\d+(?:[.．]\\d{1,2})?)")
            .findAll(rawText.normalizeLabels())
            .mapNotNull { it.groupValues.getOrNull(1)?.replace('．', '.') }
            .distinct()
            .toList()
        if (totalTokens.size != 1) return null
        val amount = totalTokens.single().toDoubleOrNull() ?: return null
        val merchant = Regex("(?m)^([^\\n>＞]{2,48}京东[^\\n>＞]*)[>＞]")
            .find(rawText)?.groupValues?.getOrNull(1)
            ?.replace(Regex("^(?:回|返回|←|<|‹|\\|)+\\s*"), "")
            ?.trim()
            ?.takeIf(::isMeaningfulMerchant)
            ?: return null
        val source = ScreenshotContributionSource.COMMERCE_ORDER
        return ScreenshotEvidenceContribution(
            fields = buildList {
                add(ScreenshotFieldContribution.Merchant(merchant, source, 20, listOf(merchant)))
                add(ScreenshotFieldContribution.SettlementAmount(amount, source, 20, totalTokens))
                add(
                    ScreenshotFieldContribution.Timestamp(
                        capturedAt,
                        ScreenshotTransactionTimeSource.CAPTURED_AT,
                        source,
                        20,
                        emptyList()
                    )
                )
                add(ScreenshotFieldContribution.Platform(ScreenshotPlatform.JD, source, 20, listOf("京东")))
                jdProduct(rawText)?.let { product ->
                    add(ScreenshotFieldContribution.ProductHint(product, source, 20, listOf(product)))
                }
            }
        )
    }

    private fun extractMarketplaceOrder(rawText: String, capturedAt: Long): ScreenshotEvidenceContribution? {
        if (!isMarketplaceOrderPage(rawText)) return null
        val paidAmounts = Regex("实付款[\\s|｜]{0,12}(?:[¥￥Yy]\\s*)?(\\d+(?:[.．]\\d{1,2}))")
            .findAll(rawText.normalizeLabels())
            .mapNotNull { it.groupValues.getOrNull(1)?.replace('．', '.')?.toDoubleOrNull() }
            .filter { it > 0.0 }
            .distinct()
            .toList()
        if (paidAmounts.size != 1) return null
        val merchant = Regex("(?m)^\\s*([^\\n]{2,48}官方旗舰店)")
            .find(rawText)?.groupValues?.getOrNull(1)
            ?.trim()
            ?.takeIf(::isMeaningfulMerchant)
            ?: return null
        val amount = paidAmounts.single()
        val source = ScreenshotContributionSource.COMMERCE_ORDER
        return ScreenshotEvidenceContribution(
            fields = buildList {
                add(ScreenshotFieldContribution.Merchant(merchant, source, 20, listOf(merchant)))
                add(ScreenshotFieldContribution.SettlementAmount(amount, source, 20, paidAmounts.map(Double::toString)))
                add(
                    ScreenshotFieldContribution.Timestamp(
                        capturedAt,
                        ScreenshotTransactionTimeSource.CAPTURED_AT,
                        source,
                        20,
                        emptyList()
                    )
                )
                marketplaceProduct(rawText)?.let { product ->
                    add(ScreenshotFieldContribution.ProductHint(product, source, 20, listOf(product)))
                }
            }
        )
    }

    /**
     * 旅游、电商和运营商页面常用“已充值/交易成功 + 实付金额”表达完成态，
     * 并不一定展示订单编号。这里只接受完成状态、唯一实付额、店铺名和充值商品
     * 同时存在的页面，避免把商品详情或推荐页误当成交易。
     */
    private fun extractCompletedRechargeOrder(
        rawText: String,
        capturedAt: Long
    ): ScreenshotEvidenceContribution? {
        val normalized = rawText.normalizeLabels()
        if (listOf("已充值", "交易成功").none(normalized::contains)) return null

        val product = normalized.lines()
            .map(String::trim)
            .firstOrNull { line ->
                line.length in 4..100 &&
                    listOf("话费直充", "话费充值", "电话卡充值", "手机充值").any(line::contains)
            }
            ?.replace(Regex("^[|｜]+"), "")
            ?.trim()
            ?: return null
        val amountTokens = Regex(
            "(?:实付金[额額颜顔]|实付)\\s*(?:[|｜:：]\\s*)?(?:[¥￥Yy]\\s*)?(\\d+(?:[.．]\\d{1,2}))"
        ).findAll(normalized.replace("\n", " "))
            .mapNotNull { it.groupValues.getOrNull(1)?.replace('．', '.')?.toDoubleOrNull() }
            .filter { it > 0.0 }
            .distinct()
            .toList()
        val amount = amountTokens.singleOrNull() ?: return null
        val merchant = normalized.lines()
            .map(String::trim)
            .mapNotNull { line ->
                Regex("^([^\\n]{2,48}?(?:专营店|旗舰店|专卖店|营业厅|商店)).*$")
                    .find(line)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.trim()
            }
            .filter(::isMeaningfulMerchant)
            .distinct()
            .singleOrNull()
            ?: return null
        val source = ScreenshotContributionSource.COMMERCE_ORDER
        return ScreenshotEvidenceContribution(
            fields = listOf(
                ScreenshotFieldContribution.Merchant(merchant, source, 10, listOf(merchant)),
                ScreenshotFieldContribution.SettlementAmount(amount, source, 10, listOf(amount.toString())),
                ScreenshotFieldContribution.Timestamp(
                    capturedAt,
                    ScreenshotTransactionTimeSource.CAPTURED_AT,
                    source,
                    10,
                    emptyList()
                ),
                ScreenshotFieldContribution.ProductHint(product, source, 10, listOf(product))
            )
        )
    }

    private fun String.normalizeLabels(): String = replace('費', '费').replace('計', '计')

    private fun isMeaningfulMerchant(value: String): Boolean {
        val label = value.trim().replace(Regex("^(?:支付方式|付款方式)\\s*[:：]?\\s*"), "")
        return label.isNotBlank() && label !in setOf(
            "消费", "支付", "美团",
            "美团月付", "支付宝", "微信", "微信支付", "白条", "京东白条", "银行卡"
        )
    }
}
