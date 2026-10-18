package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.data.repository.ManagedL2Category
import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryPresentationTest {
    @Test fun selectedCustomCategoryFollowsRenameByIdentityEvenWhenOldNameIsReused() {
        val groups = listOf(ManagedCategoryGroup(L1Category.FOOD, "用餐", listOf(
            ManagedL2Category("custom:chosen", "新名称", false, true),
            ManagedL2Category("custom:other", "旧名称", false, true)
        )))
        assertEquals("新名称", currentCategoryName(groups, L1Category.FOOD, "custom:chosen", "旧名称"))
        assertEquals("旧名称", currentCategoryName(groups, L1Category.SHOPPING, "custom:chosen", "旧名称"))
        assertEquals("旧名称", currentCategoryName(groups, L1Category.FOOD, "deleted:key", "旧名称"))
        val display = primaryCategoryPresentation(groups.single())
        assertEquals("用餐", display.label)
        assertEquals(FlatIconKind.FOOD, display.icon)
        assertEquals(FlatIconKind.CLAUDE, secondaryCategoryPresentation(L1Category.MEMBERSHIP, "Claude").icon)
    }
}
