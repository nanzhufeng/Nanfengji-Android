package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate

/**
 * 订单字段裁决前的共享区域所有者。
 *
 * 折叠屏、平板和横屏网页可能同时展示订单列表与当前订单详情。只要空间 OCR 能定位
 * 详情结构，就把商户、实付等最终字段统一限制在该视觉栏，避免另一栏历史订单参与冲突。
 */
internal object ScreenshotOrderDetailScope {
    fun scope(candidates: List<OcrTextCandidate>): List<OcrTextCandidate> {
        val scoped = candidates.mapNotNull(::scopeCandidate)
        return scoped.takeIf(List<OcrTextCandidate>::isNotEmpty) ?: candidates
    }

    private fun scopeCandidate(candidate: OcrTextCandidate): OcrTextCandidate? {
        val anchor = candidate.lines
            .filter { line -> line.detailAnchorWeight() > 0 }
            .maxWithOrNull(compareBy<OcrLineBox> { it.detailAnchorWeight() }.thenByDescending { it.left })
            ?: return null
        val sourceWidth = candidate.origin.sourceImageWidth
        // 当前详情位于折叠屏主从布局右栏时，以详情栏左边界裁掉左侧订单列表。
        // 普通单栏页面不做猜测，继续使用完整候选，避免截掉右对齐的实付金额。
        if (sourceWidth <= 0 || anchor.left < sourceWidth * RIGHT_DETAIL_PANE_THRESHOLD) return null
        val paneStart = (anchor.left - PANE_START_TOLERANCE).coerceAtLeast(0)
        val paneLines = candidate.lines.filter { line -> line.right >= paneStart }
        val hasSettlement = paneLines.any { line -> settlementLabels.any(normalize(line.text)::contains) }
        val structuralAnchorCount = paneLines.count { line -> line.detailAnchorWeight() > 0 }
        if (!hasSettlement || (anchor.detailAnchorWeight() < STRONG_ANCHOR_WEIGHT && structuralAnchorCount < 2)) {
            return null
        }
        val ordered = paneLines.sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })
        val scopedText = ordered.joinToString("\n", transform = OcrLineBox::text)
        return candidate.copy(text = scopedText, spatialText = scopedText, lines = ordered)
    }

    private fun OcrLineBox.detailAnchorWeight(): Int {
        val value = normalize(text)
        return when {
            "订单号" in value || "订单编号" in value -> 5
            "价格明细" in value -> 4
            "收货信息" in value || "配送信息" in value -> 3
            "订单信息" in value || "发票" in value || "申请售后" in value -> 2
            else -> 0
        }
    }

    private fun normalize(value: String): String = value.replace('費', '费').replace('計', '计').trim()

    private val settlementLabels = ScreenshotTransactionRoleClassifier.settlementLabels
    private const val STRONG_ANCHOR_WEIGHT = 4
    private const val RIGHT_DETAIL_PANE_THRESHOLD = 0.35f
    private const val PANE_START_TOLERANCE = 16
}
