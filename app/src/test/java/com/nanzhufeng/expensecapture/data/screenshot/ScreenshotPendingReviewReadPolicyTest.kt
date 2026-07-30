package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ScreenshotPendingReviewReadPolicyTest {
    @Test
    fun `stale false merchant conflict is reclassified without changing stored evidence`() {
        val original = pendingCase(
            "服务超20分钟免单12:27后送达赔2.1元可叠加红包",
            "闪购南枫牛肉汤(星河中心店)"
        )

        val current = ScreenshotPendingReviewReadPolicy.apply(original)

        assertEquals("闪购南枫牛肉汤(星河中心店)", current.draft.merchant)
        assertEquals(CaptureReviewIssueCode.STATUS_UNCERTAIN, current.reasonCode)
        assertFalse(current.issues.any { it.code == CaptureReviewIssueCode.MERCHANT_CONFLICT })
        assertEquals(true, current.draft.canConfirmDirectly)
        assertEquals(original.createdAt, current.createdAt)
        assertEquals(original.updatedAt, current.updatedAt)
    }

    @Test
    fun `two real merchant entities remain a conflict`() {
        val original = pendingCase("甲餐厅", "乙餐厅")

        val current = ScreenshotPendingReviewReadPolicy.apply(original)

        assertEquals(original, current)
    }

    private fun pendingCase(vararg merchants: String) = CaptureReviewCase(
        taskKey = "screenshot:251",
        sourceKind = CaptureReviewSourceKind.SCREENSHOT,
        sourceEvidenceId = 251L,
        state = CaptureReviewState.PENDING,
        reasonCode = CaptureReviewIssueCode.MERCHANT_CONFLICT,
        reasonMessage = "识别到多个商户，无法确认实际收款方",
        draft = CaptureReviewDraft(
            amount = 41.9,
            timestamp = 1_785_124_367_216L,
            rawText = "订单页原始 OCR"
        ),
        issues = listOf(
            CaptureReviewIssue(
                code = CaptureReviewIssueCode.MERCHANT_CONFLICT,
                message = "识别到多个商户，无法确认实际收款方",
                candidateValues = merchants.toList()
            )
        ),
        createdAt = 1_000L,
        updatedAt = 1_000L
    )
}
