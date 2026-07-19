package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseEditInteractionPolicyTest {
    @Test
    fun zeroAndNegativeAmountsCannotBeSaved() {
        assertFalse(ExpenseEditInteractionPolicy.canSave(""))
        assertFalse(ExpenseEditInteractionPolicy.canSave("0"))
        assertFalse(ExpenseEditInteractionPolicy.canSave("-5"))
        assertTrue(ExpenseEditInteractionPolicy.canSave("12.30"))
    }

    @Test
    fun eachEntryTypeExplainsItsOwnLedgerEffect() {
        val descriptions = listOf(
            EventType.EXPENSE,
            EventType.INCOME,
            EventType.TRANSFER,
            EventType.REFUND
        ).map(ExpenseEditInteractionPolicy::description)

        assertTrue(descriptions.toSet().size == descriptions.size)
        assertTrue(descriptions[0].contains("支出"))
        assertTrue(descriptions[1].contains("收入"))
        assertTrue(descriptions[2].contains("余额"))
        assertTrue(descriptions[3].contains("退款"))
    }

    @Test
    fun selectingPrimaryCategoryPrefillsTheBestAvailableSecondaryCategory() {
        assertEquals(
            "饮料咖啡",
            ExpenseEditInteractionPolicy.recommendedL2(
                l1 = L1Category.FOOD,
                availableOptions = listOf("外卖聚餐", "饮料咖啡", "正餐"),
                merchant = "",
                note = "下午买了一杯咖啡"
            )
        )
        assertEquals(
            "电商购物",
            ExpenseEditInteractionPolicy.recommendedL2(
                l1 = L1Category.SHOPPING,
                availableOptions = listOf("电商购物", "日用百货"),
                merchant = "手动记账",
                note = ""
            )
        )
    }
}
