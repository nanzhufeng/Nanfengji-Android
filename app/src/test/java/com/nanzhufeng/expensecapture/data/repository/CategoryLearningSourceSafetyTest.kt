package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import kotlinx.coroutines.test.runTest
import java.lang.reflect.Proxy
import org.junit.Test

class CategoryLearningSourceSafetyTest {
    private fun source(target: String) = CorrectionLearningEventEntity(id = 1, expenseId = 7, revision = 1,
        sourceType = SourceType.IMAGE, originalL1 = L1Category.FOOD, originalL2 = "外卖",
        correctedL1 = L1Category.FOOD, correctedL2 = target, decisionSource = "MANUAL", normalizedMerchant = "餐厅",
        safeProductSemantic = "午饭餐食", evidenceState = "MISSING", consentAtCreation = false,
        localApplied = true, status = "LOCAL_APPLIED", createdAt = 10, updatedAt = 10)
    private fun dao(events: List<CorrectionLearningEventEntity>, memories: List<PersonalCategoryMemoryEntity> = emptyList()) = Proxy.newProxyInstance(
        CorrectionLearningDao::class.java.classLoader, arrayOf(CorrectionLearningDao::class.java)) { _, method, _ ->
        when (method.name) { "listAllEvents" -> events; "activeMemoriesForMerchant" -> memories
            else -> error("Unexpected DAO call: ${method.name}") }
    } as CorrectionLearningDao
    private fun incoming() = ParsedExpenseEvent(amount = 10.0, merchant = "餐厅", normalizedMerchant = "餐厅",
        rawText = "午饭餐食", l1Category = L1Category.FOOD, l2Category = "外卖", region = Region.CN,
        timestamp = 10, sourceType = SourceType.IMAGE, eventType = EventType.EXPENSE, confidence = 1.0)

    @Test fun exactCurrentCustomNameWinsOverABuiltInRetiredAlias() {
        val catalog = CategoryRuntimeCatalog.from(listOf(
            CategoryRuntimeOption("tea", CategoryChoice(L1Category.FOOD, "烟酒茶"), setOf("饮料")),
            CategoryRuntimeOption("custom", CategoryChoice(L1Category.FOOD, "饮料"))))
        assertEquals(CategoryChoice(L1Category.FOOD, "饮料"), catalog.resolveLabel("饮料"))
        assertEquals(CategoryChoice(L1Category.FOOD, "饮料"), catalog.resolveLabel("FOOD/饮料"))
    }
    @Test fun merchantLearningUsesActualCustomNameAndDoesNotReviveDisabledChoices() = runTest {
        val event = source("饮料")
        val custom = CategoryRuntimeCatalog.from(listOf(CategoryRuntimeOption("custom", CategoryChoice(L1Category.FOOD, "饮料"))))
        assertEquals(CategoryChoice(L1Category.FOOD, "饮料"), resolvePersonalCategoryPreference(incoming(), dao(listOf(event)),
            categoryCatalog = custom)?.choice)
        val disabled = CategoryRuntimeCatalog.from(listOf(CategoryRuntimeOption("meal", CategoryChoice(L1Category.FOOD, "早中晚餐"))))
        assertNull(resolvePersonalCategoryPreference(incoming(), dao(listOf(event)), categoryCatalog = disabled))
    }
    @Test fun disabledHistoricalChoiceCannotTurnConflictingMerchantHistoryIntoOneChoice() = runTest {
        val events = listOf(source("饮料"), source("零食水果").copy(id = 2, expenseId = 8))
        val catalog = CategoryRuntimeCatalog.from(listOf(CategoryRuntimeOption("snacks", CategoryChoice(L1Category.FOOD, "零食水果"))))
        assertNull(resolvePersonalCategoryPreference(incoming(), dao(events), categoryCatalog = catalog))
    }
    @Test fun rulesWithMissingOrMalformedOriginalSourcesCannotAutomaticallyClassifyBills() {
        val rule = PersonalCategoryRuleEntity(id = 3, normalizedMerchant = "餐厅", requiredKeywords = "午饭餐食",
            l1Category = L1Category.FOOD, l2Category = "烟酒茶", rationale = "旧缓存", sourceCorrectionIds = "1", createdAt = 10, updatedAt = 10)
        assertEquals(emptyList<PersonalCategoryRuleEntity>(), projectPersonalRulesFromSources(listOf(rule), emptyList()))
        val source = LedgerLearningCorrectionEntity(id = 1, expenseId = 7, evidenceId = 0, originalL1 = L1Category.FOOD,
            originalL2 = "外卖", correctedL1 = L1Category.FOOD, correctedL2 = "早中晚餐", normalizedMerchant = "餐厅",
            merchantSemantic = "餐厅", productSemantic = "午饭餐食", changedFields = "category", createdAt = 10)
        assertEquals(emptyList<PersonalCategoryRuleEntity>(), projectPersonalRulesFromSources(listOf(rule.copy(sourceCorrectionIds = "1,invalid")), listOf(source)))
    }

    @Test fun modernLearningRulesUseModernSourcesAndDoNotConfuseCollidingLegacyIds() {
        val rule = PersonalCategoryRuleEntity(id = 3, normalizedMerchant = "餐厅", requiredKeywords = "午饭餐食",
            l1Category = L1Category.FOOD, l2Category = "零食水果", rationale = "现代修正来源", sourceCorrectionIds = "1", createdAt = 10, updatedAt = 10)
        val event = source("早中晚餐")
        assertEquals(listOf(rule.copy(l2Category = "早中晚餐")), projectPersonalRulesFromSources(listOf(rule), emptyList(), listOf(event)))
        val legacy = LedgerLearningCorrectionEntity(id = 1, expenseId = 7, evidenceId = 0, originalL1 = L1Category.FOOD,
            originalL2 = "外卖", correctedL1 = L1Category.FOOD, correctedL2 = "烟酒茶", normalizedMerchant = "餐厅",
            merchantSemantic = "餐厅", productSemantic = "午饭餐食", changedFields = "CATEGORY", createdAt = 10)
        assertEquals(emptyList<PersonalCategoryRuleEntity>(), projectPersonalRulesFromSources(listOf(rule), listOf(legacy), listOf(event)))
    }

    @Test fun aVerifiedRuleUsesTheActualCurrentCustomCategory() {
        val catalog = CategoryRuntimeCatalog.from(listOf(
            CategoryRuntimeOption("tea", CategoryChoice(L1Category.FOOD, "烟酒茶"), setOf("饮料")),
            CategoryRuntimeOption("custom", CategoryChoice(L1Category.FOOD, "饮料"))))
        val rule = PersonalCategoryRuleEntity(id = 3, normalizedMerchant = "餐厅", requiredKeywords = "午饭餐食",
            l1Category = L1Category.FOOD, l2Category = "饮料", rationale = "已确认", sourceCorrectionIds = "1", createdAt = 10, updatedAt = 10)
        assertEquals("饮料", applyPersonalCategoryRuleHit(incoming(), listOf(rule), catalog)?.event?.l2Category)
    }

    @Test fun aDisabledNewestCorrectionCannotReviveAnOlderAnalyzedPreference() = runTest {
        val older = source("烟酒茶").copy(status = "ANALYZED")
        val latest = source("零食水果").copy(id = 2, revision = 2, status = "LOCAL_MEMORY_DISABLED")
        val cached = PersonalCategoryMemoryEntity(id = 3, eventId = 1, expenseId = 7, normalizedMerchant = "餐厅",
            productFingerprint = "午饭餐食", l1Category = L1Category.FOOD, l2Category = "烟酒茶", specificity = "MERCHANT_PRODUCT",
            pinned = true, createdAt = 10, updatedAt = 10)
        assertNull(resolvePersonalCategoryPreference(incoming(), dao(listOf(older, latest), listOf(cached)),
            categoryCatalog = CategoryRuntimeCatalog.defaults()))
    }

    @Test fun deletedCorrectionsFromDifferentBillsRemainIndependent() = runTest {
        val own = source("外卖").copy(expenseId = -7, originalL2 = "烟酒茶")
        val unrelated = source("零食水果").copy(id = 2, expenseId = -8, revision = 3, normalizedMerchant = "其他店")
        assertEquals(CategoryChoice(L1Category.FOOD, "外卖"), resolvePersonalCategoryPreference(incoming(), dao(listOf(own, unrelated)),
            categoryCatalog = CategoryRuntimeCatalog.defaults())?.choice)
    }

    @Test fun corruptedMemoryUsesItsCreatingCorrectionAndKeepsAllOtherProperties() {
        val event = CorrectionLearningEventEntity(id = 1, expenseId = 7, revision = 1, sourceType = SourceType.IMAGE,
            originalL1 = L1Category.FOOD, originalL2 = "外卖", correctedL1 = L1Category.FOOD, correctedL2 = "零食水果",
            decisionSource = "MANUAL", normalizedMerchant = "零食店", safeProductSemantic = "牛奶水果",
            evidenceState = "MISSING", consentAtCreation = false, localApplied = true, status = "LOCAL_APPLIED", createdAt = 10, updatedAt = 10)
        val cache = PersonalCategoryMemoryEntity(id = 3, eventId = 1, expenseId = 7, normalizedMerchant = "零食店",
            productFingerprint = "牛奶水果", l1Category = L1Category.FOOD, l2Category = "烟酒茶", specificity = "MERCHANT_PRODUCT",
            pinned = true, createdAt = 10, updatedAt = 10)
        assertEquals(cache.copy(l2Category = "零食水果"), projectPersonalMemoryFromSource(cache, event))
    }
    @Test fun corruptedRuleUsesItsVerifiedLastSourceWithoutChangingMatchingOrStatus() {
        val source = LedgerLearningCorrectionEntity(id = 1, expenseId = 7, evidenceId = 0, originalL1 = L1Category.FOOD,
            originalL2 = "外卖", correctedL1 = L1Category.FOOD, correctedL2 = "早中晚餐", normalizedMerchant = "餐厅",
            merchantSemantic = "餐厅", productSemantic = "午饭餐食", changedFields = "category", createdAt = 10)
        val rule = PersonalCategoryRuleEntity(id = 3, normalizedMerchant = "餐厅", requiredKeywords = "午饭餐食",
            l1Category = L1Category.FOOD, l2Category = "零食水果", rationale = "已确认来源", sourceCorrectionIds = "1", createdAt = 10, updatedAt = 10)
        assertEquals(listOf(rule.copy(l2Category = "早中晚餐")), projectPersonalRulesFromSources(listOf(rule), listOf(source)))
    }
}
