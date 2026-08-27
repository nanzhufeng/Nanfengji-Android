package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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
}
