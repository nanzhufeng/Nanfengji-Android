package com.nanzhufeng.expensecapture.domain.ledger.mutation

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LedgerMutationModelsTest {
    @Test
    fun newManualDraftHasNoPersistedIdentityAndBlankRemark() {
        val draft = ExpenseEditorDraft.newManual(
            now = 1_234L,
            l2Category = "外卖聚餐"
        )

        assertNull(draft.expenseId)
        assertEquals(0.0, draft.amount, 0.0)
        assertEquals("手动消费", draft.merchant)
        assertEquals("", draft.userRemark)
        assertEquals(L1Category.FOOD, draft.l1Category)
        assertEquals("外卖聚餐", draft.l2Category)
        assertEquals(Region.CN, draft.region)
        assertEquals(1_234L, draft.timestamp)
        assertEquals(SourceType.MANUAL, draft.source)
        assertEquals(EventType.EXPENSE, draft.eventType)
    }

    @Test
    fun duplicateResultAlwaysCarriesExistingExpenseId() {
        val result = LedgerMutationResult.Duplicate(13_230L)

        assertEquals(13_230L, result.expenseId)
    }
}
