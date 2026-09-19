package com.nanzhufeng.expensecapture.ui.analytics

import android.app.Application
import android.content.Context
import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.data.repository.ManagedL2Category
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class BatchCategoryPreferenceStoreTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val food = ManagedCategoryGroup(L1Category.FOOD, "饮食", listOf(
        ManagedL2Category("food:breakfast", "早餐", true, true)
    ))
    private val shopping = ManagedCategoryGroup(L1Category.SHOPPING, "购物", listOf(
        ManagedL2Category("shopping:clothing", "衣物鞋包", true, true),
        ManagedL2Category("custom:daily", "日常用品", false, true)
    ))
    private val groups = listOf(food, shopping)
    private val fallback = CategoryChoice(L1Category.FOOD, "早餐")
    private val chosen = CategoryChoice(L1Category.SHOPPING, "日常用品")

    @Before fun clearPickerPreference() {
        context.getSharedPreferences("batch_category_picker", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun firstOpenUsesTheSelectedTransactionsCategory() {
        assertEquals(fallback, BatchCategoryPreferenceStore(context).read(groups, fallback))
    }

    @Test fun nextOpenWithDifferentTransactionsRestoresBothLevelsFromANewStore() {
        BatchCategoryPreferenceStore(context).write(chosen, groups)
        // There is deliberately no ledger save: a dismissed picker also remembers the choice.
        assertEquals(chosen, BatchCategoryPreferenceStore(context).read(groups, fallback))
        BatchCategoryPreferenceStore(context).write(fallback, groups)
        assertEquals(fallback, BatchCategoryPreferenceStore(context).read(groups, chosen))
    }

    @Test fun renameFollowsStableKeyInsteadOfOldDisplayName() {
        BatchCategoryPreferenceStore(context).write(chosen, groups)
        val renamed = shopping.copy(l2Options = shopping.l2Options.map {
            if (it.key == "custom:daily") it.copy(name = "生活用品") else it
        })
        assertEquals(CategoryChoice(L1Category.SHOPPING, "生活用品"),
            BatchCategoryPreferenceStore(context).read(listOf(food, renamed), fallback))
    }

    @Test fun deletedOrDisabledSubcategoryFallsBackWithinTheRememberedGroup() {
        BatchCategoryPreferenceStore(context).write(chosen, groups)
        val disabled = shopping.copy(l2Options = shopping.l2Options.map {
            if (it.key == "custom:daily") it.copy(enabled = false) else it
        })
        val removed = shopping.copy(l2Options = shopping.l2Options.take(1))
        listOf(disabled, removed).forEach {
            assertEquals(CategoryChoice(L1Category.SHOPPING, "衣物鞋包"),
                BatchCategoryPreferenceStore(context).read(listOf(food, it), fallback))
        }
    }

    @Test fun unavailableGroupFallsBackSafelyAndEmptyCatalogHasNoSelection() {
        BatchCategoryPreferenceStore(context).write(chosen, groups)
        assertEquals(fallback, BatchCategoryPreferenceStore(context).read(listOf(food), fallback))
        assertNull(BatchCategoryPreferenceStore(context).read(emptyList(), fallback))
        assertNull(BatchCategoryPreferenceStore(context).read(listOf(food.copy(
            l2Options = food.l2Options.map { it.copy(enabled = false) }
        )), fallback))
    }

    @Test fun invalidSelectionDoesNotOverwriteLastValidChoice() {
        val store = BatchCategoryPreferenceStore(context)
        store.write(chosen, groups)
        store.write(CategoryChoice(L1Category.SHOPPING, "已删除分类"), groups)
        assertEquals(chosen, BatchCategoryPreferenceStore(context).read(groups, fallback))
    }
}
