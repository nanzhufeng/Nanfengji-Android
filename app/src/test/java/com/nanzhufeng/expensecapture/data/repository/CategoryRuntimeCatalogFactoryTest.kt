package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryRuntimeCatalogFactoryTest {
    @Test
    fun modelCategoryAcceptsUnambiguousDisplaySeparators() {
        val catalog = com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog.defaults()
        for (label in listOf("会员订阅/Apple", "会员订阅／Apple", "会员订阅：Apple", "会员订阅 · Apple", "会员订阅 > Apple")) {
            assertEquals(label, CategoryChoice(L1Category.MEMBERSHIP, "Apple"), catalog.resolveLabel(label))
        }
        assertNull(catalog.resolveLabel("饮食消费/Apple"))
        assertNull(catalog.resolveLabel("会员订阅/不存在的分类"))
    }

    @Test
    fun ambiguousLeafNameMustNotChooseFirstCategory() {
        val catalog = listOf(
            group(L1Category.FOOD, option("food-custom", "日常", false)),
            group(L1Category.SHOPPING, option("shopping-custom", "日常", false))
        ).toRuntimeCategoryCatalog()
        assertNull(catalog.resolveLabel("日常"))
        assertEquals(CategoryChoice(L1Category.SHOPPING, "日常"), catalog.resolveLabel("购物消费/日常"))
    }

    @Test
    fun customLeafPunctuationAndRenamedAliasesRemainResolvable() {
        val catalog = listOf(group(L1Category.DIGITAL_SERVICE,
            option("custom", "云/存储", false),
            option(ManagedCategoryEntity.defaultL2Key(L1Category.DIGITAL_SERVICE, 2), "云端服务", true)
        )).toRuntimeCategoryCatalog()
        assertEquals(CategoryChoice(L1Category.DIGITAL_SERVICE, "云/存储"), catalog.resolveLabel("云/存储"))
        assertEquals(CategoryChoice(L1Category.DIGITAL_SERVICE, "云/存储"), catalog.resolveLabel("通信网络/云/存储"))
        assertEquals(CategoryChoice(L1Category.DIGITAL_SERVICE, "云端服务"), catalog.resolveLabel("通信网络：网络服务"))
    }

    @Test
    fun renamedBuiltInCategoryMapsOldSemanticToCurrentName() {
        val catalog = listOf(
            group(
                L1Category.DIGITAL_SERVICE,
                option(
                    key = ManagedCategoryEntity.defaultL2Key(L1Category.DIGITAL_SERVICE, 2),
                    name = "云端服务",
                    builtIn = true
                )
            )
        ).toRuntimeCategoryCatalog()

        assertEquals(
            CategoryChoice(L1Category.DIGITAL_SERVICE, "云端服务"),
            catalog.canonicalAutomaticChoice(CategoryChoice(L1Category.DIGITAL_SERVICE, "网络服务"))
        )
        assertTrue(catalog.promptSchema().contains("云端服务"))
        assertFalse(catalog.promptSchema().contains("网络服务"))
    }

    @Test
    fun disabledBuiltInCategoryCannotBeSelectedAutomatically() {
        val catalog = listOf(
            group(
                L1Category.DIGITAL_SERVICE,
                option(
                    key = ManagedCategoryEntity.defaultL2Key(L1Category.DIGITAL_SERVICE, 2),
                    name = "网络服务",
                    builtIn = true,
                    enabled = false
                )
            )
        ).toRuntimeCategoryCatalog()

        assertNull(catalog.canonicalAutomaticChoice(CategoryChoice(L1Category.DIGITAL_SERVICE, "网络服务")))
        assertFalse(catalog.promptSchema().contains("网络服务"))
    }

    @Test
    fun enabledCustomCategoryIsAvailableToModelAndReview() {
        val catalog = listOf(
            group(
                L1Category.SOCIAL,
                option("l2:SOCIAL:custom:1", "家庭往来", builtIn = false)
            )
        ).toRuntimeCategoryCatalog()

        assertEquals(CategoryChoice(L1Category.SOCIAL, "家庭往来"), catalog.resolveLabel("社交消费/家庭往来"))
        assertTrue(catalog.promptSchema().contains("家庭往来"))
    }

    private fun group(l1: L1Category, vararg options: ManagedL2Category) = ManagedCategoryGroup(
        l1 = l1,
        label = l1.label,
        l2Options = options.toList()
    )

    private fun option(
        key: String,
        name: String,
        builtIn: Boolean,
        enabled: Boolean = true
    ) = ManagedL2Category(key, name, builtIn, enabled)
}
