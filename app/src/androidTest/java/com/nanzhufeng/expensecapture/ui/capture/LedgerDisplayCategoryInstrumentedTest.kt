package com.nanzhufeng.expensecapture.ui.capture

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LedgerDisplayCategoryInstrumentedTest {
    @Test
    fun ledgerDisplayUsesStoredCategoryBeforeRawTextHint() {
        val expense = ExpenseEntity(
            amount = 299.0,
            merchant = "XUMA25F/W卫衣",
            normalizedMerchant = "xuma25fw卫衣",
            rawText = "11/17 21:47|XUMA25F/W卫衣 | 交通 | -¥299.00",
            l1Category = L1Category.SHOPPING,
            l2Category = "衣物鞋包",
            region = Region.CN,
            timestamp = 1_000L,
            source = SourceType.IMAGE,
            confidence = 0.6,
            eventType = EventType.EXPENSE,
            includedInSpending = true,
            dedupGroupId = "image-xuma"
        )

        val category = ledgerDisplayCategoryForLedger(expense)

        assertEquals(L1Category.SHOPPING, category.l1)
        assertEquals("衣物鞋包", category.l2)
    }
}
