package com.nanzhufeng.expensecapture.domain.model

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryCatalogInstrumentedTest {
    @Test
    fun membershipCatalogDoesNotExposeLegacyDigitalPlatformMembership() {
        assertFalse(CategoryCatalog.l2OptionsFor(L1Category.MEMBERSHIP).contains("数字平台会员"))
        assertFalse(CategoryCatalog.membershipQuickChoices.any { it.l2 == "数字平台会员" })
        assertTrue(CategoryCatalog.l2OptionsFor(L1Category.MEMBERSHIP).contains("其他会员"))
    }

    @Test
    fun appStoreMembershipMapsToGenericMembershipBucket() {
        val result = CategoryClassifier.classifyExpense(merchant = "App Store")

        assertEquals(L1Category.MEMBERSHIP, result.l1)
        assertEquals("其他会员", result.l2)
    }

    @Test
    fun antibacterialCarbonizedChopsticksMapsToDailyGoods() {
        val result = CategoryClassifier.classifyExpense(merchant = "双枪碳化抑菌筷")

        assertEquals(L1Category.SHOPPING, result.l1)
        assertEquals("日用百货", result.l2)
    }
}
