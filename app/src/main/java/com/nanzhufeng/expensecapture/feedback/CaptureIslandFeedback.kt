package com.nanzhufeng.expensecapture.feedback

import com.nanzhufeng.expensecapture.data.capture.CaptureProcessingStage
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureFeedback
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Only translates capture facts. It has no authority to write, infer or merge transactions. */
object CaptureIslandFeedback {
    fun processing(stage: CaptureProcessingStage, cancel: () -> Unit): IslandNotice {
        val (title, phase) = when (stage) {
            CaptureProcessingStage.SAVING_EVIDENCE -> "正在采集" to IslandPhase.CAPTURING
            CaptureProcessingStage.RECOGNIZING -> "正在识别支付信息" to IslandPhase.RECOGNIZING
            CaptureProcessingStage.RECORDING -> "正在核对并记录" to IslandPhase.RECORDING
        }
        return IslandNotice(title, detail = title, kind = IslandKind.PROCESSING,
            actions = listOf(IslandAction("取消采集", cancel)), compactOnly = true,
            expandable = true, phase = phase)
    }

    fun completed(result: ScreenshotCaptureFeedback, edit: (Long) -> Unit, dismiss: () -> Unit): IslandNotice {
        val kind = when (result.decision) {
            ScreenshotCaptureDecision.IMPORTED -> IslandKind.SUCCESS
            ScreenshotCaptureDecision.DUPLICATE -> IslandKind.DUPLICATE
            ScreenshotCaptureDecision.REQUIRES_REVIEW -> IslandKind.REVIEW
            ScreenshotCaptureDecision.REJECTED_PENDING -> IslandKind.REVIEW
            ScreenshotCaptureDecision.REJECTED_FAILURE -> IslandKind.ERROR
            else -> IslandKind.INFO
        }
        val title = when (kind) {
            IslandKind.SUCCESS -> "已记账"
            IslandKind.DUPLICATE -> "已记录，无需重复录入"
            IslandKind.REVIEW -> "人工核对"
            IslandKind.ERROR -> "采集未完成"
            else -> "未识别到交易"
        }
        val receipt = result.receipt
        val detail = receipt?.let {
            val time = Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
            "金额：${it.currencyCode} ${String.format(Locale.ROOT, "%.2f", it.amount)}\n分类：${it.category}\n时间：$time"
        } ?: result.userFacingReason.ifBlank { title }
        val actions = buildList {
            receipt?.let { add(IslandAction("修改") { edit(it.expenseId) }) }
            add(IslandAction("收起", dismiss))
        }
        return IslandNotice(title, detail, kind, actions = actions, compactOnly = true, expandable = true)
    }
}
