package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisDecision
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiFallbackPolicyTest {
    @Test
    fun readyTransactionWithOtherCategoryStillRequestsModelSemanticFallback() {
        assertTrue(
            ScreenshotAiFallbackPolicy.shouldEnrich(
                ScreenshotAnalysisDecision.READY_TO_WRITE,
                event(L1Category.OTHER_ABNORMAL, "其他消费", ""),
                "账单详情\n示例服务\n-20.00\n交易成功"
            )
        )
    }

    @Test
    fun structuredProductWithoutReadableRemarkRequestsModelSemanticFallback() {
        assertTrue(
            ScreenshotAiFallbackPolicy.shouldEnrich(
                ScreenshotAnalysisDecision.READY_TO_WRITE,
                event(L1Category.DIGITAL_SERVICE, "网络服务", ""),
                "账单详情\n商品说明：托管套餐\n交易成功"
            )
        )
    }

    @Test
    fun resolvedDirectSemanticStillRequestsConfiguredModelForTransactionPage() {
        assertTrue(
            ScreenshotAiFallbackPolicy.shouldEnrich(
                ScreenshotAnalysisDecision.READY_TO_WRITE,
                event(L1Category.DIGITAL_SERVICE, "网络服务", "阿里云服务购买"),
                "账单详情\n商品说明：充值：阿里云服务购买\n交易成功"
            )
        )
    }

    private fun event(l1: L1Category, l2: String, ledgerNote: String) = ParsedExpenseEvent(
        amount = 20.0,
        merchant = "示例服务",
        normalizedMerchant = "示例服务",
        rawText = "",
        l1Category = l1,
        l2Category = l2,
        region = Region.CN,
        timestamp = 0L,
        sourceType = SourceType.ALIPAY,
        eventType = EventType.EXPENSE,
        confidence = 1.0,
        ledgerNote = ledgerNote
    )
}
