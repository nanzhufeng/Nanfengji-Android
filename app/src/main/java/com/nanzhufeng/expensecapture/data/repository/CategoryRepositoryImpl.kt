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
        val existing = categoryDao.listAll()
        if (existing.isEmpty()) {
            categoryDao.upsertAll(defaults)
            return
        }
        val existingIdentities = existing.mapTo(mutableSetOf()) { row ->
            Triple(row.level, row.parentKey, row.name)
        }
        val missingBuiltIns = defaults.filter { row ->
            Triple(row.level, row.parentKey, row.name) !in existingIdentities
        }
        if (missingBuiltIns.isNotEmpty()) categoryDao.upsertAll(missingBuiltIns)
    }

    override suspend fun addL2(l1: L1Category, name: String): ManagedCategoryEntity {
        require(l1 in CategoryCatalog.expenseL1Categories) { "只能给支出分类新增二级分类" }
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
        categoryDao.upsert(row.copy(name = cleanName, updatedAt = nowProvider()))
    }

    override suspend fun disableL2(key: String) {
        val row = categoryDao.findByKey(key) ?: error("分类不存在")
        require(row.level == 2) { "一级分类不能删除" }
        categoryDao.upsert(row.copy(enabled = false, updatedAt = nowProvider()))
    }

    override suspend fun restoreDefaults() {
        categoryDao.upsertAll(defaultRows(nowProvider()))
    }

    private fun List<ManagedCategoryEntity>.toGroups(enabledOnly: Boolean): List<ManagedCategoryGroup> {
        val rows = if (enabledOnly) filter { it.enabled } else this
        val byParent = rows.filter { it.level == 2 }
            .groupBy { it.parentKey }
        return CategoryCatalog.expenseL1Categories.mapNotNull { l1 ->
            val l1Row = rows.firstOrNull { it.key == ManagedCategoryEntity.l1Key(l1) && it.level == 1 }
                ?: return@mapNotNull null
            if (enabledOnly && !l1Row.enabled) return@mapNotNull null
            ManagedCategoryGroup(
                l1 = l1,
                label = l1Row.name,
                l2Options = byParent[ManagedCategoryEntity.l1Key(l1)]
                    .orEmpty()
                    .sortedWith(
                        compareBy<ManagedCategoryEntity> {
                            CategoryCatalog.displayOrder(l1, it.name, it.builtIn, it.sortOrder)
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
                name = l1.label,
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
