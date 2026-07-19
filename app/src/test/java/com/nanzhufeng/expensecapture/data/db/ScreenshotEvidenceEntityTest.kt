package com.nanzhufeng.expensecapture.data.db

import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenshotEvidenceEntityTest {
    @Test
    fun keepsScreenshotIdentityAndExplanationWithoutAFileCopy() {
        val row = ScreenshotEvidenceEntity(
            mediaStoreId = 7L,
            contentUri = "content://media/7",
            capturedAt = 2_000L,
            observedAt = 2_100L,
            rawText = "交易成功 ¥17.50 美团月付",
            decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
            decisionReason = "缺少可确认商户或订单明细"
        )

        assertEquals("content://media/7", row.contentUri)
        assertNull(row.linkedExpenseId)
        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, row.decision)
        assertEquals("", row.analysisSummary)
    }
}
