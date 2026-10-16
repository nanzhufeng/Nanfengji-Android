package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CorrectionLearningRecordPresentationTest {
    @Test fun categoryCorrectionShowsRemarkContextWithoutClaimingTheUserEditedRemark() {
        val item = CorrectionLearningRecordPresentation.visibleItems(listOf(event(
            "BLOCKED_NEEDS_SEMANTIC", safeProductSemantic = "").copy(originalRemark = "", correctedRemark = "虚构鲜汤餐馆"))).single()
        assertEquals("分类依据已保存", item.statusLabel)
        assertEquals("分类依据备注：虚构鲜汤餐馆", item.remarkText)
        assertEquals("备注依据：虚构鲜汤餐馆", item.productText)
    }

    @Test
    fun retainedSampleShowsRemarkProductsWithoutRepeatingTheStatus() {
        val item = CorrectionLearningRecordPresentation.visibleItems(
            listOf(event(status = "RETAINED_FOR_MORE_EVIDENCE", safeProductSemantic = "新鲜金黄大香蕉等12件商品"))
        ).single()

        assertEquals("未形成规则", item.statusLabel)
        assertEquals("备注依据：新鲜金黄大香蕉等12件商品", item.productText)
        assertEquals("分类：购物消费/日用百货 → 饮食消费/零食水果", item.categoryText)
    }

    @Test
    fun unchangedHistoricalBackfillDoesNotOccupyTheCorrectionLearningList() {
        val visibleItems = CorrectionLearningRecordPresentation.visibleItems(
            listOf(
                event(
                    status = "BACKFILLED_LOCAL",
                    originalL1 = L1Category.TRANSPORT,
                    originalL2 = "飞机出行",
                    correctedL1 = L1Category.TRANSPORT,
                    correctedL2 = "飞机出行"
                )
            )
        )

        assertTrue(visibleItems.isEmpty())
    }

    @Test
    fun typeOnlyCorrectionRemainsVisibleWithFourTypeTerminology() {
        val before = event("QUEUED")
        val item = CorrectionLearningRecordPresentation.visibleItems(listOf(before.copy(
            originalL1 = before.correctedL1, originalL2 = before.correctedL2,
            originalEventType = com.nanzhufeng.expensecapture.domain.model.EventType.EXPENSE,
            correctedEventType = com.nanzhufeng.expensecapture.domain.model.EventType.TRANSFER))).single()
        assertEquals("收支类型：支出 → 余额（储蓄转移）", item.eventTypeText)
    }

    @Test
    fun fieldOnlyCorrectionsShowActualValuesIncludingClearedRemark() {
        val before = event("QUEUED")
        val item = CorrectionLearningRecordPresentation.visibleItems(listOf(before.copy(
            originalL1 = before.correctedL1, originalL2 = before.correctedL2,
            originalSource = SourceType.IMAGE, correctedSource = SourceType.TAOBAO,
            originalCurrencyCode = "CNY", correctedCurrencyCode = "USD",
            originalRemark = "咖啡会员", correctedRemark = ""))).single()
        assertTrue(item.platformText!!.contains("淘宝"))
        assertEquals("币种：CNY → USD", item.currencyText)
        assertEquals("备注：咖啡会员 → （空）", item.remarkText)
    }

    private fun event(
        status: String,
        safeProductSemantic: String = "测试商品",
        originalL1: L1Category = L1Category.SHOPPING,
        originalL2: String = "日用百货",
        correctedL1: L1Category = L1Category.FOOD,
        correctedL2: String = "零食水果"
    ) = CorrectionLearningEventEntity(
        id = 1,
        expenseId = 10,
        revision = 1,
        sourceType = SourceType.WECHAT_PAY,
        originalL1 = originalL1,
        originalL2 = originalL2,
        correctedL1 = correctedL1,
        correctedL2 = correctedL2,
        decisionSource = "AUTOMATIC",
        normalizedMerchant = "测试超市",
        safeProductSemantic = safeProductSemantic,
        evidenceState = "READY",
        consentAtCreation = true,
        localApplied = true,
        status = status,
        createdAt = 1_000L,
        updatedAt = 1_000L
    )
}
