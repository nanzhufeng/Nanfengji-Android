package com.nanzhufeng.expensecapture.domain.capture.review

import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureReviewPrefillPolicyTest {
    @Test fun currentCustomCategoryIsPreservedInStoredModelDrafts() {
        val catalog = com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog.from(listOf(
            com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeOption("tea", com.nanzhufeng.expensecapture.domain.model.CategoryChoice(L1Category.FOOD, "烟酒茶"), setOf("饮料")),
            com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeOption("custom", com.nanzhufeng.expensecapture.domain.model.CategoryChoice(L1Category.FOOD, "饮料"))))
        val item = reviewCase(CaptureReviewDraft(l1Category = L1Category.FOOD, l2Category = "饮料"),
            listOf(CaptureReviewIssue(CaptureReviewIssueCode.MODEL_FAILURE, "模型字段缺失")))
        assertEquals("饮料", CaptureReviewPrefillPolicy.seed(item, catalog).draft.l2Category)
    }

    @Test
    fun currentFieldsReplaceHistoricalMissingCategoryWarningWithoutErasingAudit() {
        val reason = "DeepSeek 已返回结果，但缺少有效字段：分类；OpenRouter 已拒绝该 Key 的模型访问"
        val stored = CaptureReviewDraft(merchant = "Pockyt Shop", amount = 671.38, timestamp = 123L)
        val item = reviewCase(stored, listOf(CaptureReviewIssue(CaptureReviewIssueCode.MODEL_FAILURE, reason)))
        val current = stored.copy(l1Category = L1Category.MEMBERSHIP, l2Category = "Apple")
        val catalog = com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog.defaults()
        assertEquals("请补充或修正：分类。已识别的信息已保留。", CaptureReviewEditingPolicy.statusMessage(item, stored, catalog))
        assertEquals("当前信息已齐全，请核对后确认录入。", CaptureReviewEditingPolicy.statusMessage(item, current, catalog))
        assertEquals(reason, item.reasonMessage)
        assertEquals("请补充或修正：金额。已识别的信息已保留。", CaptureReviewEditingPolicy.statusMessage(item, current.copy(amount = null), catalog))
        assertEquals("请补充或修正：分类。已识别的信息已保留。", CaptureReviewEditingPolicy.statusMessage(item, current.copy(l2Category = "已删除的分类"), catalog))
    }

    @Test
    fun modelFailureDoesNotRunLocalBreakfastPrefill() {
        val item = reviewCase(CaptureReviewDraft(rawText = "订单信息 实付35.6 早餐 外卖"),
            listOf(CaptureReviewIssue(CaptureReviewIssueCode.MODEL_FAILURE, "智谱 1210")))
        val seed = CaptureReviewPrefillPolicy.seed(item)
        org.junit.Assert.assertNull(seed.draft.l1Category)
        org.junit.Assert.assertNull(seed.draft.l2Category)
        org.junit.Assert.assertNull(seed.draft.merchant)
    }

    @Test
    fun incompleteStoredDraftOpensEditorEvenWhenPrefillCanSuggestItsMissingCategory() {
        val stored = CaptureReviewDraft(
            merchant = "星马快送超市（相城店）",
            amount = 22.94,
            timestamp = 123L,
            ledgerNote = "新鲜金黄大香蕉等12件商品"
        )
        val prefilled = stored.copy(
            l1Category = L1Category.FOOD,
            l2Category = "零食水果"
        )

        assertTrue(
            CaptureReviewEditingPolicy.shouldShowEditor(
                storedDraft = stored,
                prefilledDraft = prefilled,
                hasMultipleCandidates = false
            )
        )
        assertTrue(CaptureReviewEditingPolicy.shouldSubmitEditedDraft(stored, prefilled, editing = false))
    }

    @Test
    fun multipleCandidatesKeepAllChoicesAndPrefillTheRecommendedCompleteOrder() {
        val seed = CaptureReviewPrefillPolicy.seed(
            reviewCase(
                draft = CaptureReviewDraft(timestamp = 123L),
                issues = listOf(
                    CaptureReviewIssue(
                        CaptureReviewIssueCode.MERCHANT_CONFLICT,
                        "商户冲突",
                        listOf("闪购用户专享推荐查看全部", "商户：山野小馆", "城市网络科技有限公司")
                    ),
                    CaptureReviewIssue(
                        CaptureReviewIssueCode.AMOUNT_CONFLICT,
                        "金额冲突",
                        listOf("合计 ¥32.93", "实付 29.90")
                    ),
                    CaptureReviewIssue(
                        CaptureReviewIssueCode.CATEGORY_CONFLICT,
                        "分类冲突",
                        listOf("外卖", "早中晚餐")
                    )
                )
            )
        )

        assertEquals(listOf("山野小馆", "城市网络科技有限公司"), seed.merchantCandidates)
        assertEquals(listOf(32.93, 29.90), seed.amountCandidates)
        assertEquals(listOf("外卖", "早中晚餐"), seed.categoryCandidates.map { it.l2 })
        assertEquals(null, seed.draft.merchant)
        assertEquals(32.93, seed.draft.amount)
        assertEquals(L1Category.FOOD, seed.draft.l1Category)
        assertEquals("外卖", seed.draft.l2Category)
        assertEquals(123L, seed.draft.timestamp)
    }

    @Test
    fun changingPrimaryCategoryAutomaticallySelectsAValidSecondaryCategory() {
        val recommended = CaptureReviewPrefillPolicy.recommendedL2(
            l1 = L1Category.FOOD,
            merchant = "闪购喜茶（苏州北高铁站吾悦店）",
            rawText = "鸭喜香轻柠茶 实付 ¥4.00",
            amount = 4.0,
            sourceType = com.nanzhufeng.expensecapture.domain.model.SourceType.TAOBAO
        )

        assertEquals("烟酒茶", recommended)
    }

    @Test
    fun singleCandidatePrefillsOnlyMissingFieldAndKeepsResolvedFacts() {
        val seed = CaptureReviewPrefillPolicy.seed(
            reviewCase(
                draft = CaptureReviewDraft(
                    amount = 27.25,
                    timestamp = 456L,
                    l1Category = L1Category.FOOD,
                    l2Category = "正餐"
                ),
                issues = listOf(
                    CaptureReviewIssue(
                        CaptureReviewIssueCode.MISSING_MERCHANT,
                        "商户待确认",
                        listOf("山野小馆")
                    )
                )
            )
        )

        assertEquals("山野小馆", seed.draft.merchant)
        assertEquals(27.25, seed.draft.amount)
        assertEquals(456L, seed.draft.timestamp)
        assertEquals(L1Category.FOOD, seed.draft.l1Category)
        assertEquals("早中晚餐", seed.draft.l2Category)
    }

    private fun reviewCase(
        draft: CaptureReviewDraft,
        issues: List<CaptureReviewIssue>
    ) = CaptureReviewCase(
        taskKey = "screenshot:1",
        sourceKind = CaptureReviewSourceKind.SCREENSHOT,
        sourceEvidenceId = 1L,
        state = CaptureReviewState.PENDING,
        reasonCode = issues.first().code,
        reasonMessage = issues.first().message,
        draft = draft,
        issues = issues,
        createdAt = 1L,
        updatedAt = 1L
    )
}
