package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import kotlin.math.abs

/**
 * 当前订单主体区的唯一空间所有者。
 *
 * 订单页可能在主体上方插入推荐卡，在结算区下方插入配送、商品和服务信息。商家与
 * 平台只能使用“结算区之前最近的合格主体行”；右侧箭头、折叠按钮或 OCR 省略号
 * 只是排版特征，不是商家身份成立的前提。
 */
internal data class ScreenshotActiveOrderRegion(
    val subject: OcrLineBox,
    val settlement: OcrLineBox
) {
    fun isSubject(line: OcrLineBox): Boolean =
        abs(line.top - subject.top) <= REGION_TOLERANCE &&
            abs(line.bottom - subject.bottom) <= REGION_TOLERANCE &&
            horizontalOverlap(line, subject) >= MIN_HORIZONTAL_OVERLAP

    fun isAboveSubject(line: OcrLineBox): Boolean = line.bottom < subject.top - REGION_TOLERANCE

    private fun horizontalOverlap(left: OcrLineBox, right: OcrLineBox): Double {
        val width = (minOf(left.right, right.right) - maxOf(left.left, right.left)).coerceAtLeast(0)
        val minimum = minOf(
            (left.right - left.left).coerceAtLeast(1),
            (right.right - right.left).coerceAtLeast(1)
        )
        return width.toDouble() / minimum
    }

    private companion object {
        const val REGION_TOLERANCE = 18
        const val MIN_HORIZONTAL_OVERLAP = 0.35
    }
}

internal object ScreenshotActiveOrderRegionResolver {
    fun resolve(lines: List<OcrLineBox>): ScreenshotActiveOrderRegion? {
        val settlement = lines.asSequence()
            .filter { line -> line.isSettlementLine() }
            .maxWithOrNull(
                compareBy<OcrLineBox> { candidate -> lines.detailStructureScoreNear(candidate) }
                    .thenBy(OcrLineBox::left)
            )
            ?: return null
        val hasDetailStructure = lines.any { line ->
            val text = normalize(line.text)
            detailStructureLabels.any(text::contains)
        }
        if (!hasDetailStructure) return null
        val subject = lines.asSequence()
            .filter { line -> line.top < settlement.top }
            .filter { line -> settlement.top - line.bottom in 0..MAX_SUBJECT_DISTANCE }
            .filter { line -> line.sameVisualPane(settlement) }
            .filter { line -> line.text.isEligibleSubject() }
            .maxByOrNull(OcrLineBox::top)
            ?: return null
        return ScreenshotActiveOrderRegion(subject = subject, settlement = settlement)
    }

    private fun String.isEligibleSubject(): Boolean {
        val text = normalize(this).trimEnd('.', '…').trim()
        return text.length in 2..64 &&
            !amountPattern.containsMatchIn(text) &&
            ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(text)
    }

    private fun OcrLineBox.isSettlementLine(): Boolean {
        val text = normalize(this.text)
        return ScreenshotTransactionRoleClassifier.settlementLabels.any(text::contains) &&
            amountPattern.containsMatchIn(text)
    }

    private fun OcrLineBox.sameVisualPane(other: OcrLineBox): Boolean {
        val overlap = (minOf(right, other.right) - maxOf(left, other.left)).coerceAtLeast(0)
        val minimumWidth = minOf(
            (right - left).coerceAtLeast(1),
            (other.right - other.left).coerceAtLeast(1)
        )
        val centerDistance = abs((left + right) - (other.left + other.right)) / 2
        return overlap.toDouble() / minimumWidth >= MIN_PANE_OVERLAP ||
            centerDistance <= MAX_PANE_CENTER_DISTANCE
    }

    private fun List<OcrLineBox>.detailStructureScoreNear(anchor: OcrLineBox): Int = count { line ->
        val text = normalize(line.text)
        detailStructureLabels.any(text::contains) && line.sameVisualPane(anchor)
    }

    private fun normalize(value: String): String = value
        .replace('費', '费')
        .replace('計', '计')
        .trim()

    private val amountPattern = Regex("[¥￥Yy]\\s*\\d|\\d+(?:[.．,，]\\d{1,2})?\\s*元")
    private val detailStructureLabels = listOf(
        "价格明细", "订单信息", "订单号", "订单编号", "收货信息", "配送信息", "商品费用"
    )
    private const val MAX_SUBJECT_DISTANCE = 1_100
    private const val MIN_PANE_OVERLAP = 0.12
    private const val MAX_PANE_CENTER_DISTANCE = 720
}
