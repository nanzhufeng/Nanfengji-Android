package com.nanzhufeng.expensecapture.ui.common

import com.nanzhufeng.expensecapture.feedback.*
import org.junit.Assert.*
import org.junit.Test

class DynamicIslandCompactNoticeTest {
    @Test fun batchResultRetainsItsOnlyUsefulInformationWithoutAnExpansion() {
        val notice = IslandNotice("已修改 2 条分类")
        assertEquals("已修改 2 条分类", notice.compactLabel)
        assertFalse(notice.hasDetails)
        assertNull(notice.detail)
    }

    @Test fun ordinarySuccessKeepsItsSpecificResultInsteadOfGenericCompletedLabel() {
        assertEquals("已删除 3 条流水", IslandNotice("已删除 3 条流水", kind = IslandKind.SUCCESS).compactLabel)
        assertFalse(IslandNotice("这是一条超过五个字的普通提示").hasDetails)
        assertTrue(IslandNotice("导出失败", detail = "目标目录不可写").hasDetails)
    }

    @Test fun captureReviewStaysCompactAndKeepsItsPrimaryAction() {
        var opened = false
        val notice = IslandNotice("待核对", detail = "证据已保留", kind = IslandKind.REVIEW,
            compactOnly = true, actions = listOf(IslandAction("人工核对") { opened = true }))
        assertEquals("人工核对", notice.compactLabel)
        assertFalse(notice.hasDetails)
        notice.actions.first().invoke()
        assertTrue(opened)
    }

    @Test fun capsuleUsesContentWidthWithACameraGapAndAnUpperBound() {
        assertEquals(96f, IslandLayoutPolicy.compactWidthDp(48f, 0f, 412f), 0.01f)
        assertEquals(80f, IslandLayoutPolicy.compactWidthDp(10f, 0f, 412f), 0.01f)
        assertEquals(152f, IslandLayoutPolicy.compactWidthDp(48f, 24f, 412f), 0.01f)
        assertEquals(280f, IslandLayoutPolicy.compactWidthDp(600f, 24f, 412f), 0.01f)
        assertEquals(30f, IslandLayoutPolicy.compactHeightDp)
    }
    @Test fun captureCapsuleMatchesReferenceAndKeepsBothIconsOutsideCamera() {
        assertEquals(100f, IslandLayoutPolicy.captureWidthDp(0f, 813f), .01f)
        assertEquals(100f, IslandLayoutPolicy.captureWidthDp(24f, 412f), .01f)
        val wideCamera = 60f
        val width = IslandLayoutPolicy.captureWidthDp(wideCamera, 412f)
        assertTrue((width - wideCamera) / 2f >= 16f + 10f + 4f)
        assertTrue(IslandLayoutPolicy.captureWidthDp(wideCamera, 120f) <= 88f)
    }

    @Test fun captureHeightIsIdenticalAcrossInnerAndOuterCutoutBounds() {
        assertEquals(30f, IslandLayoutPolicy.compactHeightDp(true, 0f, 1f), .01f)
        assertEquals(30f, IslandLayoutPolicy.compactHeightDp(true, 36f, 1f), .01f)
        assertEquals(30f, IslandLayoutPolicy.compactHeightDp(true, 36f, 1.5f), .01f)
        assertEquals(42f, IslandLayoutPolicy.compactHeightDp(false, 36f, 1f), .01f)
    }

}
