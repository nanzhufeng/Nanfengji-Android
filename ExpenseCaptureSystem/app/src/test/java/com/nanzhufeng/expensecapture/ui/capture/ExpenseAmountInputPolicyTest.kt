package com.nanzhufeng.expensecapture.ui.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseAmountInputPolicyTest {
    @Test
    fun preservesCurrentOperatorAndSingleDecimalInputRules() {
        assertEquals("12.34", sequence("", "1", "2", ".", "3", "4", "5"))
        assertEquals("12.34+560", sequence("", "1", "2", ".", "3", "4", "+", "5", ".", "6", "0"))
        assertEquals("12-", sequence("", "1", "2", "+", "-"))
    }

    @Test
    fun evaluatesSimpleAdditionAndSubtractionWithoutChangingSignSemantics() {
        assertEquals(17.34, ExpenseAmountInputPolicy.evaluate("12.34+5"), 0.0001)
        assertEquals(7.34, ExpenseAmountInputPolicy.evaluate("12.34-5"), 0.0001)
        assertEquals(-5.60, ExpenseAmountInputPolicy.evaluate("-5.60"), 0.0001)
    }

    @Test
    fun formatsCommittedValueWithSharedMoneyPolicy() {
        assertEquals("17.90", ExpenseAmountInputPolicy.format(17.9))
    }

    private fun sequence(initial: String, vararg keys: String): String =
        keys.fold(initial, ExpenseAmountInputPolicy::append)
}
