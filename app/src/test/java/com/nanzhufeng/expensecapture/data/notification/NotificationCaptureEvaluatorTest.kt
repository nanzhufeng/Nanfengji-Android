package com.nanzhufeng.expensecapture.data.notification

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationCaptureEvaluatorTest {
    @Test
    fun pendingStatusWithTransactionStructureRequiresReview() {
        val evaluation = NotificationCaptureEvaluator.evaluate(
            payload(title = "支付处理中", text = "满佳喜超市 27.25元 订单号123")
        )

        assertEquals(NotificationCaptureDecision.REQUIRES_REVIEW, evaluation.decision)
        assertEquals(CaptureReviewIssueCode.STATUS_UNCERTAIN, evaluation.reviewSuggestion?.issues?.single()?.code)
    }

    @Test
    fun processingPaymentIsRetainedWithoutLedgerEvent() {
        val evaluation = NotificationCaptureEvaluator.evaluate(
            payload(text = "缴费机构处理中，预计48小时内到账成功，金额¥100.00")
        )

        assertEquals(NotificationCaptureDecision.REJECTED_PENDING, evaluation.decision)
        assertNull(evaluation.parsedEvent)
        assertTrue(evaluation.reason.contains("未完成"))
    }

    @Test
    fun completedJdFinancePaymentUsesVerifiedPackageMapping() {
        val evaluation = NotificationCaptureEvaluator.evaluate(
            payload(
                packageName = "com.jd.jrapp",
                title = "京东白条",
                text = "白条支付成功，交易金额¥599.00，商户：京东自营"
            )
        )

        assertEquals(NotificationCaptureDecision.IMPORTED, evaluation.decision)
        assertEquals(SourceType.JD_BAITIAO, evaluation.parsedEvent!!.sourceType)
        assertEquals(EventType.EXPENSE, evaluation.parsedEvent.eventType)
    }

    @Test
    fun jdFinanceNotificationWithoutBaitiaoEvidenceRequiresReview() {
        val evaluation = NotificationCaptureEvaluator.evaluate(
            payload(
                packageName = "com.jd.jrapp",
                title = "京东金融",
                text = "付款成功，金额¥599.00"
            )
        )

        assertEquals(NotificationCaptureDecision.REQUIRES_REVIEW, evaluation.decision)
        assertNull(evaluation.parsedEvent)
    }

    @Test
    fun failedPaymentIsRetainedWithoutLedgerEvent() {
        val evaluation = NotificationCaptureEvaluator.evaluate(
            payload(text = "付款失败，金额¥43.80，商家：测试商户")
        )

        assertEquals(NotificationCaptureDecision.REJECTED_FAILURE, evaluation.decision)
        assertNull(evaluation.parsedEvent)
    }

    @Test
    fun unknownPlatformRequiresReviewRatherThanGuessing() {
        val evaluation = NotificationCaptureEvaluator.evaluate(
            payload(packageName = "com.example.unknown", title = "消费提醒", text = "支付成功，金额¥88.00")
        )

        assertEquals(NotificationCaptureDecision.REQUIRES_REVIEW, evaluation.decision)
        assertNull(evaluation.parsedEvent)
    }

    @Test
    fun repaymentRemainsRecordedAsNonSpendingEvent() {
        val evaluation = NotificationCaptureEvaluator.evaluate(
            payload(
                packageName = "com.jd.jrapp",
                title = "京东白条",
                text = "白条自动还款成功，金额¥599.00"
            )
        )

        assertEquals(NotificationCaptureDecision.IMPORTED, evaluation.decision)
        assertEquals(EventType.REPAYMENT, evaluation.parsedEvent!!.eventType)
        assertEquals(false, evaluation.parsedEvent.includedInSpending)
    }

    @Test
    fun refundAndTransferRemainRecordedAsNonSpendingEvents() {
        val refund = NotificationCaptureEvaluator.evaluate(
            payload(text = "退款成功，已退回¥43.80，商家：测试商户")
        )
        val transfer = NotificationCaptureEvaluator.evaluate(
            payload(text = "转账给张三 ¥200.00 已完成")
        )

        assertEquals(NotificationCaptureDecision.IMPORTED, refund.decision)
        assertEquals(EventType.REFUND, refund.parsedEvent!!.eventType)
        assertEquals(false, refund.parsedEvent.includedInSpending)
        assertEquals(NotificationCaptureDecision.IMPORTED, transfer.decision)
        assertEquals(EventType.TRANSFER, transfer.parsedEvent!!.eventType)
        assertEquals(false, transfer.parsedEvent.includedInSpending)
    }

    private fun payload(
        packageName: String = "com.eg.android.AlipayGphone",
        title: String = "支付宝",
        text: String,
        notificationKey: String = "test-key"
    ) = NotificationCapturePayload(
        packageName = packageName,
        appName = title,
        notificationKey = notificationKey,
        channelId = "payment",
        channelName = "支付通知",
        title = title,
        text = text,
        timestamp = 1_000L
    )
}
