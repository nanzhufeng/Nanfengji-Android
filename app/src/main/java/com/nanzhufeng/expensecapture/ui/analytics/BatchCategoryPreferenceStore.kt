package com.nanzhufeng.expensecapture.ui.analytics

import android.content.Context
import android.content.SharedPreferences
import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice

/** Local picker preference only; selecting a category never mutates ledger records. */
internal class BatchCategoryPreferenceStore internal constructor(
    private val preferences: SharedPreferences
) {
    constructor(context: Context) : this(
        context.getSharedPreferences("batch_category_picker", Context.MODE_PRIVATE)
    )

    fun read(groups: List<ManagedCategoryGroup>, fallback: CategoryChoice?): CategoryChoice? {
        val available = groups.filter { group -> group.l2Options.any { it.enabled } }
        val rememberedGroup = preferences.getString("l1", null)
        val rememberedKey = preferences.getString("l2_key", null)
        available.firstOrNull { it.l1.name == rememberedGroup }?.let { group ->
            val option = group.l2Options.firstOrNull { it.enabled && it.key == rememberedKey }
            return CategoryChoice(group.l1, option?.name ?: group.defaultL2Name())
        }
        val group = available.firstOrNull { it.l1 == fallback?.l1 }
            ?: available.firstOrNull() ?: return null
        val option = group.l2Options.firstOrNull { it.enabled && it.name == fallback?.l2 }
        return CategoryChoice(group.l1, option?.name ?: group.defaultL2Name())
    }

    fun write(choice: CategoryChoice, groups: List<ManagedCategoryGroup>) {
        val option = groups.firstOrNull { it.l1 == choice.l1 }?.l2Options
            ?.firstOrNull { it.enabled && it.name == choice.l2 } ?: return
        preferences.edit()
            .putString("l1", choice.l1.name)
            .putString("l2_key", option.key)
            .apply()
    }
}
