package com.nanzhufeng.expensecapture.data.notification

import com.nanzhufeng.expensecapture.data.parser.NotificationParser
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSuggestion
import com.nanzhufeng.expensecapture.domain.model.EventType

object NotificationCaptureEvaluator {
    private val pendingKeywords = listOf("处理中", "预计", "待支付", "受理中", "到账中")
    private val failureKeywords = listOf("失败", "取消", "关闭", "超时")

    fun evaluate(payload: NotificationCapturePayload): NotificationCaptureEvaluation {
        val raw = "${payload.title} ${payload.text}"
        if (pendingKeywords.any(raw::contains)) {
            if (hasTransactionStructure(payload.text)) {
                return NotificationCaptureEvaluation(
                    decision = NotificationCaptureDecision.REQUIRES_REVIEW,
                    reason = "交易状态尚不明确，需要确认是否已完成",
                    reviewSuggestion = statusReviewSuggestion(payload, raw)
                )
            }
            return NotificationCaptureEvaluation(
                decision = NotificationCaptureDecision.REJECTED_PENDING,
                reason = "交易尚未完成"
            )
        }
        if (failureKeywords.any(raw::contains)) {
            return NotificationCaptureEvaluation(
                decision = NotificationCaptureDecision.REJECTED_FAILURE,
                reason = "交易失败或取消"
            )
        }
        val event = NotificationParser.parse(
            packageName = payload.packageName,
            title = payload.title,
            text = payload.text,
            timestamp = payload.timestamp
        ) ?: return NotificationCaptureEvaluation(
            decision = NotificationCaptureDecision.REQUIRES_REVIEW,
            reason = "来源、金额或事件类型证据不足"
        )
        if (event.eventType == EventType.ABNORMAL) {
            return NotificationCaptureEvaluation(
                decision = NotificationCaptureDecision.REQUIRES_REVIEW,
                reason = "通知未证明交易已完成"
            )
        }
        return NotificationCaptureEvaluation(
            decision = NotificationCaptureDecision.IMPORTED,
            reason = "已取得来源、金额和完成状态",
            parsedEvent = event
        )
    }

    private fun hasTransactionStructure(raw: String): Boolean =
        Regex("(?:(?:¥|￥|金额|实付|付款)[^0-9]{0,6}\\d+(?:\\.\\d{1,2})?|\\d+(?:\\.\\d{1,2})?\\s*元)").containsMatchIn(raw) &&
            listOf("订单", "商户", "商家", "支付", "付款", "消费").any(raw::contains)

    private fun statusReviewSuggestion(payload: NotificationCapturePayload, raw: String) = CaptureReviewSuggestion(
        draft = CaptureReviewDraft(timestamp = payload.timestamp, rawText = raw),
        issues = listOf(CaptureReviewIssue(CaptureReviewIssueCode.STATUS_UNCERTAIN, "通知显示交易仍在处理中"))
    )
}
