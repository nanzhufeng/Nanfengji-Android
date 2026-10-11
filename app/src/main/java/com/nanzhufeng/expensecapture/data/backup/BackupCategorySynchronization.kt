package com.nanzhufeng.expensecapture.data.backup

import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category

/** 只合并明确退役的旧名称，当前分类与自建分类优先；绝不依据槽位、排序或识别结果。 */
internal fun FullBackupSnapshot.withCurrentCategoryNames(
    preferredRows: List<ManagedCategoryEntity> = emptyList()
): FullBackupSnapshot {
    val customNames = managedCategories.filter { it.level == 2 && !it.builtIn }
        .mapTo(mutableSetOf()) { it.l1Category to it.name }
    preferredRows.filter { it.level == 2 && !it.builtIn }
        .forEach { customNames += it.l1Category.name to it.name }
    fun current(l1: String, l2: String): String = if (l1 to l2 in customNames) l2
        else L1Category.entries.firstOrNull { it.name == l1 }
            ?.let { CategoryCatalog.retiredL2Renames(it)[l2] } ?: l2
    return copy(
        managedCategories = managedCategories.map { row ->
            if (row.level == 2 && row.builtIn) row.copy(name = current(row.l1Category, row.name)) else row
        },
        expenses = expenses.map { it.copy(l2Category = current(it.l1Category, it.l2Category)) },
        subscriptionPlans = subscriptionPlans.map { it.copy(l2Category = current(it.l1Category, it.l2Category)) },
        subscriptionDrafts = subscriptionDrafts.map { it.copy(l2Category = current(it.l1Category, it.l2Category)) },
        personalCategoryMemories = personalCategoryMemories.map { it.copy(l2Category = current(it.l1Category, it.l2Category)) },
        personalCategoryRules = personalCategoryRules.map { it.copy(l2Category = current(it.l1Category, it.l2Category)) }
    )
}
