package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseCardRemarkTest {
    @Test
    fun legacyMerchantAndRawTextAreTheSameRemarkInLedgerAndEditor() {
        val expense = expense(rawText = "旧备注", userRemark = null)

        assertEquals("原商户 · 旧备注", ledgerRemarkForDisplay(expense))
        assertEquals("原商户 · 旧备注", ledgerRemarkForEditing(expense))
    }

    @Test
    fun legacyBlankRawTextUsesTheExistingLedgerRemarkInEditor() {
        val expense = expense(rawText = "", userRemark = null)

        assertEquals("原商户", ledgerRemarkForDisplay(expense))
        assertEquals("原商户", ledgerRemarkForEditing(expense))
    }

    @Test
    fun explicitUserRemarkReplacesAllLegacyRemarkParts() {
        val expense = expense(rawText = "旧备注", userRemark = "新备注")

        assertEquals("新备注", ledgerRemarkForDisplay(expense))
        assertEquals("新备注", ledgerRemarkForEditing(expense))
    }

    @Test
    fun explicitlyClearedRemarkDoesNotFallBackToMerchant() {
        val expense = expense(rawText = "旧备注", userRemark = "")

        assertEquals(null, ledgerRemarkForDisplay(expense))
        assertEquals("", ledgerRemarkForEditing(expense))
    }

    @Test
    fun editingTwiceKeepsOnlyTheSecondRemark() {
        val first = LedgerRemarkPolicy.withUserRemark(
            expense(rawText = "历史备注", userRemark = null),
            "第一次备注"
        )
        val second = LedgerRemarkPolicy.withUserRemark(first, "第二次备注")

        assertEquals("第二次备注", second.userRemark)
        assertEquals("第二次备注", LedgerRemarkPolicy.resolve(second))
        assertEquals("历史备注", second.rawText)
        assertEquals("原商户", second.merchant)
    }

    @Test
    fun legacyRemarkStartingWithMerchantIsNotRepeated() {
        val expense = expense(rawText = "原商户 · 旧备注", userRemark = null)

        assertEquals("原商户 · 旧备注", LedgerRemarkPolicy.resolve(expense))
    }

    private fun expense(
        rawText: String = "",
        userRemark: String? = null
    ) = ExpenseEntity(
        amount = 12.0,
        merchant = "原商户",
        normalizedMerchant = "原商户",
        rawText = rawText,
        userRemark = userRemark,
        l1Category = L1Category.SHOPPING,
        l2Category = "电商购物",
        region = Region.CN,
        timestamp = 1_000L,
        source = SourceType.MANUAL,
        confidence = 1.0,
        userCorrected = true,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "remark-test"
    )
}
