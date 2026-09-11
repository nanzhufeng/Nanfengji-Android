package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate

/** 一个可追溯字段值及支撑它的 OCR 片段。 */
internal data class ScreenshotFieldEvidence<T>(
    val value: T,
    val snippets: List<String>,
    val confidence: Int
)

/** 截图订单页的语义字段。缺字段时保留原因，协调器据此决定待核对而不是猜测。 */
internal data class ScreenshotOrderPageEvidence(
    val completion: ScreenshotFieldEvidence<Boolean>?,
    val merchant: ScreenshotFieldEvidence<String>?,
    val settlementAmount: ScreenshotFieldEvidence<Double>?,
    val timestamp: ScreenshotTransactionTimestamp,
    val platform: ScreenshotFieldEvidence<ScreenshotPlatform>?,
    val productHints: List<String>,
    val merchantCandidateEvidence: List<String> = emptyList(),
    val settlementCandidateEvidence: List<String> = emptyList(),
    val merchantConflict: Boolean = false,
    val settlementAmountConflict: Boolean = false
) {
    val isCertified: Boolean
        get() = merchant != null && settlementAmount != null

    val blockingReason: String
        get() = when {
            merchantConflict -> "商户证据冲突"
            settlementAmountConflict -> "结算金额证据冲突"
            merchant == null -> "缺少可确认商户"
            settlementAmount == null -> "缺少唯一结算总额"
            else -> ""
        }

}

/**
 * 将多轮 OCR 结果压缩为订单字段，而不是把整页文字交给某个平台的单条正则。
 * 相同字段可由多个裁剪相互支持；冲突金额始终保持为待核对。
 */
internal object ScreenshotOrderPageEvidenceExtractor {
    fun extract(
        candidates: List<OcrTextCandidate>,
        capturedAt: Long
    ): ScreenshotOrderPageEvidence {
        val lines = candidates
            .flatMap(OcrTextCandidate::textVariants)
            .flatMap(String::lines)
            .map(::normalizeLine)
            .filter(String::isNotBlank)
            .distinct()
        val rawText = lines.joinToString("\n")
        val paymentSuccessPage = ScreenshotPaymentSuccessPageEvidenceExtractor.extract(candidates)
        val merchant = ScreenshotMerchantEvidenceResolver.resolve(candidates)
        val settlement = ScreenshotSettlementEvidenceResolver.resolve(candidates)
        return ScreenshotOrderPageEvidence(
            completion = null,
            // A payment-success result page has a different layout from labelled bill details:
            // its merchant/original-amount row and top charged amount are still direct page
            // evidence, not a platform special case or an AI guess.
            merchant = merchant.evidence ?: paymentSuccessPage?.merchant,
            settlementAmount = settlement.evidence ?: paymentSuccessPage?.chargedAmount,
            timestamp = rawText.extractScreenshotTransactionTimestamp(capturedAt),
            platform = paymentSuccessPage?.platform ?: platformEvidence(candidates, lines),
            productHints = productHints(lines),
            merchantCandidateEvidence = merchant.candidateValues,
            settlementCandidateEvidence = settlement.candidateValues,
            merchantConflict = merchant.conflict,
            settlementAmountConflict = settlement.conflict
        )
    }

    private fun platformEvidence(
        candidates: List<OcrTextCandidate>,
        lines: List<String>
    ): ScreenshotFieldEvidence<ScreenshotPlatform>? {
        val locatedLines = candidates.flatMap { candidate ->
            val activeOrderRegion = ScreenshotActiveOrderRegionResolver.resolve(candidate.lines)
            val excludedTailTop = candidate.lines
                .takeIf { activeOrderRegion == null }
                ?.filter { line -> excludedPlatformText.any(normalizeLine(line.text)::contains) }
                ?.minOfOrNull(OcrLineBox::top)
            candidate.lines.map { line ->
                PlatformEvidenceLine(
                    text = normalizeLine(line.text),
                    area = when {
                        excludedTailTop != null && line.top >= excludedTailTop -> PlatformEvidenceArea.EXCLUDED
                        activeOrderRegion?.isAboveSubject(line) == true -> PlatformEvidenceArea.EXCLUDED
                        activeOrderRegion?.isSubject(line) == true -> PlatformEvidenceArea.MERCHANT
                        else -> platformEvidenceArea(line.text)
                    }
                )
            }
        }
        val locatedTexts = locatedLines.map { normalizeLine(it.text) }.toSet()
        val excludedLocatedTexts = locatedLines
            .filter { it.area == PlatformEvidenceArea.EXCLUDED }
            .map { normalizeLine(it.text) }
            .filter(String::isNotBlank)
            .toSet()
        val unlocatedLines = candidates
            .flatMap { candidate ->
                val hasActiveOrderRegion = ScreenshotActiveOrderRegionResolver.resolve(candidate.lines) != null
                candidate.textVariants().flatMap { text ->
                    var tailExcluded = false
                    text.lineSequence().map { line ->
                        val normalized = normalizeLine(line)
                        val explicitlyExcluded = excludedPlatformText.any(normalized::contains)
                        if (!hasActiveOrderRegion && explicitlyExcluded) tailExcluded = true
                        val matchesLocatedAdvertisement = excludedLocatedTexts.any { excluded ->
                            normalized.contains(excluded) || excluded.contains(normalized)
                        }
                        PlatformEvidenceLine(
                            text = normalized,
                            area = if (tailExcluded || explicitlyExcluded || matchesLocatedAdvertisement) {
                                PlatformEvidenceArea.EXCLUDED
                            } else {
                                platformEvidenceArea(normalized)
                            }
                        )
                    }.toList()
                }
            }
            .filterNot { line -> normalizeLine(line.text) in locatedTexts }
        val decision = ScreenshotPlatformEvidenceClassifier.classify(
            (locatedLines + unlocatedLines).distinct()
        )
        val platform = decision.platform.takeUnless { it == ScreenshotPlatform.OTHER } ?: return null
        return ScreenshotFieldEvidence(
            value = platform,
            snippets = decision.matchedEvidence.map(PlatformEvidenceLine::text).distinct(),
            confidence = when (decision.tier) {
                PlatformDecisionTier.CORROBORATED_BRAND -> 8
                PlatformDecisionTier.CORROBORATED_COMBINATION -> 8
                PlatformDecisionTier.IMPORTANT_COMBINATION -> 5
                PlatformDecisionTier.OTHER -> 0
            }
        )
    }

    /** 只有当前订单的结构化区块可参与平台识别；无锚点文本一律视为排除。 */
    private fun platformEvidenceArea(line: String): PlatformEvidenceArea {
        val normalized = normalizeLine(line)
        return when {
            excludedPlatformText.any(normalized::contains) -> PlatformEvidenceArea.EXCLUDED
            merchantHeaderPattern.containsMatchIn(normalized) || merchantLabelPattern.containsMatchIn(normalized) ->
                PlatformEvidenceArea.MERCHANT
            paymentLabels.any(normalized::contains) ||
                directPaymentPlatformLabels.any(normalized::contains) ||
                normalized.isPaymentInstrumentDescription() ->
                PlatformEvidenceArea.PAYMENT
            settlementPattern.containsMatchIn(normalized) || settlementLabels.any(normalized::contains) ->
                PlatformEvidenceArea.SETTLEMENT
            headerLabels.any(normalized::contains) -> PlatformEvidenceArea.ORDER_HEADER
            orderDetailLabels.any(normalized::contains) || directPlatformLabels.any(normalized::contains) ->
                PlatformEvidenceArea.ORDER_DETAIL
            else -> PlatformEvidenceArea.EXCLUDED
        }
    }

    private fun productHints(lines: List<String>): List<String> = lines.filter { line ->
        line.length in 3..80 &&
            !summaryOrMetadataLabels.any(line::contains) &&
            !merchantHeaderPattern.containsMatchIn(line) &&
            !merchantLabelPattern.containsMatchIn(line) &&
            !line.containsAmount()
    }

    private fun normalizeLine(value: String): String = value
        .replace('費', '费')
        .replace('計', '计')
        .trim()

    private fun String.containsAmount(): Boolean =
        Regex("[¥￥Yy]\\s*\\d|\\d+(?:[.．]\\d{1,2})?\\s*元").containsMatchIn(this)

    private fun String.isPaymentInstrumentDescription(): Boolean =
        paymentInstrumentLabels.any(::contains) && paymentActionLabels.any(::contains)

    private val merchantHeaderPattern = Regex("^\\s*(?:[<←]\\s*)?([^>＞〉|｜]{2,48})[>＞〉]")
    private val merchantLabelPattern = Regex("^\\s*(?:商家|收款方|商户)\\s*[:：]\\s*([^\\n|｜]{2,48})")
    private val settlementPattern = Regex(
        "(?:实际支付|实际付款|实付款|合计|台计|合計|台計|支付金额|付款金额|交易金额)\\s*[|｜:：]?\\s*[¥￥Yy]?\\s*(\\d+(?:[.．,，]\\d{1,2}))"
    )
    private val statusOrNonMerchantLabels = listOf("订单", "实付款", "合计", "支付", "期望时间", "订单信息", "展开商品")
    private val returnPolicyLabels = listOf("退货", "免运费", "保障")
    private val summaryOrMetadataLabels = statusOrNonMerchantLabels + listOf("黑金会员", "安心闪购", "规格", "数量", "商品")
    private val excludedPlatformText = listOf("猜你喜欢", "推荐", "广告", "相似好物", "好物推荐", "为你推荐", "评价", "评论")
    private val paymentLabels = listOf("支付方式", "付款方式", "付款渠道", "退款方式")
    private val directPaymentPlatformLabels = listOf("花呗", "白条", "信用卡", "银行卡", "零钱", "财付通")
    private val paymentInstrumentLabels = listOf(
        "支付宝", "微信支付", "花呗", "白条", "信用卡", "银行卡", "零钱", "财付通"
    )
    private val paymentActionLabels = listOf("支付", "付款", "免密")
    private val settlementLabels = ScreenshotTransactionRoleClassifier.settlementLabels
    private val headerLabels = listOf(
        "账单详情", "全部账单", "订单信息", "订单已完成", "订单完成", "交易成功", "支付成功",
        "支付详情", "商品费用", "配送地址", "收款方", "支付方式", "实付款"
    )
    private val orderDetailLabels = listOf(
        "订单信息", "订单号", "订单编号", "商品费用", "商品快照", "服务保障", "交易快照",
        "配送", "黑金会员", "安心闪购", "拼单", "拼小圈", "再次拼单", "账单服务",
        "行程", "全程", "费用说明", "实时单", "再来一单", "高德打车", "退货包运费",
        "退款成功", "售后", "账单分类", "账单管理", "支付时间", "商品说明",
        "蜂鸟准时达", "集点返红包", "改订单信息",
        "对方账户", "交易后余额", "交易渠道", "交易类型", "交易时间"
    )
    private val directPlatformLabels = listOf("支付宝", "京东", "微信支付", "高德打车", "美团", "淘宝闪购", "淘宝", "拼多多")
}
