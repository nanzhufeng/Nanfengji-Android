package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiPersonalLearningContextTest {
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
