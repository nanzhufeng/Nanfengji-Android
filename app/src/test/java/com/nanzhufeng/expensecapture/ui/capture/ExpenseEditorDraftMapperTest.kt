package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseEditorDraftMapperTest {
    @Test fun editingWithoutDirectoryContextMustPreserveTheStoredCategory() {
        assertEquals("饮料", expense(userRemark = "备注").copy(l2Category = "饮料").toEditorDraft().l2Category)
    }

    @Test
    fun persistedExpenseMapsOnlyEditableValuesAndResolvedRemark() {
        val draft = expense(userRemark = " 最终备注 ").toEditorDraft(com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog.defaults())

        assertEquals(9L, draft.expenseId)
        assertEquals(18.8, draft.amount, 0.0)
        assertEquals("测试商户", draft.merchant)
        assertEquals("最终备注", draft.userRemark)
        assertEquals(L1Category.FOOD, draft.l1Category)
        assertEquals("外卖", draft.l2Category)
        assertEquals(1_234L, draft.timestamp)
    }

    private fun expense(userRemark: String?) = ExpenseEntity(
        id = 9L,
        amount = 18.8,
        merchant = "测试商户",
        normalizedMerchant = "测试商户",
        rawText = "OCR 原始证据不得进入编辑草稿",
        userRemark = userRemark,
        l1Category = L1Category.FOOD,
        l2Category = "外卖聚餐",
        region = Region.CN,
        timestamp = 1_234L,
        source = SourceType.IMAGE,
        confidence = 0.9,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "test:9"
    )
}
