package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.util.Locale

/** 实际消费发生的平台；第一阶段不直接映射到数据库中的 SourceType。 */
internal enum class ScreenshotPlatform(
    /** 截图平台没有独立账源时显式保留 IMAGE，不能因枚举遗漏静默改变来源。 */
    val sourceType: SourceType
) {
    ALIPAY(SourceType.ALIPAY),
    DIDI(SourceType.IMAGE),
    JD(SourceType.JD_BAITIAO),
    GAODE(SourceType.IMAGE),
    WECHAT_PAY(SourceType.WECHAT_PAY),
    TAOBAO(SourceType.TAOBAO),
    PINDUODUO(SourceType.PINDUODUO),
    MEITUAN(SourceType.MEITUAN_MONTHLY_PAY),
    BANK_CARD(SourceType.BANK_CARD),
    OTHER(SourceType.IMAGE)
}

/** 只有当前订单的结构化区域可参与平台判断。 */
internal enum class PlatformEvidenceArea {
    ORDER_HEADER,
    MERCHANT,
    PAYMENT,
    ORDER_DETAIL,
    SETTLEMENT,
    EXCLUDED
}

internal enum class PlatformDecisionTier {
    CORROBORATED_BRAND,
    CORROBORATED_COMBINATION,
    IMPORTANT_COMBINATION,
    OTHER
}

internal data class PlatformEvidenceLine(
    val text: String,
    val area: PlatformEvidenceArea
)

internal data class ScreenshotPlatformDecision(
    val platform: ScreenshotPlatform,
    val tier: PlatformDecisionTier,
    val matchedEvidence: List<PlatformEvidenceLine>
)

/**
 * 只执行已确认的平台规则，不提取金额、时间、商家或交易类型。
 * 广告和推荐区必须由调用方标为 EXCLUDED，分类器不会读取这些文字。
 */
internal object ScreenshotPlatformEvidenceClassifier {
    fun classify(lines: List<PlatformEvidenceLine>): ScreenshotPlatformDecision {
        val orderLines = lines.filter { it.area != PlatformEvidenceArea.EXCLUDED && it.text.isNotBlank() }
        val merchantLines = orderLines.filter { it.area == PlatformEvidenceArea.MERCHANT }
        val paymentLines = orderLines.filter { it.area == PlatformEvidenceArea.PAYMENT }
        val pageLines = orderLines.filter {
            it.area != PlatformEvidenceArea.MERCHANT && it.area != PlatformEvidenceArea.PAYMENT
        }

        corroboratedBrandDecision(merchantLines, orderLines)?.let { return it }
        corroboratedGaodeDecision(orderLines)?.let { return it }
        corroboratedCombinationDecision(orderLines)?.let { return it }
        corroboratedBrandDecision(pageLines, orderLines)?.let { return it }
        corroboratedBrandDecision(
            candidateLines = paymentLines,
            allLines = orderLines,
            rules = paymentContextBrandRules
        )?.let { return it }
        importantCombinationDecision(orderLines)?.let { return it }
        return other()
    }

    private fun corroboratedBrandDecision(
        candidateLines: List<PlatformEvidenceLine>,
        allLines: List<PlatformEvidenceLine>,
        rules: List<PlatformRule> = brandRules
    ): ScreenshotPlatformDecision? {
        val matches = rules.flatMap { rule ->
            candidateLines.mapNotNull { candidate ->
                if (!candidate.normalized().containsAny(rule.labels)) return@mapNotNull null
                val context = allLines.firstOrNull { context ->
                    context != candidate &&
                        context.area in corroboratingOrderAreas &&
                        !context.normalized().containsAny(rule.labels)
                } ?: return@mapNotNull null
                CorroboratedBrandMatch(rule.platform, candidate, context)
            }
        }
        val platforms = matches.map { it.platform }.distinct()
        return when (platforms.size) {
            0 -> null
            1 -> ScreenshotPlatformDecision(
                platform = platforms.single(),
                tier = PlatformDecisionTier.CORROBORATED_BRAND,
                matchedEvidence = matches
                    .flatMap { match -> listOf(match.brand, match.context) }
                    .distinct()
            )
            else -> other(
                matches.flatMap { match -> listOf(match.brand, match.context) }.distinct()
            )
        }
    }

    private fun corroboratedCombinationDecision(lines: List<PlatformEvidenceLine>): ScreenshotPlatformDecision? {
        val matches = corroboratedCombinationRules.mapNotNull { rule ->
            val matched = rule.labels.mapNotNull { label ->
                lines.firstOrNull { it.normalized().contains(label) }
            }
            if (matched.size == rule.labels.size) rule.platform to matched else null
        }
        val platforms = matches.map { it.first }.distinct()
        return when (platforms.size) {
            0 -> null
            1 -> ScreenshotPlatformDecision(
                platform = platforms.single(),
                tier = PlatformDecisionTier.CORROBORATED_COMBINATION,
                matchedEvidence = matches.flatMap { it.second }.distinct()
            )
            else -> other(matches.flatMap { it.second }.distinct())
        }
    }

    private fun importantCombinationDecision(lines: List<PlatformEvidenceLine>): ScreenshotPlatformDecision? {
        val matches = importantRules.mapNotNull { rule ->
            val matched = rule.labels.mapNotNull { label ->
                lines.firstOrNull { it.normalized().contains(label) }
            }
            if (matched.size >= 2) rule.platform to matched else null
        }
        val platforms = matches.map { it.first }.distinct()
        return when (platforms.size) {
            0 -> null
            1 -> ScreenshotPlatformDecision(
                platform = platforms.single(),
                tier = PlatformDecisionTier.IMPORTANT_COMBINATION,
                matchedEvidence = matches.flatMap { it.second }.distinct()
            )
            else -> other(matches.flatMap { it.second }.distinct())
        }
    }

    private fun other(matchedEvidence: List<PlatformEvidenceLine> = emptyList()) =
        ScreenshotPlatformDecision(ScreenshotPlatform.OTHER, PlatformDecisionTier.OTHER, matchedEvidence)

    private fun PlatformEvidenceLine.normalized(): String =
        text.replace(Regex("\\s+"), "").lowercase(Locale.ROOT)

    private fun corroboratedGaodeDecision(
        lines: List<PlatformEvidenceLine>
    ): ScreenshotPlatformDecision? {
        val rawText = lines.joinToString("\n", transform = PlatformEvidenceLine::text)
        if (!ScreenshotRideOrderEvidenceExtractor.hasCorroboratedGaodePlatform(rawText)) return null
        val snippets = ScreenshotRideOrderEvidenceExtractor.platformEvidenceSnippets(rawText).toSet()
        val matched = lines.filter { line -> line.text.trim() in snippets }
        return ScreenshotPlatformDecision(
            platform = ScreenshotPlatform.GAODE,
            tier = PlatformDecisionTier.IMPORTANT_COMBINATION,
            matchedEvidence = matched
        )
    }

    private fun String.containsAny(labels: Set<String>): Boolean = labels.any(::contains)

    private data class PlatformRule(
        val platform: ScreenshotPlatform,
        val labels: Set<String>
    )

    private data class CorroboratedBrandMatch(
        val platform: ScreenshotPlatform,
        val brand: PlatformEvidenceLine,
        val context: PlatformEvidenceLine
    )

    private val corroboratingOrderAreas = setOf(
        PlatformEvidenceArea.ORDER_HEADER,
        PlatformEvidenceArea.ORDER_DETAIL,
        PlatformEvidenceArea.SETTLEMENT
    )

    private val brandRules = listOf(
        PlatformRule(ScreenshotPlatform.ALIPAY, setOf("支付宝")),
        PlatformRule(ScreenshotPlatform.DIDI, setOf("滴滴出行")),
        PlatformRule(ScreenshotPlatform.JD, setOf("京东")),
        PlatformRule(ScreenshotPlatform.WECHAT_PAY, setOf("微信支付")),
        PlatformRule(ScreenshotPlatform.TAOBAO, setOf("淘宝闪购", "淘宝")),
        PlatformRule(ScreenshotPlatform.PINDUODUO, setOf("拼多多")),
        PlatformRule(ScreenshotPlatform.MEITUAN, setOf("美团")),
        PlatformRule(ScreenshotPlatform.BANK_CARD, setOf("银行账单"))
    )
    // 支付宝、微信支付、京东白条和银行卡属于跨平台支付工具，出现在“支付方式”中
    // 不能反向决定消费发生的平台；其余品牌仍可沿用现有生态账源兼容规则。
    private val paymentContextBrandRules = brandRules.filterNot { rule ->
        rule.platform in setOf(
            ScreenshotPlatform.ALIPAY,
            ScreenshotPlatform.WECHAT_PAY,
            ScreenshotPlatform.JD,
            ScreenshotPlatform.BANK_CARD
        )
    }

    private val corroboratedCombinationRules = listOf(
        PlatformRule(ScreenshotPlatform.ALIPAY, setOf("账单详情", "全部账单")),
        PlatformRule(ScreenshotPlatform.ALIPAY, setOf("账单详情", "付款方式", "支付时间")),
        PlatformRule(ScreenshotPlatform.ALIPAY, setOf("全部账单", "付款方式", "支付时间")),
        PlatformRule(ScreenshotPlatform.WECHAT_PAY, setOf("商户全称", "账单服务")),
        PlatformRule(ScreenshotPlatform.BANK_CARD, setOf("对方账户", "交易后余额", "交易渠道")),
        PlatformRule(ScreenshotPlatform.TAOBAO, setOf("闪购", "改订单信息")),
        PlatformRule(ScreenshotPlatform.TAOBAO, setOf("闪购", "蜂鸟准时达")),
        PlatformRule(ScreenshotPlatform.TAOBAO, setOf("闪购", "集点返红包")),
        PlatformRule(ScreenshotPlatform.TAOBAO, setOf("改订单信息", "蜂鸟准时达")),
        PlatformRule(ScreenshotPlatform.MEITUAN, setOf("黑金会员", "安心闪购")),
        PlatformRule(ScreenshotPlatform.MEITUAN, setOf("黑金会员", "美团快送"))
    )

    private val importantRules = listOf(
        PlatformRule(ScreenshotPlatform.ALIPAY, setOf("账单分类", "账单管理", "付款方式", "支付时间")),
        PlatformRule(ScreenshotPlatform.JD, setOf("合计", "售后", "支付方式")),
        PlatformRule(ScreenshotPlatform.PINDUODUO, setOf("实付", "退货包运费", "商品快照", "退款成功"))
    )
}
