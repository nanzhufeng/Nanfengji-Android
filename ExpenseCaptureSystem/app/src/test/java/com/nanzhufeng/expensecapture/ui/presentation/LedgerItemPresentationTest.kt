package com.nanzhufeng.expensecapture.ui.presentation

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerItemPresentationTest {
    @Test
    fun explicitUserRemarkIsTheOnlyRemarkShownInMetadata() {
        val presentation = expense(userRemark = "最后备注", rawText = "旧备注")
            .toLedgerItemPresentation(ZoneId.of("Asia/Shanghai"))

        assertEquals("电商购物", presentation.title)
        assertTrue(presentation.metaLine.endsWith("最后备注"))
        assertTrue(!presentation.metaLine.contains("旧备注"))
        assertEquals("120.00", presentation.amountText)
        assertNull(presentation.refundSummary)
    }

    @Test
    fun refundPresentationUsesNetAmountAndKeepsOriginalBreakdown() {
        val presentation = expense(userRemark = "", refundAmount = 45.0)
            .toLedgerItemPresentation(ZoneId.of("Asia/Shanghai"))

        assertEquals("75.00", presentation.amountText)
        assertEquals("原 120.00 / 退 45.00", presentation.refundSummary)
        assertTrue(!presentation.metaLine.contains("旧备注"))
    }

    @Test
    fun legacyRowUsesSameRemarkFallbackAsEditor() {
        val presentation = expense(userRemark = null, rawText = "旧备注")
            .toLedgerItemPresentation(ZoneId.of("Asia/Shanghai"))

        assertTrue(presentation.metaLine.endsWith("原商户 · 旧备注"))
    }

    private fun expense(
        userRemark: String?,
        rawText: String = "旧备注",
        refundAmount: Double = 0.0
    ): ExpenseEntity = ExpenseEntity(
        id = 7L,
        amount = 120.0,
        refundAmount = refundAmount,
        merchant = "原商户",
        normalizedMerchant = "原商户",
        rawText = rawText,
        userRemark = userRemark,
        l1Category = L1Category.SHOPPING,
        l2Category = "电商购物",
        region = Region.CN,
        timestamp = 1_788_332_400_000L,
        source = SourceType.MANUAL,
        confidence = 1.0,
        userCorrected = true,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "presentation-test"
    )
}
