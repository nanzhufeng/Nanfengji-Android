package com.nanzhufeng.expensecapture.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryLearningContractTest {
    @Test
    fun `snack and beverage evidence conflicts require review rather than keyword order`() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "示例闪购店",
                productTexts = listOf("辣条", "奶茶"),
                sourceType = SourceType.MEITUAN_MONTHLY_PAY
            )
        )

        assertTrue(result is AutomaticCategoryDecision.ReviewRequired)
    }

    @Test
    fun `model APIs use AI while known subscriptions and OpenRouter keep their categories`() {
        assertTrue(CategoryCatalog.l2OptionsFor(L1Category.MEMBERSHIP).containsAll(listOf("AI", "OpenRouter", "ChatGPT", "Claude")))
        assertEquals(CategoryChoice(L1Category.MEMBERSHIP, "AI"), CategoryClassifier.classifyExpense(merchant = "Claude API"))
        assertEquals(CategoryChoice(L1Category.MEMBERSHIP, "ChatGPT"), CategoryClassifier.classifyExpense(merchant = "ChatGPT Plus"))
        assertEquals(CategoryChoice(L1Category.MEMBERSHIP, "Claude"), CategoryClassifier.classifyExpense(merchant = "Claude Pro"))
        assertEquals(CategoryChoice(L1Category.MEMBERSHIP, "OpenRouter"), CategoryClassifier.classifyExpense(merchant = "OpenRouter"))
    }
}
