package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeOption

internal fun List<ManagedCategoryGroup>.toRuntimeCategoryCatalog(): CategoryRuntimeCatalog {
    val builtInAliasesByKey = buildMap {
        this@toRuntimeCategoryCatalog.forEach { group ->
            CategoryCatalog.l2OptionsFor(group.l1).forEachIndexed { index, originalName ->
                val storageIndex = CategoryCatalog.builtInStorageIndex(group.l1, originalName, index)
                put(ManagedCategoryEntity.defaultL2Key(group.l1, storageIndex), originalName)
            }
        }
    }
    return CategoryRuntimeCatalog.from(
        flatMap { group ->
            group.l2Options.filter(ManagedL2Category::enabled).map { option ->
                val currentChoice = CategoryChoice(group.l1, option.name)
                CategoryRuntimeOption(
                    stableKey = option.key,
                    choice = currentChoice,
                    aliases = builtInAliasesByKey[option.key]
                        ?.takeUnless { it == option.name }
                        ?.let(::setOf)
                        .orEmpty()
                )
            }
        }
    )
}

internal suspend fun CategoryRepository.currentRuntimeCatalog(): CategoryRuntimeCatalog {
    ensureSeeded()
    return enabledGroupsSnapshot().toRuntimeCategoryCatalog()
}
