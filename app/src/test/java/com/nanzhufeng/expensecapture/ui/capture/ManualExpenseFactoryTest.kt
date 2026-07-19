package com.nanzhufeng.expensecapture.ui.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManualExpenseFactoryTest {
    @Test
    fun newManualDraftHasNoPersistedIdAndBlankUserRemark() {
        val draft = createNewManualExpenseDraft(emptyList(), now = 1_000L)

        assertNull(draft.expenseId)
        assertEquals("", draft.userRemark)
    }

    @Test
    fun newManualDraftKeepsPlaceholderOutOfTheRemark() {
        val draft = createNewManualExpenseDraft(emptyList(), now = 1_000L)

        assertEquals("手动消费", draft.merchant)
        assertEquals("", draft.userRemark)
    }
}
