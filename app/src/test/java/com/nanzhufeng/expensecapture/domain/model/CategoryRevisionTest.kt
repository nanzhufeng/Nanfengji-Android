package com.nanzhufeng.expensecapture.domain.model

import org.junit.Assert.*
import org.junit.Test

class CategoryRevisionTest {
    @Test fun requestedCategoriesAndLegacyAliasesAreUnified() {
        assertEquals(listOf("外卖", "烟酒茶", "零食水果", "早中晚餐"), CategoryCatalog.l2OptionsFor(L1Category.FOOD))
        for (old in listOf("早餐", "正餐")) {
            assertEquals("早中晚餐", CategoryCatalog.normalizeStoredChoice(L1Category.FOOD, old).l2)
        }
        assertEquals("烟酒茶", CategoryCatalog.normalizeStoredChoice(L1Category.FOOD, "饮料咖啡").l2)
        assertEquals("充电加油停车", CategoryCatalog.normalizeStoredChoice(L1Category.TRANSPORT, "加油停车").l2)
        assertTrue(CategoryCatalog.l2OptionsFor(L1Category.OTHER_ABNORMAL).contains("意外损失"))
        assertEquals(listOf("投资亏损", "赔偿罚款", "缴税", "贷款"), CategoryCatalog.l2OptionsFor(L1Category.FINANCE))
        assertEquals("金融保险", L1Category.FINANCE.label)
    }

    @Test fun customIdentitySurvivesConvertersJsonAndPortableNames() {
        val custom = L1Category.custom("宠物生活")
        val converters = com.nanzhufeng.expensecapture.data.db.Converters()
        assertEquals(custom, converters.stringToL1Category(converters.l1CategoryToString(custom)))
        val json = kotlinx.serialization.json.Json
        val encoded = json.encodeToString(L1CategorySerializer, custom)
        assertEquals(custom, json.decodeFromString(L1CategorySerializer, encoded))
        assertEquals(custom, L1Category.fromLabel(custom.name))
        assertEquals("宠物医疗", CategoryCatalog.normalizeStoredChoice(custom, "宠物医疗").l2)
    }
}
