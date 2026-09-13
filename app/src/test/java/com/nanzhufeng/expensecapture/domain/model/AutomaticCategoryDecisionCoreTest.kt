package com.nanzhufeng.expensecapture.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticCategoryDecisionCoreTest {
    @Test
    fun personalChoiceWinsOverAutomaticBreakfastSemantics() {
        val result = AutomaticCategoryDecisionCore.decide(AutomaticCategoryDecisionInput(
            merchant = "用户常买餐馆", productTexts = listOf("早餐"), sourceType = SourceType.TAOBAO,
            personalPreference = CategoryChoice(L1Category.FOOD, "外卖聚餐"),
            modelSuggestion = CategoryChoice(L1Category.FOOD, "早餐"))) as AutomaticCategoryDecision.Resolved
        assertEquals("外卖聚餐", result.choice.l2)
    }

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
    fun tissueProductVocabularyUsesOneCrossPlatformHouseholdCategory() {
        listOf("湿厕纸家庭装", "卷纸整箱", "家清纸品组合").forEach { product ->
            val result = AutomaticCategoryDecisionCore.decide(
                AutomaticCategoryDecisionInput(
                    merchant = "示例自营店",
                    productTexts = listOf(product),
                    sourceType = SourceType.JD_BAITIAO
                )
            )
            assertEquals(product, CategoryChoice(L1Category.SHOPPING, "日用百货"), result.requireChoice())
        }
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
    fun supermarketOrderUsesSnackFruitWithoutWaitingForModelOrManualReview() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "星马快送超市",
                productTexts = emptyList(),
                sourceType = SourceType.TAOBAO
            )
        )

        assertEquals(CategoryChoice(L1Category.FOOD, "零食水果"), result.requireChoice())
    }

    @Test
    fun personalHistoryOverridesTheGenericSupermarketFallback() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "星马快送超市",
                productTexts = emptyList(),
                sourceType = SourceType.TAOBAO,
                personalPreference = CategoryChoice(L1Category.SHOPPING, "日用百货")
            )
        )

        assertEquals(CategoryChoice(L1Category.SHOPPING, "日用百货"), result.requireChoice())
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
    fun supermarketMerchantClassifiesWithoutDependingOnThePlatform() {
        val jd = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput("满佳喜超市", emptyList(), SourceType.JD_BAITIAO)
        )
        val taobao = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput("满佳喜超市", emptyList(), SourceType.TAOBAO)
        )

        assertEquals(CategoryChoice(L1Category.FOOD, "零食水果"), jd.requireChoice())
        assertEquals(CategoryChoice(L1Category.FOOD, "零食水果"), taobao.requireChoice())
    }

    @Test
    fun foodDeliveryFulfillmentDefaultsToDeliveryDiningForMeituanAndTaobao() {
        val expected = CategoryChoice(L1Category.FOOD, "外卖聚餐")
        listOf(SourceType.MEITUAN_MONTHLY_PAY, SourceType.TAOBAO).forEach { source ->
            val result = AutomaticCategoryDecisionCore.decide(
                AutomaticCategoryDecisionInput(
                    merchant = "示例餐馆",
                    productTexts = emptyList(),
                    sourceType = source,
                    isFoodDeliveryOrder = true
                )
            )
            assertEquals(expected, result.requireChoice())
        }
    }

    @Test
    fun ordinaryTaobaoShoppingDoesNotInheritFoodDeliveryCategory() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "示例家居店",
                productTexts = listOf("抽纸"),
                sourceType = SourceType.TAOBAO,
                isFoodDeliveryOrder = false
            )
        )

        assertEquals(CategoryChoice(L1Category.SHOPPING, "日用百货"), result.requireChoice())
    }

    @Test
    fun organizationIdentityOverridesStalePhonePreference() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "中国共产党",
                productTexts = listOf("支付宝支付成功"),
                sourceType = SourceType.ALIPAY,
                personalPreference = CategoryChoice(L1Category.DIGITAL_SERVICE, "手机话费")
            )
        )

        assertEquals(CategoryChoice(L1Category.SOCIAL, "组织会费"), result.requireChoice())
    }

    @Test
    fun organizationDuesTermsShareOneCategoryAcrossOrganizations() {
        listOf("党费", "团费", "工会会费", "协会会费", "商会会费").forEach { product ->
            val result = AutomaticCategoryDecisionCore.decide(
                AutomaticCategoryDecisionInput(
                    merchant = "组织缴费",
                    productTexts = listOf(product),
                    sourceType = SourceType.ALIPAY
                )
            )
            assertEquals(product, CategoryChoice(L1Category.SOCIAL, "组织会费"), result.requireChoice())
        }
    }

    @Test
    fun cloudServiceProductUsesNetworkServiceWithoutMerchantSpecificRule() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "示例技术服务公司",
                productTexts = listOf("充值：云服务购买"),
                sourceType = SourceType.ALIPAY
            )
        )

        assertEquals(CategoryChoice(L1Category.DIGITAL_SERVICE, "网络服务"), result.requireChoice())
    }

    @Test
    fun modelSuggestionOnlyFillsMissingSemanticAndNeverOverridesDirectProductMeaning() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "示例技术服务公司",
                productTexts = listOf("云服务购买"),
                sourceType = SourceType.ALIPAY,
                modelSuggestion = CategoryChoice(L1Category.SHOPPING, "日用百货")
            )
        )

        assertEquals(CategoryChoice(L1Category.DIGITAL_SERVICE, "网络服务"), result.requireChoice())
    }

    @Test
    fun genericOtherModelSuggestionIsNotAResolvedCategory() {
        val result = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = "合成服务商户",
                productTexts = emptyList(),
                sourceType = SourceType.ALIPAY,
                modelSuggestion = CategoryChoice(L1Category.OTHER_ABNORMAL, "其他消费")
            )
        )

        assertTrue(result is AutomaticCategoryDecision.ReviewRequired)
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
