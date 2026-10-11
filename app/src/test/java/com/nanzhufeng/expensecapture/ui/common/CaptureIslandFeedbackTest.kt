package com.nanzhufeng.expensecapture.ui.common

import com.nanzhufeng.expensecapture.feedback.*
import com.nanzhufeng.expensecapture.data.capture.CaptureProcessingStage
import com.nanzhufeng.expensecapture.data.screenshot.*
import org.junit.Assert.*
import org.junit.Test

class CaptureIslandFeedbackTest {
    @Test fun processingShowsActualStageWithoutInventedPercentage() {
        val notice = CaptureIslandFeedback.processing(CaptureProcessingStage.RECOGNIZING) {}
        assertEquals("正在识别支付信息", notice.title)
        assertEquals(IslandPhase.RECOGNIZING, notice.phase)
        assertNull(notice.progress)
        assertTrue(notice.compactOnly && notice.hasDetails)
        assertEquals(0L, IslandLayoutPolicy.duration(notice))
    }

    @Test fun receiptIsOnlyVisibleAfterExpansionAndModificationUsesSavedIdentity() {
        var edited = 0L
        val receipt = CaptureReceipt(42, 28.5, "CNY", "测试店", "饮食消费 / 早中晚餐", 1000)
        val notice = CaptureIslandFeedback.completed(ScreenshotCaptureFeedback(ScreenshotCaptureDecision.IMPORTED, "已取得字段", receipt = receipt), { edited = it }, {})
        assertEquals(IslandKind.SUCCESS, notice.kind)
        assertEquals("已记账", notice.title)
        assertTrue(notice.compactOnly && notice.hasDetails)
        assertTrue(notice.detail!!.contains("CNY 28.50"))
        assertEquals(2000L, IslandLayoutPolicy.duration(notice))
        notice.actions.first().invoke()
        assertEquals(42L, edited)
    }

    @Test fun duplicateNeverOffersASecondConfirmationOrClaimsToMerge() {
        val notice = CaptureIslandFeedback.completed(ScreenshotCaptureFeedback(ScreenshotCaptureDecision.DUPLICATE, "未重复入账"), {}, {})
        assertEquals(IslandKind.DUPLICATE, notice.kind)
        assertEquals(listOf("收起"), notice.actions.map { it.label })
        assertFalse(notice.title.contains("合并"))
    }
}
