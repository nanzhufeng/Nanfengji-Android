package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeOption
import com.nanzhufeng.expensecapture.domain.model.L1Category

internal fun List<ManagedCategoryGroup>.toRuntimeCategoryCatalog(): CategoryRuntimeCatalog {
    val builtInAliasesByKey = flatMap { group ->
        managedBuiltInNamesByKey(group.l1, group.l2Options).entries.map { it.key to it.value }
    }.toMap()
    return CategoryRuntimeCatalog.from(
        flatMap { group ->
            group.l2Options.filter(ManagedL2Category::enabled).map { option ->
                val currentName = if (option.builtIn)
                    CategoryCatalog.canonicalL2Name(group.l1, option.name) else option.name
                val currentChoice = CategoryChoice(group.l1, currentName)
                CategoryRuntimeOption(
                    stableKey = option.key,
                    choice = currentChoice,
                    aliases = builtInAliasesByKey[option.key]
                        ?.takeUnless { it == option.name }
                        ?.let(::setOf)
                        .orEmpty() + CategoryCatalog.legacyLabelsFor(group.l1, builtInAliasesByKey[option.key] ?: option.name)
                )
            }
        }
    )
}

internal suspend fun CategoryRepository.currentRuntimeCatalog(): CategoryRuntimeCatalog {
    ensureSeeded()
    return enabledGroupsSnapshot().toRuntimeCategoryCatalog()
}

/** 备份恢复也按稳定分类键解析名称，而不是使用静态默认第一项。 */
internal fun runtimeCatalogFromManagedRows(rows: List<ManagedCategoryEntity>): CategoryRuntimeCatalog =
    rows.filter { it.level == 1 && it.enabled }.map { root ->
        ManagedCategoryGroup(root.l1Category, root.name,
            rows.filter { it.level == 2 && it.parentKey == root.key }.map {
                ManagedL2Category(it.key, it.name, it.builtIn, it.enabled)
            })
    }.toRuntimeCategoryCatalog()

/** 仅为新识别和展示解析别名。历史与误发布的新槽位按目录实际名称区分；不修改记录。 */
internal fun managedBuiltInNamesByKey(l1: L1Category, options: List<ManagedL2Category>): Map<String, String> {
    val declared = options.filter { it.builtIn }.mapNotNull { option ->
        CategoryCatalog.canonicalL2Name(l1, option.name).takeIf { it in CategoryCatalog.l2OptionsFor(l1) }
            ?.let { option.key to it }
    }.toMap()
    val published = CategoryCatalog.l2OptionsFor(l1).mapIndexed { index, name ->
        ManagedCategoryEntity.defaultL2Key(l1, CategoryCatalog.builtInStorageIndex(l1, name, index)) to name
    }.toMap()
    if (l1 != L1Category.FOOD) return published + declared
    val misreleased = listOf("外卖", "烟酒茶", "零食水果", "早中晚餐").mapIndexed { index, name ->
        ManagedCategoryEntity.defaultL2Key(l1, index) to name
    }.toMap()
    fun score(layout: Map<String, String>) = declared.count { (key, name) -> layout[key] == name }
    val layout = when {
        options.any { it.builtIn && it.key == ManagedCategoryEntity.defaultL2Key(l1, 4) } -> published
        score(published) > 0 && score(misreleased) == 0 -> published
        score(misreleased) > 0 && score(published) == 0 -> misreleased
        else -> emptyMap() // 无法证明身份的改名目录不能猜测分类。
    }
    return layout + declared
}
