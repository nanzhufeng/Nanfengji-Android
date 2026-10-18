package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.CategoryDao
import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CategoryRepositoryImpl(
    private val categoryDao: CategoryDao,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) : CategoryRepository {
    override fun observeEnabledGroups(): Flow<List<ManagedCategoryGroup>> =
        categoryDao.observeEnabled().map { rows -> rows.toGroups(enabledOnly = true) }

    override fun observeAllGroups(): Flow<List<ManagedCategoryGroup>> =
        categoryDao.observeAll().map { rows -> rows.toGroups(enabledOnly = false) }

    override fun observeAllRows(): Flow<List<ManagedCategoryEntity>> =
        categoryDao.observeAll()

    override suspend fun enabledGroupsSnapshot(): List<ManagedCategoryGroup> =
        categoryDao.listAll().filter { it.enabled }.toGroups(enabledOnly = true)

    override suspend fun ensureSeeded() {
        val now = nowProvider()
        val defaults = defaultRows(now)
        val stored = categoryDao.listAll()
        val customTakeaway = stored.any { it.level == 2 && !it.builtIn && it.l1Category == L1Category.FOOD && it.name == "外卖聚餐" }
        val existing = stored.map { row ->
            val renamed = when {
                !row.builtIn || row.level != 2 -> row
                row.l1Category == L1Category.FOOD && row.name == "正餐" -> row.copy(enabled = false)
                CategoryCatalog.retiredL2Renames(row.l1Category).containsKey(row.name) ->
                    row.copy(name = CategoryCatalog.retiredL2Renames(row.l1Category).getValue(row.name))
                else -> row
            }
            if (renamed != row) {
                val updated = renamed.copy(updatedAt = now)
                if (!customTakeaway && row.l1Category == L1Category.FOOD && row.name == "外卖聚餐")
                    categoryDao.upsertWithCategoryReferences(updated)
                else categoryDao.upsert(updated) // 播种目录不能重新分类已有流水。
            }
            renamed
        }
        if (existing.isEmpty()) {
            categoryDao.upsertAll(defaults)
            return
        }
        val existingKeys = existing.mapTo(mutableSetOf()) { it.key }
        val missingBuiltIns = defaults.filter { row ->
            row.key !in existingKeys && existing.none {
                it.level == row.level && it.l1Category == row.l1Category &&
                    (if (it.builtIn) CategoryCatalog.canonicalL2Name(it.l1Category, it.name) else it.name) == row.name
            }
        }
        if (missingBuiltIns.isNotEmpty()) categoryDao.upsertAll(missingBuiltIns)
        categoryDao.listAll().filter { it.level == 1 }.forEach { it.l1Category.updateLabel(it.name) }
    }

    override suspend fun addL1(name: String): L1Category {
        val clean = name.trim()
        require(clean.isNotBlank()) { "分类名称不能为空" }
        require(categoryDao.findByParentAndName("", clean) == null) { "已有同名一级分类" }
        val l1 = L1Category.custom(clean)
        val now = nowProvider()
        val parent = ManagedCategoryEntity.l1Key(l1)
        categoryDao.upsertAll(listOf(
            ManagedCategoryEntity(parent, 1, "", l1, clean,
                (categoryDao.maxSortOrder("", 1) ?: -1) + 1, createdAt = now, updatedAt = now),
            ManagedCategoryEntity(ManagedCategoryEntity.customL2Key(l1, now), 2, parent, l1,
                "其他消费", 0, createdAt = now, updatedAt = now)
        ))
        return l1
    }

    override suspend fun renameL1(l1: L1Category, name: String) {
        val row = categoryDao.findByKey(ManagedCategoryEntity.l1Key(l1)) ?: error("分类不存在")
        val clean = name.trim()
        require(clean.isNotBlank()) { "分类名称不能为空" }
        val duplicate = categoryDao.findByParentAndName("", clean)
        require(duplicate == null || duplicate.key == row.key) { "已有同名一级分类" }
        categoryDao.upsert(row.copy(name = clean, updatedAt = nowProvider()))
        l1.updateLabel(clean)
    }

    override suspend fun addL2(l1: L1Category, name: String): ManagedCategoryEntity {
        require(l1 != L1Category.INCOME && categoryDao.findByKey(ManagedCategoryEntity.l1Key(l1))?.enabled == true) { "一级分类不存在或不可用" }
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "分类名称不能为空" }
        val parentKey = ManagedCategoryEntity.l1Key(l1)
        val duplicate = categoryDao.findByParentAndName(parentKey, cleanName)
        require(duplicate == null || !duplicate.enabled) { "同一分类下已有这个名称" }

        val now = nowProvider()
        val row = ManagedCategoryEntity(
            key = ManagedCategoryEntity.customL2Key(l1, now),
            level = 2,
            parentKey = parentKey,
            l1Category = l1,
            name = cleanName,
            sortOrder = (categoryDao.maxSortOrder(parentKey, 2) ?: -1) + 1,
            enabled = true,
            builtIn = false,
            createdAt = now,
            updatedAt = now
        )
        categoryDao.upsert(row)
        return row
    }

    override suspend fun renameL2(key: String, name: String) {
        val row = categoryDao.findByKey(key) ?: error("分类不存在")
        require(row.level == 2) { "一级分类暂不支持改名" }
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "分类名称不能为空" }
        val duplicate = categoryDao.findByParentAndName(row.parentKey, cleanName)
        require(duplicate == null || duplicate.key == key || !duplicate.enabled) { "同一分类下已有这个名称" }
        categoryDao.upsertWithCategoryReferences(row.copy(name = cleanName, updatedAt = nowProvider()))
    }

    override suspend fun disableL2(key: String) {
        val row = categoryDao.findByKey(key) ?: error("分类不存在")
        require(row.level == 2) { "一级分类不能删除" }
        categoryDao.upsert(row.copy(enabled = false, updatedAt = nowProvider()))
    }

    override suspend fun restoreDefaults() {
        categoryDao.replaceBuiltInDirectoryDefaults(defaultRows(nowProvider()))
    }

    private fun List<ManagedCategoryEntity>.toGroups(enabledOnly: Boolean): List<ManagedCategoryGroup> {
        val rows = if (enabledOnly) filter { it.enabled } else this
        val byParent = rows.filter { it.level == 2 }
            .groupBy { it.parentKey }
        // One display projection for management, entry and batch consumers; persisted ranks/keys stay intact.
        return rows.filter { it.level == 1 }.sortedBy { it.sortOrder }
            .sortedBy { it.l1Category == L1Category.OTHER_ABNORMAL }.mapNotNull { l1Row ->
            val l1 = l1Row.l1Category
            l1.updateLabel(l1Row.name)
            if (enabledOnly && !l1Row.enabled) return@mapNotNull null
            val builtInNamesByKey = managedBuiltInNamesByKey(l1, byParent[ManagedCategoryEntity.l1Key(l1)]
                .orEmpty().map { ManagedL2Category(it.key, it.name, it.builtIn, it.enabled) })
            ManagedCategoryGroup(
                l1 = l1,
                label = l1Row.name,
                l2Options = byParent[ManagedCategoryEntity.l1Key(l1)]
                    .orEmpty()
                    .sortedWith(
                        compareBy<ManagedCategoryEntity> {
                            CategoryCatalog.displayOrder(l1, builtInNamesByKey[it.key] ?: it.name, it.builtIn, it.sortOrder)
                        }.thenBy { it.sortOrder }.thenBy { it.name }
                    )
                    .map { row ->
                        ManagedL2Category(
                            key = row.key,
                            name = row.name,
                            builtIn = row.builtIn,
                            enabled = row.enabled
                        )
                    }
            )
        }
    }

    private fun defaultRows(now: Long): List<ManagedCategoryEntity> {
        val rows = mutableListOf<ManagedCategoryEntity>()
        CategoryCatalog.expenseL1Categories.forEachIndexed { l1Index, l1 ->
            val parentKey = ManagedCategoryEntity.l1Key(l1)
            rows += ManagedCategoryEntity(
                key = parentKey,
                level = 1,
                parentKey = "",
                l1Category = l1,
                name = l1.defaultLabel,
                sortOrder = l1Index,
                enabled = true,
                builtIn = true,
                createdAt = now,
                updatedAt = now
            )
            CategoryCatalog.l2OptionsFor(l1).forEachIndexed { l2Index, l2 ->
                val storageIndex = CategoryCatalog.builtInStorageIndex(l1, l2, l2Index)
                rows += ManagedCategoryEntity(
                    key = ManagedCategoryEntity.defaultL2Key(l1, storageIndex),
                    level = 2,
                    parentKey = parentKey,
                    l1Category = l1,
                    name = l2,
                    sortOrder = l2Index,
                    enabled = true,
                    builtIn = true,
                    createdAt = now,
                    updatedAt = now
                )
            }
        }
        return rows
    }
}
