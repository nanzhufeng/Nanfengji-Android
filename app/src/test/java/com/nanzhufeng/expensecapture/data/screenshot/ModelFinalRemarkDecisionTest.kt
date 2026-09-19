package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate
import org.junit.Assert.*
import org.junit.Test

class ModelFinalRemarkDecisionTest {
    @Test fun incompleteTransactionKeepsIndependentFinalRemarkForReview() {
        val result = ScreenshotOrderDecisionCore.decide(input(ScreenshotAiFieldCandidate(
            merchant = "测试面馆(中心店)", productName = "牛肉面", ledgerRemark = "测试面馆(中心店)",
            eventType = "EXPENSE", categoryHint = "餐饮消费/外卖聚餐"
        )))
        assertEquals(ScreenshotLedgerAction.REVIEW_REQUIRED, result.overallAction)
        assertEquals("测试面馆(中心店)", result.reviewSuggestion?.draft?.displayRemark)
        assertEquals("牛肉面", result.reviewSuggestion?.draft?.ledgerNote)
    }

    @Test fun nonTransactionNeverCreatesAFinalRemarkRecord() {
        val result = ScreenshotOrderDecisionCore.decide(input(ScreenshotAiFieldCandidate(
            eventType = "NOT_TRANSACTION", ledgerRemark = "不应使用的文字"
        )))
        assertEquals(ScreenshotLedgerAction.NOT_TRANSACTION, result.overallAction)
        assertTrue(result.eventDecisions.isEmpty())
        assertNull(result.reviewSuggestion)
    }

    @Test fun legacyQueuedCandidateDoesNotInventFinalRemark() {
        val result = ScreenshotOrderDecisionCore.decide(input(ScreenshotAiFieldCandidate(
            merchant = "测试面馆", amount = 15.0, productName = "牛肉面", eventType = "EXPENSE",
            categoryHint = "餐饮消费/外卖聚餐"
        )))
        val event = result.eventDecisions.single().event
        assertNull(event.userRemark)
        assertEquals("牛肉面", event.ledgerNote)
    }

    private fun input(candidate: ScreenshotAiFieldCandidate) = ScreenshotOrderDecisionInput(
        capturedAt = 10_000L, candidates = emptyList(), historicalOrders = emptyList(),
        aiCandidate = candidate, modelRequired = true
    )
}
