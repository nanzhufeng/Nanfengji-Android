package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiPersonalLearningContextTest {
    @Test fun `duplicate rendered hints are sent once while conflicting conditions stay separate`() {
        val event = CorrectionLearningEventEntity(expenseId = 1, revision = 1, sourceType = SourceType.TAOBAO,
            originalL1 = L1Category.FOOD, originalL2 = "早中晚餐", correctedL1 = L1Category.FOOD,
            correctedL2 = "外卖", decisionSource = "USER_EDIT", normalizedMerchant = "测试餐厅",
            safeProductSemantic = "牛肉饭", evidenceState = "RETAINED", consentAtCreation = true,
            localApplied = true, status = "QUEUED", createdAt = 1, updatedAt = 1,
            originalSource = SourceType.TAOBAO, correctedSource = SourceType.TAOBAO,
            originalCurrencyCode = "CNY", correctedCurrencyCode = "CNY")
        val different = event.copy(expenseId = 3, originalSource = SourceType.IMAGE, correctedSource = SourceType.IMAGE)
        val conflict = event.copy(expenseId = 4, correctedL2 = "零食水果")
        val single = ScreenshotAiPersonalLearningContext.build(listOf(event, different, conflict), emptyList())
        val repeated = ScreenshotAiPersonalLearningContext.build(listOf(event, event.copy(expenseId = 2), different, conflict), emptyList())
        org.junit.Assert.assertEquals(single, repeated)
        org.junit.Assert.assertEquals(3, repeated.lines().size)
        assertTrue(repeated.contains("IMAGE") && repeated.contains("零食水果"))
    }

    @Test
    fun `latest correction overrides older analyzed sample and external remarks are sanitized`() {
        val old = CorrectionLearningEventEntity(expenseId = 42, revision = 1, sourceType = SourceType.IMAGE,
            originalL1 = L1Category.FOOD, originalL2 = "饮料咖啡", correctedL1 = L1Category.FOOD,
            correctedL2 = "饮料咖啡", decisionSource = "USER_EDIT", normalizedMerchant = "咖啡店",
            safeProductSemantic = "咖啡月卡会员", evidenceState = "MISSING", consentAtCreation = true,
            localApplied = true, status = "ANALYZED", createdAt = 1, updatedAt = 1,
            originalSource = SourceType.IMAGE, correctedSource = SourceType.TAOBAO,
            originalCurrencyCode = "CNY", correctedCurrencyCode = "USD",
            originalRemark = "咖啡会员", correctedRemark = "旧备注")
        val latest = old.copy(revision = 2, correctedRemark = "咖啡订阅\n电话 13812345678\n邮箱 private@example.test")
        val context = ScreenshotAiPersonalLearningContext.build(listOf(old, latest), emptyList())
        assertTrue(context.contains("咖啡订阅"))
        assertTrue(context.contains("币种修正=USD"))
        assertTrue(context.contains("平台修正=TAOBAO"))
        assertTrue(!context.contains("旧备注"))
        assertTrue(!context.contains("13812345678") && !context.contains("private@example.test"))
        assertTrue(ScreenshotAiPersonalLearningContext.build(listOf(latest.copy(consentAtCreation = false)), emptyList()).isBlank())
    }

    @Test
    fun `a correction sample remains available for model inference when no exact rule exists`() {
        val context = ScreenshotAiPersonalLearningContext.build(
            correctionEvents = listOf(
                CorrectionLearningEventEntity(
                    expenseId = 42L,
                    revision = 1,
                    sourceType = SourceType.TAOBAO,
                    originalL1 = L1Category.FOOD,
                    originalL2 = "早餐",
                    correctedL1 = L1Category.FOOD,
                    correctedL2 = "外卖聚餐",
                    decisionSource = "USER_EDIT",
                    normalizedMerchant = "湘当有饭",
                    safeProductSemantic = "湘菜外卖",
                    evidenceState = "RETAINED",
                    consentAtCreation = true,
                    localApplied = true,
                    status = "QUEUED",
                    createdAt = 1L,
                    updatedAt = 1L
                )
            ),
            rules = emptyList()
        )

        assertTrue(context.contains("修正样本：商户=湘当有饭"))
        assertTrue(context.contains("商品=湘菜外卖"))
        assertTrue(context.contains("用户分类=饮食消费/外卖聚餐"))
    }
}
