package com.nanzhufeng.expensecapture.domain.model

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.importexport.PortableLedgerFormat
import com.nanzhufeng.expensecapture.ui.capture.toEditorDraft
import org.junit.Assert.*
import org.junit.Test

class LatestCategorySynchronizationTest {
    @Test fun deliveryDefaultLegacyInputAndAutomaticDecisionUseCurrentName() {
        assertEquals(listOf("外卖", "烟酒茶", "零食水果", "早中晚餐"), CategoryCatalog.l2OptionsFor(L1Category.FOOD))
        assertEquals(CategoryChoice(L1Category.FOOD, "外卖"), CategoryCatalog.recognizedLabelChoice("外卖聚餐"))
        val decision = AutomaticCategoryDecisionCore.decide(AutomaticCategoryDecisionInput(
            merchant = "饭店", productTexts = listOf("下饭菜"), sourceType = SourceType.TAOBAO,
            isFoodDeliveryOrder = true)) as AutomaticCategoryDecision.Resolved
        assertEquals("外卖", decision.choice.l2)
        assertFalse(CategoryCatalog.expenseCategoryPromptSchema().contains("外卖聚餐"))
    }

    @Test fun editedHistoricalDeliveryUsesCurrentName() {
        assertEquals("外卖", expense("外卖聚餐").toEditorDraft(CategoryRuntimeCatalog.defaults()).l2Category)
    }

    @Test fun portableExportPreservesStoredLabelsWithoutDiscardingManagedCustomLeaves() {
        val categoryIndex = PortableLedgerFormat.headers.indexOf("l2Category")
        assertEquals("外卖聚餐", PortableLedgerFormat.row(expense("外卖聚餐"))[categoryIndex])
        assertEquals("公司午餐", PortableLedgerFormat.row(expense("公司午餐"))[categoryIndex])
        assertEquals("公司午餐", CategoryCatalog.normalizeStoredChoice(L1Category.FOOD, "公司午餐").l2)
    }

    private fun expense(l2: String) = ExpenseEntity(amount = 32.70, merchant = "饭店",
        normalizedMerchant = "饭店", rawText = "原始证据", l1Category = L1Category.FOOD,
        l2Category = l2, region = Region.CN, timestamp = 1_000L, source = SourceType.IMAGE,
        confidence = 1.0, eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "fixture")
}
