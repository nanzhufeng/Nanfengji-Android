package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiInputMode
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeOption
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiAnalysisIdentityTest {
    @Test
    fun modelOrCategoryRulesChangeInvalidatesCachedAnalysis() {
        val qwen = config(model = "qwen-vl")
        val otherModel = config(model = "qwen-max")
        val defaultCatalog = CategoryRuntimeCatalog.defaults()
        val renamedCatalog = CategoryRuntimeCatalog.from(
            listOf(
                CategoryRuntimeOption(
                    stableKey = "l2:DIGITAL_SERVICE:default:2",
                    choice = CategoryChoice(L1Category.DIGITAL_SERVICE, "云端服务"),
                    aliases = setOf("网络服务")
                )
            )
        )

        assertNotEquals(
            ScreenshotAiAnalysisIdentity.create(qwen, defaultCatalog),
            ScreenshotAiAnalysisIdentity.create(otherModel, defaultCatalog)
        )
        assertNotEquals(
            ScreenshotAiAnalysisIdentity.create(qwen, defaultCatalog),
            ScreenshotAiAnalysisIdentity.create(qwen, renamedCatalog)
        )
    }

    @Test
    fun failedAttemptsHaveABoundedRetryInsteadOfPermanentFirstFailureLock() {
        assertTrue(ScreenshotAiRetryPolicy.canAttempt(0))
        assertTrue(ScreenshotAiRetryPolicy.canAttempt(1))
        assertFalse(ScreenshotAiRetryPolicy.canAttempt(2))
    }

    @Test
    fun unusableOperationTextAndDeletedCategoryAreNotReusableAnalysis() {
        val catalog = CategoryRuntimeCatalog.defaults()

        assertFalse(
            ScreenshotAiCandidateUsefulness.isUsable(
                ScreenshotAiFieldCandidate(merchant = "收起", categoryHint = "不存在/已删除分类"),
                catalog
            )
        )
        assertTrue(
            ScreenshotAiCandidateUsefulness.isUsable(
                ScreenshotAiFieldCandidate(categoryHint = "人情社交/组织会费"),
                catalog
            )
        )
        assertTrue(
            ScreenshotAiCandidateUsefulness.isUsable(
                ScreenshotAiFieldCandidate(amount = 4.8),
                catalog
            )
        )
    }

    private fun config(model: String) = ScreenshotAiProviderConfig(
        providerId = ScreenshotAiProviderId.QWEN,
        enabled = true,
        baseUrl = "https://dashscope.example/v1",
        model = model,
        inputMode = ScreenshotAiInputMode.OCR_TEXT_ONLY
    )
}
