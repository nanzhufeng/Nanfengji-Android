package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate

/**
 * 旧版紧凑订单页缺少完整字段布局时的保守提取。
 * 只采信订单总额的直接小数证据，绝不由整数、商品小计或差额推断小数点。
 */
internal object ScreenshotCompactOrderEvidenceExtractor {
    fun extract(
        rawText: String,
        candidates: List<OcrTextCandidate>,
        capturedAt: Long
    ): ScreenshotEvidenceContribution? {
        if (!isOrderPage(rawText)) return null
        val totalPatterns = listOf(
            Regex("(?:合计|台计|合計|台計)\\s*[¥￥]?\\s*(\\d+(?:[.．]\\d{1,2})?)"),
            Regex("已优惠\\s*\\d+(?:[.．]\\d{1,2})?\\s*元\\s*[¥￥]?\\s*(\\d+(?:[.．]\\d{1,2})?)"),
            Regex("实付款\\s*[¥￥Yy]\\s*(\\d+(?:[.．]\\d{1,2})?)")
        )
        val totalTokens = totalPatterns.flatMap { pattern ->
            pattern.findAll(rawText)
                .mapNotNull { it.groupValues.getOrNull(1) }
                .map { it.replace('．', '.') }
                .toList()
        }
        val directDecimalTotals = totalTokens.filter { it.contains('.') }
        val cropDecimalTotals = candidates
            .filter { it.origin.preprocessKind == OcrPreprocessKind.PAYMENT_TOTAL_CROP }
            .flatMap(OcrTextCandidate::textVariants)
            .flatMap { text ->
                Regex("[¥￥]?\\s*(\\d+[.．]\\d{1,2})")
                    .findAll(text)
                    .mapNotNull { it.groupValues.getOrNull(1) }
                    .map { it.replace('．', '.') }
                    .toList()
            }
            .filter { cropAmount ->
                val compact = cropAmount.replace(".", "")
                totalTokens.any { total -> total.replace(".", "") == compact }
            }
        val decimalTotals = (directDecimalTotals + cropDecimalTotals).distinct()
        if (decimalTotals.size != 1) return null
        val amount = decimalTotals.single().toDoubleOrNull() ?: return null
        val merchant = Regex("(?m)^([^\\n]{2,48}(?:店|餐厅|餐館|奶茶)[^\\n>＞]*)[>＞]")
            .find(rawText)?.groupValues?.getOrNull(1)?.trim() ?: return null
        return ScreenshotEvidenceContribution(
            fields = listOf(
                ScreenshotFieldContribution.Merchant(
                    value = merchant,
                    source = ScreenshotContributionSource.COMPACT_ORDER,
                    priority = 20,
                    snippets = listOf(merchant)
                ),
                ScreenshotFieldContribution.SettlementAmount(
                    value = amount,
                    source = ScreenshotContributionSource.COMPACT_ORDER,
                    priority = 20,
                    snippets = decimalTotals
                ),
                ScreenshotFieldContribution.Timestamp(
                    value = capturedAt,
                    timeSource = ScreenshotTransactionTimeSource.CAPTURED_AT,
                    source = ScreenshotContributionSource.COMPACT_ORDER,
                    priority = 20,
                    snippets = emptyList()
                )
            )
        )
    }

    fun isOrderPage(rawText: String): Boolean {
        val normalized = rawText.normalizeLabels()
        return normalized.contains("商品费用") &&
            Regex("[合台][计]\\s*[¥￥]?").containsMatchIn(normalized)
    }

    private fun String.normalizeLabels(): String = replace('費', '费')
        .replace("费费用", "费用")
        .replace('計', '计')
}
