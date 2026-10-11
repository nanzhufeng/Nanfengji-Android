package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.nanzhufeng.expensecapture.domain.model.L1Category
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT COUNT(*) FROM managed_categories WHERE builtIn = 0")
    suspend fun customCount(): Int

    @Query("DELETE FROM managed_categories WHERE builtIn = 0")
    suspend fun deleteCustom(): Int

    @Query("DELETE FROM managed_categories")
    suspend fun deleteAll(): Int

    @Query("SELECT * FROM managed_categories ORDER BY level, parentKey, sortOrder, name")
    fun observeAll(): Flow<List<ManagedCategoryEntity>>

    @Query("SELECT * FROM managed_categories WHERE enabled = 1 ORDER BY level, parentKey, sortOrder, name")
    fun observeEnabled(): Flow<List<ManagedCategoryEntity>>

    @Query("SELECT * FROM managed_categories ORDER BY level, parentKey, sortOrder, name")
    suspend fun listAll(): List<ManagedCategoryEntity>

    @Query("SELECT COUNT(*) FROM managed_categories")
    suspend fun count(): Int

    @Query("SELECT * FROM managed_categories WHERE `key` = :key LIMIT 1")
    suspend fun findByKey(key: String): ManagedCategoryEntity?

    @Query("SELECT * FROM managed_categories WHERE parentKey = :parentKey AND name = :name LIMIT 1")
    suspend fun findByParentAndName(parentKey: String, name: String): ManagedCategoryEntity?

    @Query("SELECT MAX(sortOrder) FROM managed_categories WHERE parentKey = :parentKey AND level = :level")
    suspend fun maxSortOrder(parentKey: String, level: Int): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: ManagedCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(categories: List<ManagedCategoryEntity>)

    @Query("UPDATE expenses SET l2Category = :newName WHERE l1Category = :l1 AND l2Category = :oldName")
    suspend fun renameExpenseReferences(l1: L1Category, oldName: String, newName: String)

    @Query("UPDATE subscription_plans SET l2Category = :newName WHERE l1Category = :l1 AND l2Category = :oldName")
    suspend fun renameSubscriptionReferences(l1: L1Category, oldName: String, newName: String)

    @Query("UPDATE personal_category_memories SET l2Category = :newName WHERE l1Category = :l1 AND l2Category = :oldName")
    suspend fun renameMemoryReferences(l1: L1Category, oldName: String, newName: String)

    @Query("UPDATE personal_category_rules SET l2Category = :newName WHERE l1Category = :l1 AND l2Category = :oldName")
    suspend fun renameRuleReferences(l1: L1Category, oldName: String, newName: String)

    /** 分类改名和当前账本/计划/派生学习结果原子同步，历史修正事实保持原值。 */
    @Transaction
    suspend fun upsertWithCategoryReferences(category: ManagedCategoryEntity) {
        val previous = findByKey(category.key)
        upsert(category)
        if (previous != null && previous.level == 2 && previous.name != category.name) {
            renameExpenseReferences(category.l1Category, previous.name, category.name)
            renameSubscriptionReferences(category.l1Category, previous.name, category.name)
            renameMemoryReferences(category.l1Category, previous.name, category.name)
            renameRuleReferences(category.l1Category, previous.name, category.name)
        }
    }

    /** 用户显式恢复目录默认：禁用废弃内建槽位，仅修改目录，不能重新分类账单。 */
    @Transaction
    suspend fun replaceBuiltInDirectoryDefaults(categories: List<ManagedCategoryEntity>) {
        val keys = categories.mapTo(mutableSetOf()) { it.key }
        for (row in listAll()) if (row.builtIn && row.key !in keys) upsert(row.copy(enabled = false))
        upsertAll(categories)
    }

}
