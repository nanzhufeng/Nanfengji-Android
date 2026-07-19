package com.nanzhufeng.expensecapture.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticCategoryDecisionCoreTest {
    @Test
    fun meituanWithoutSpecificEvidenceDefaultsToSnackFruit() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "满佳喜超市",
                productTexts = emptyList(),
                sourceType = SourceType.MEITUAN_MONTHLY_PAY
            )
        )

        assertEquals(CategoryChoice(L1Category.FOOD, "零食水果"), result.requireChoice())
    }

    @Test
    fun specificProductsOverrideMeituanFallback() {
        assertMeituanChoice("洗发水", L1Category.SHOPPING, "个护清洁")
        assertMeituanChoice("抽纸", L1Category.SHOPPING, "日用百货")
        assertMeituanChoice("感冒药", L1Category.HEALTH, "药品")
    }

    @Test
    fun snackProductsAgreeOnSnackFruit() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "满佳喜超市",
                productTexts = listOf("QQ糖", "辣条", "雪糕"),
                sourceType = SourceType.MEITUAN_MONTHLY_PAY
            )
        )

        assertEquals(CategoryChoice(L1Category.FOOD, "零食水果"), result.requireChoice())
    }

    @Test
    fun conflictingSpecificProductsRequireReviewInsteadOfUsingOneKeywordAsTheStandard() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "满佳喜超市",
                productTexts = listOf("辣条", "抽纸"),
                sourceType = SourceType.MEITUAN_MONTHLY_PAY
            )
        )

        assertTrue(result is AutomaticCategoryDecision.ReviewRequired)
    }

    @Test
    fun jdAndTaobaoDoNotInheritMeituanFallback() {
        val jd = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput("满佳喜超市", emptyList(), SourceType.JD_BAITIAO)
        )
        val taobao = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput("满佳喜超市", emptyList(), SourceType.TAOBAO)
        )

        assertTrue(jd is AutomaticCategoryDecision.ReviewRequired)
        assertTrue(taobao is AutomaticCategoryDecision.ReviewRequired)
    }

    private fun assertMeituanChoice(product: String, l1: L1Category, l2: String) {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "满佳喜超市",
                productTexts = listOf(product),
                sourceType = SourceType.MEITUAN_MONTHLY_PAY
            )
        )
        assertEquals(CategoryChoice(l1, l2), result.requireChoice())
    }
}

private fun AutomaticCategoryDecision.requireChoice(): CategoryChoice = when (this) {
    is AutomaticCategoryDecision.Resolved -> choice
    is AutomaticCategoryDecision.ReviewRequired -> error("expected a resolved category, got $candidates")
}
