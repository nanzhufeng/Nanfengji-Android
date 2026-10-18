package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.CategoryDao
import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.domain.model.L1Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryRepositoryImplTest {
    @Test fun managerAndEntryKeepCustomCategoriesBeforeOtherWithoutChangingStoredOrder() = runTest {
        val dao = FakeCategoryDao()
        val repository = CategoryRepositoryImpl(dao, nowProvider = { 9000L })
        repository.ensureSeeded()
        val pets = repository.addL1("分类顺序测试宠物")
        val travel = repository.addL1("分类顺序测试旅行")
        val storedBefore = dao.listAll()
        val expectedTail = listOf(pets, travel, L1Category.OTHER_ABNORMAL)
        val manager = repository.observeAllGroups().first().map { it.l1 }
        val entry = repository.observeEnabledGroups().first().map { it.l1 }
        assertEquals(expectedTail, manager.takeLast(3))
        assertEquals(manager, entry)
        assertEquals(entry, repository.enabledGroupsSnapshot().map { it.l1 })
        assertEquals(storedBefore, dao.listAll())
    }

    @Test fun renamedDefaultKeepsItsDisplayOrderAndDefaultSelection() = runTest {
        val repository = CategoryRepositoryImpl(FakeCategoryDao(), nowProvider = { 1000L })
        repository.ensureSeeded()
        repository.renameL2(ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 4), "配送餐食")
        val food = repository.enabledGroupsSnapshot().first { it.l1 == L1Category.FOOD }
        assertEquals("配送餐食", food.l2Options.first().name)
        assertEquals("配送餐食", food.defaultL2Name())
    }

    @Test
    fun ensureSeededCreatesDefaultExpenseCategoryTree() = runTest {
        val dao = FakeCategoryDao()
        val repository = CategoryRepositoryImpl(dao, nowProvider = { 1000L })

        repository.ensureSeeded()

        val groups = repository.enabledGroupsSnapshot()
        assertTrue(groups.any { it.l1 == L1Category.FOOD && it.l2Options.isNotEmpty() })
        assertFalse(groups.any { it.l1 == L1Category.INCOME })
        assertNotNull(dao.findByKey(ManagedCategoryEntity.l1Key(L1Category.MEMBERSHIP)))
        assertEquals(
            listOf("AI", "OpenRouter", "ChatGPT", "Claude", "Apple", "酷狗", "知识星球", "京东", "其他会员"),
            groups.first { it.l1 == L1Category.MEMBERSHIP }.l2Options.map { it.name }
        )
    }

    @Test
    fun ensureSeededUpgradesLegacyTwoOptionMembershipWithoutDuplicatingRows() = runTest {
        val dao = FakeCategoryDao()
        val parentKey = ManagedCategoryEntity.l1Key(L1Category.MEMBERSHIP)
        dao.upsert(
            ManagedCategoryEntity(parentKey, 1, "", L1Category.MEMBERSHIP, "会员订阅", 4, builtIn = true)
        )
        dao.upsert(
            ManagedCategoryEntity(
                ManagedCategoryEntity.defaultL2Key(L1Category.MEMBERSHIP, 0),
                2,
                parentKey,
                L1Category.MEMBERSHIP,
                "AI",
                0,
                builtIn = true
            )
        )
        dao.upsert(
            ManagedCategoryEntity(
                ManagedCategoryEntity.defaultL2Key(L1Category.MEMBERSHIP, 1),
                2,
                parentKey,
                L1Category.MEMBERSHIP,
                "其他会员",
                1,
                builtIn = true
            )
        )
        val repository = CategoryRepositoryImpl(dao, nowProvider = { 1500L })

        repository.ensureSeeded()
        repository.ensureSeeded()

        val membership = repository.enabledGroupsSnapshot().first { it.l1 == L1Category.MEMBERSHIP }
        assertEquals(
            listOf("AI", "OpenRouter", "ChatGPT", "Claude", "Apple", "酷狗", "知识星球", "京东", "其他会员"),
            membership.l2Options.map { it.name }
        )
        assertEquals(9, membership.l2Options.size)
        assertEquals(
            "其他会员",
            dao.findByKey(ManagedCategoryEntity.defaultL2Key(L1Category.MEMBERSHIP, 1))?.name
        )
    }

    @Test
    fun addRenameAndDisableL2CategoryPersistsInEnabledGroups() = runTest {
        val dao = FakeCategoryDao()
        val repository = CategoryRepositoryImpl(dao, nowProvider = { 2000L })
        repository.ensureSeeded()

        val added = repository.addL2(L1Category.FOOD, "夜宵")
        repository.renameL2(added.key, "咖啡")
        repository.disableL2(added.key)

        val saved = dao.findByKey(added.key)
        assertEquals("咖啡", saved?.name)
        assertEquals(false, saved?.enabled)
        val foodOptions = repository.enabledGroupsSnapshot()
            .first { it.l1 == L1Category.FOOD }
            .l2Options
            .map { it.name }
        assertFalse(foodOptions.contains("咖啡"))
    }

    @Test
    fun ensureSeededPreservesRestoredBuiltInRenameAndDisabledStateByStableKey() = runTest {
        val dao = FakeCategoryDao()
        val repository = CategoryRepositoryImpl(dao, nowProvider = { 2500L })
        repository.ensureSeeded()
        val key = ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, 2)
        val restored = requireNotNull(dao.findByKey(key)).copy(
            name = "日常用餐",
            enabled = false,
            updatedAt = 2400L
        )
        dao.upsert(restored)

        repository.ensureSeeded()

        assertEquals(restored, dao.findByKey(key))
        assertEquals(
            1,
            dao.listAll().count { it.key == key }
        )
        assertFalse(
            repository.enabledGroupsSnapshot()
                .first { it.l1 == L1Category.FOOD }
                .l2Options
                .any { it.key == key }
        )
    }

    @Test
    fun disablingL1CategoryIsRejected() = runTest {
        val dao = FakeCategoryDao()
        val repository = CategoryRepositoryImpl(dao, nowProvider = { 3000L })
        repository.ensureSeeded()

        val result = runCatching {
            repository.disableL2(ManagedCategoryEntity.l1Key(L1Category.FOOD))
        }

        assertTrue(result.isFailure)
        assertEquals(true, dao.findByKey(ManagedCategoryEntity.l1Key(L1Category.FOOD))?.enabled)
    }

    @Test
    fun existingFoodRowsUseCanonicalDisplayOrderWithoutRewritingStoredRows() = runTest {
        val dao = FakeCategoryDao()
        val repository = CategoryRepositoryImpl(dao, nowProvider = { 4000L })
        repository.ensureSeeded()
        val parentKey = ManagedCategoryEntity.l1Key(L1Category.FOOD)
        listOf("早中晚餐", "烟酒茶", "零食水果", "外卖")
            .forEachIndexed { index, name ->
                val row = requireNotNull(dao.findByParentAndName(parentKey, name))
                dao.upsert(row.copy(sortOrder = index))
            }
        repository.addL2(L1Category.FOOD, "夜宵")

        val foodOptions = repository.enabledGroupsSnapshot()
            .first { it.l1 == L1Category.FOOD }
            .l2Options
            .map { it.name }

        assertEquals(
            listOf("外卖", "烟酒茶", "零食水果", "夜宵", "早中晚餐"),
            foodOptions
        )
        assertEquals(
            listOf("打车公交", "地铁高铁", "飞机出行", "充电加油停车", "共享出行"),
            repository.enabledGroupsSnapshot()
                .first { it.l1 == L1Category.TRANSPORT }
                .l2Options
                .map { it.name }
        )
    }

    @Test fun customPrimaryCanBeAddedRenamedAndReloadedWithoutChangingIdentity() = runTest {
        val dao = FakeCategoryDao()
        val repository = CategoryRepositoryImpl(dao, nowProvider = { 5000L })
        repository.ensureSeeded()
        val l1 = repository.addL1("宠物生活")
        val identity = l1.name
        repository.addL2(l1, "宠物医疗")
        repository.renameL1(l1, "宠物开销")
        val reloaded = CategoryRepositoryImpl(dao).enabledGroupsSnapshot().first { it.l1 == l1 }
        assertEquals(identity, reloaded.l1.name)
        assertEquals("宠物开销", reloaded.label)
        assertEquals("宠物开销", L1Category.valueOf(identity).label)
        assertEquals(listOf("其他消费", "宠物医疗"), reloaded.l2Options.map { it.name })
        assertTrue(runCatching { repository.addL1("宠物开销") }.isFailure)
        assertTrue(runCatching { repository.renameL1(l1, "饮食消费") }.isFailure)
    }

    @Test fun legacyMealsMergeOnceAndUserRenamedDefaultsArePreserved() = runTest {
        val dao = FakeCategoryDao()
        val parent = ManagedCategoryEntity.l1Key(L1Category.FOOD)
        dao.upsert(ManagedCategoryEntity(parent, 1, "", L1Category.FOOD, "饮食消费", 0, builtIn = true))
        listOf("早餐", "正餐", "饮料咖啡", "零食水果", "外卖聚餐").forEachIndexed { index, name ->
            dao.upsert(ManagedCategoryEntity(ManagedCategoryEntity.defaultL2Key(L1Category.FOOD, index),
                2, parent, L1Category.FOOD, name, index, builtIn = true))
        }
        val repository = CategoryRepositoryImpl(dao)
        repository.ensureSeeded()
        repository.ensureSeeded()
        assertEquals(listOf("外卖", "烟酒茶", "零食水果", "早中晚餐"),
            repository.enabledGroupsSnapshot().first { it.l1 == L1Category.FOOD }.l2Options.map { it.name })
        repository.renameL1(L1Category.FOOD, "吃饭开销")
        repository.ensureSeeded()
        assertEquals("吃饭开销", repository.enabledGroupsSnapshot().first { it.l1 == L1Category.FOOD }.label)
        repository.renameL1(L1Category.FOOD, "饮食消费")
    }

    private class FakeCategoryDao : CategoryDao {
        private val rows = linkedMapOf<String, ManagedCategoryEntity>()

        override suspend fun customCount(): Int = rows.values.count { !it.builtIn }

        override suspend fun deleteCustom(): Int {
            val keys = rows.values.filter { !it.builtIn }.map { it.key }
            keys.forEach(rows::remove)
            return keys.size
        }

        override suspend fun deleteAll(): Int = rows.size.also { rows.clear() }

        override fun observeAll(): Flow<List<ManagedCategoryEntity>> = flowOf(listAllSorted())

        override fun observeEnabled(): Flow<List<ManagedCategoryEntity>> =
            flowOf(listAllSorted().filter { it.enabled })

        override suspend fun listAll(): List<ManagedCategoryEntity> = listAllSorted()

        override suspend fun count(): Int = rows.size

        override suspend fun findByKey(key: String): ManagedCategoryEntity? = rows[key]

        override suspend fun findByParentAndName(parentKey: String, name: String): ManagedCategoryEntity? =
            rows.values.firstOrNull { it.parentKey == parentKey && it.name == name }

        override suspend fun maxSortOrder(parentKey: String, level: Int): Int? =
            rows.values
                .filter { it.parentKey == parentKey && it.level == level }
                .maxOfOrNull { it.sortOrder }

        override suspend fun upsert(category: ManagedCategoryEntity) {
            rows[category.key] = category
        }

        override suspend fun upsertAll(categories: List<ManagedCategoryEntity>) {
            categories.forEach { upsert(it) }
        }

        override suspend fun renameExpenseReferences(l1: L1Category, oldName: String, newName: String) = Unit
        override suspend fun renameSubscriptionReferences(l1: L1Category, oldName: String, newName: String) = Unit
        override suspend fun renameMemoryReferences(l1: L1Category, oldName: String, newName: String) = Unit
        override suspend fun renameRuleReferences(l1: L1Category, oldName: String, newName: String) = Unit

        private fun listAllSorted(): List<ManagedCategoryEntity> =
            rows.values.sortedWith(
                compareBy<ManagedCategoryEntity> { it.level }
                    .thenBy { it.parentKey }
                    .thenBy { it.sortOrder }
                    .thenBy { it.name }
            )
    }
}
