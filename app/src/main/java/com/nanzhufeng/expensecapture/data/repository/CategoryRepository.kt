package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.domain.model.L1Category
import kotlinx.coroutines.flow.Flow

data class ManagedL2Category(
    val key: String,
    val name: String,
    val builtIn: Boolean,
    val enabled: Boolean
)

data class ManagedCategoryGroup(
    val l1: L1Category,
    val label: String,
    val l2Options: List<ManagedL2Category>
) {
    fun defaultL2Name(): String = listOf(this).toRuntimeCategoryCatalog().defaultL2(l1)
}

interface CategoryRepository {
    fun observeEnabledGroups(): Flow<List<ManagedCategoryGroup>>
    fun observeAllGroups(): Flow<List<ManagedCategoryGroup>>
    fun observeAllRows(): Flow<List<ManagedCategoryEntity>>
    suspend fun enabledGroupsSnapshot(): List<ManagedCategoryGroup>
    suspend fun ensureSeeded()
    suspend fun addL1(name: String): L1Category
    suspend fun renameL1(l1: L1Category, name: String)
    suspend fun addL2(l1: L1Category, name: String): ManagedCategoryEntity
    suspend fun renameL2(key: String, name: String)
    suspend fun disableL2(key: String)
    suspend fun restoreDefaults()
}
