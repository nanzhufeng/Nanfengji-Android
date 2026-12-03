package com.nanzhufeng.expensecapture.ui.capture

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.room.Room
import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.data.repository.CategoryRepositoryImpl
import com.nanzhufeng.expensecapture.data.repository.LedgerTransactionRunner
import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.data.repository.RoomLedgerMutationService
import com.nanzhufeng.expensecapture.data.repository.toRuntimeCategoryCatalog
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Runs the real editor and picker on a local JVM, without an Android device. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExpenseEditCategoryInteractionTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var database: AppDatabase
    private lateinit var repository: CategoryRepositoryImpl
    private lateinit var mutations: RoomLedgerMutationService
    private lateinit var original: ExpenseEntity
    private val groups = mutableStateOf<List<ManagedCategoryGroup>>(emptyList())
    private val editorDraft = mutableStateOf<ExpenseEditorDraft?>(null)
    private val editorGeneration = mutableStateOf(0)
    private val savedCount = AtomicInteger()
    private var submitted: ExpenseEditorDraft? = null

    @Before fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repository = CategoryRepositoryImpl(database.categoryDao())
        repository.ensureSeeded()
        groups.value = repository.enabledGroupsSnapshot()
        mutations = RoomLedgerMutationService(
            expenseDao = database.expenseDao(),
            merchantLearningDao = database.merchantLearningDao(),
            subscriptionDao = database.subscriptionDao(),
            transactionRunner = object : LedgerTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T = database.withTransaction { block() }
            },
            detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
            rateSnapshots = object : ExpenseRateSnapshotPreparer {
                override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?) = entity
            },
            categoryCatalogProvider = { repository.enabledGroupsSnapshot().toRuntimeCategoryCatalog() }
        )
    }

    @After fun tearDown() { database.close() }

    @Test fun changingSecondaryCategoryUpdatesSummaryAndSubmittedDraft() {
        begin()
        chooseSecondary("饮食消费 · 早中晚餐", "外卖")
        saveAndAssert(L1Category.FOOD, "外卖")
        reopen()
        compose.onNodeWithText("饮食消费 · 外卖").assertIsDisplayed()
    }

    @Test fun repeatedChangesAndPrimarySwitchSaveOnlyTheFinalChoice() {
        begin()
        chooseSecondary("饮食消费 · 早中晚餐", "外卖")
        chooseSecondary("饮食消费 · 外卖", "零食水果")
        compose.onNodeWithText("饮食消费 · 零食水果").performClick()
        compose.onNodeWithText("购物消费").performScrollTo().performClick()
        compose.onNodeWithText("支出分类").assertIsDisplayed()
        compose.onNodeWithText("日用百货").performClick()
        compose.mainClock.advanceTimeBy(350)
        compose.waitForIdle()
        compose.onNodeWithText("支出分类").assertDoesNotExist()
        compose.onNodeWithText("购物消费 · 日用百货").assertIsDisplayed()
        saveAndAssert(L1Category.SHOPPING, "日用百货")
        reopen()
        compose.onNodeWithText("购物消费 · 日用百货").assertIsDisplayed()
    }

    @Test fun selectedIdentityFollowsRenameEvenWhenAnotherCategoryReusesItsOldName() {
        begin()
        chooseSecondary("饮食消费 · 早中晚餐", "外卖")
        compose.runOnIdle {
            runBlocking {
                val selectedKey = groups.value.first { it.l1 == L1Category.FOOD }.l2Options.first { it.name == "外卖" }.key
                repository.renameL2(selectedKey, "配送餐食")
                repository.addL2(L1Category.FOOD, "外卖")
                groups.value = repository.enabledGroupsSnapshot()
            }
        }
        compose.onNodeWithText("饮食消费 · 配送餐食").assertIsDisplayed()
        saveAndAssert(L1Category.FOOD, "配送餐食")
    }

    @Test fun restoredEditorKeepsSelectedNameAndKeyConsistent() {
        val restoration = StateRestorationTester(compose)
        begin(restoration = restoration)
        chooseSecondary("饮食消费 · 早中晚餐", "零食水果")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("饮食消费 · 零食水果").assertIsDisplayed()
        saveAndAssert(L1Category.FOOD, "零食水果")
    }

    @Test fun pickerWithoutLoadedCatalogAlsoSavesTheLatestChoice() {
        begin(useFallbackCatalog = true)
        chooseSecondary("饮食消费 · 早中晚餐", "外卖")
        saveAndAssert(L1Category.FOOD, "外卖")
    }

    @Test fun removeFromListAlsoPersistsTheLatestCategory() {
        begin()
        chooseSecondary("饮食消费 · 早中晚餐", "外卖")
        compose.onNodeWithContentDescription("更多").performClick()
        compose.onNodeWithText("从列表移除").performClick()
        compose.onNodeWithText("移除").performClick()
        awaitSaved()
        assertStored(L1Category.FOOD, "外卖")
        assertTrue(runBlocking { database.expenseDao().findById(original.id) }!!.hiddenFromDefaultViews)
    }

    @Test fun incomeCategoryChoiceSavesAndSurvivesReopening() {
        begin(L1Category.INCOME, "工资收入", EventType.INCOME)
        chooseSecondary("工资收入", "外包收入")
        saveAndAssert(L1Category.INCOME, "外包收入")
        reopen()
        compose.onNodeWithText("外包收入").assertIsDisplayed()
    }

    @Test fun switchingIncomeAndExpenseKeepsTheirCategoryChoicesSeparate() {
        begin()
        chooseSecondary("饮食消费 · 早中晚餐", "外卖")
        compose.onNodeWithText("收入").performClick()
        chooseSecondary("工资收入", "外包收入")
        compose.onNodeWithText("支出").performClick()
        compose.onNodeWithText("饮食消费 · 外卖").assertIsDisplayed()
        compose.onNodeWithText("收入").performClick()
        compose.onNodeWithText("外包收入").assertIsDisplayed()
        compose.onNodeWithText("支出").performClick()
        saveAndAssert(L1Category.FOOD, "外卖")
    }

    @Test fun disabledSelectedIdentityCannotSilentlyBecomeANewSameNamedCategory() {
        val restoration = StateRestorationTester(compose)
        begin(restoration = restoration)
        chooseSecondary("饮食消费 · 早中晚餐", "外卖")
        compose.runOnIdle {
            runBlocking {
                val key = groups.value.first { it.l1 == L1Category.FOOD }.l2Options.first { it.name == "外卖" }.key
                repository.disableL2(key)
                repository.addL2(L1Category.FOOD, "外卖")
                groups.value = repository.enabledGroupsSnapshot()
            }
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("保存").performScrollTo().performClick()
        compose.onNodeWithText("所选分类已停用或不存在，请重新选择分类").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, savedCount.get()) }
        assertStored(L1Category.FOOD, "早中晚餐")
        chooseSecondary("饮食消费 · 外卖", "外卖")
        saveAndAssert(L1Category.FOOD, "外卖")
    }

    @Test fun fallbackSelectionKeepsItsBuiltInIdentityWhenTheLiveCatalogArrives() {
        begin(useFallbackCatalog = true)
        chooseSecondary("饮食消费 · 早中晚餐", "外卖")
        compose.runOnIdle {
            runBlocking {
                val key = repository.enabledGroupsSnapshot().first { it.l1 == L1Category.FOOD }
                    .l2Options.first { it.name == "外卖" }.key
                repository.renameL2(key, "配送餐食")
                repository.addL2(L1Category.FOOD, "外卖")
                groups.value = repository.enabledGroupsSnapshot()
            }
        }
        compose.onNodeWithText("饮食消费 · 配送餐食").assertIsDisplayed()
        saveAndAssert(L1Category.FOOD, "配送餐食")
    }

    @Test fun editingWholeAmountCanEnterCentsAndLongPressClearsOnlyTheDraft() {
        begin(amount = 21.0)
        compose.onNodeWithText("21.00").performClick()
        compose.onNodeWithText(".").performClick()
        compose.onNodeWithText("4").performClick()
        compose.onNodeWithText("21.4").assertIsDisplayed()
        compose.onNodeWithText("⌫").performClick()
        compose.onNodeWithText("21.").assertIsDisplayed()
        compose.onNodeWithText("⌫").performTouchInput { longClick() }
        compose.onNodeWithText("0.00").assertIsDisplayed()
        assertEquals(21.0, runBlocking { database.expenseDao().listAll().single().amount }, 0.0)
        listOf(".", "5", "0", "+", ".", "2", "5", "-", ".", "1", "0").forEach {
            compose.onNodeWithText(it).performClick()
        }
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithText("0.65").assertIsDisplayed()
        compose.onNodeWithText("保存").performScrollTo().performClick()
        awaitSaved()
        assertEquals(0.65, runBlocking { database.expenseDao().listAll().single().amount }, 0.0)
    }

    @Test fun newManualEntrySavesItsSelectedCategoryWithoutChangingExistingRows() {
        begin(newEntry = true)
        chooseSecondary("饮食消费 · 早中晚餐", "外卖")
        compose.onNodeWithText("21.20").performClick()
        listOf("+", ".", "5", "0", "-", ".", "2", "5").forEach {
            compose.onNodeWithText(it).performClick()
        }
        compose.onNodeWithText("保存").performScrollTo().performClick()
        awaitSaved()
        val rows = runBlocking { database.expenseDao().listAll() }
        assertEquals(2, rows.size)
        assertEquals(original, rows.single { it.id == original.id })
        val created = rows.single { it.id != original.id }
        assertEquals(L1Category.FOOD, created.l1Category)
        assertEquals("外卖", created.l2Category)
        assertEquals(EventType.EXPENSE, created.eventType)
        assertEquals(SourceType.MANUAL, created.source)
        assertEquals(21.45, created.amount, 0.0)
    }

    @Test fun restoringAnIncomeGroupKeepsThePreviousExpenseSelection() {
        val restoration = StateRestorationTester(compose)
        begin(restoration = restoration)
        chooseSecondary("饮食消费 · 早中晚餐", "外卖")
        compose.onNodeWithText("收入").performClick()
        compose.onNodeWithText("工资收入").performClick()
        compose.onNodeWithText("其他收入").performClick()
        compose.onNodeWithText("利息收入").performClick()
        compose.mainClock.advanceTimeBy(350)
        compose.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("利息收入").assertIsDisplayed()
        compose.onNodeWithText("支出").performClick()
        compose.onNodeWithText("饮食消费 · 外卖").assertIsDisplayed()
        saveAndAssert(L1Category.FOOD, "外卖")
    }

    @Test fun newEntryCannotSaveAnUnavailableInitialCategory() {
        disableMealBeforeOpening()
        begin(newEntry = true)
        compose.onNodeWithText("保存").performScrollTo().performClick()
        compose.onNodeWithText("所选分类已停用或不存在，请重新选择分类").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, savedCount.get()) }
        assertEquals(1, runBlocking { database.expenseDao().listAll() }.size)
    }

    @Test fun unchangedHistoricalDisabledCategoryCanStillBeSaved() {
        disableMealBeforeOpening()
        begin()
        saveAndAssert(L1Category.FOOD, "早中晚餐")
    }

    @Test fun fullCalendarReplacesShortcutPopupAndReturnsWithoutLosingDraft() {
        begin()
        val originalDate = java.time.Instant.ofEpochMilli(original.timestamp)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        compose.onNodeWithText(originalDate).performClick()
        compose.mainClock.advanceTimeBy(350)
        compose.onNodeWithText("打开完整日期选择").performClick()
        compose.onNodeWithText("打开完整日期选择").assertDoesNotExist()
        compose.onNodeWithTag("date-picker-card").assertExists()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithTag("date-picker-card").assertDoesNotExist()
        compose.onNodeWithText("打开完整日期选择").assertIsDisplayed().performClick()
        compose.onNodeWithText("确认").performClick()
        compose.onNodeWithTag("date-picker-card").assertDoesNotExist()
        compose.onNodeWithText("打开完整日期选择").assertIsDisplayed()
        assertEquals(0, savedCount.get())
        assertStored(L1Category.FOOD, "早中晚餐")
    }

    private fun disableMealBeforeOpening() = runBlocking {
        val key = groups.value.first { it.l1 == L1Category.FOOD }.l2Options.first { it.name == "早中晚餐" }.key
        repository.disableL2(key)
        groups.value = repository.enabledGroupsSnapshot()
    }

    private fun begin(
        l1: L1Category = L1Category.FOOD,
        l2: String = "早中晚餐",
        type: EventType = EventType.EXPENSE,
        restoration: StateRestorationTester? = null,
        useFallbackCatalog: Boolean = false,
        newEntry: Boolean = false,
        amount: Double = 21.20
    ) {
        val seed = ExpenseEntity(amount = amount, merchant = "测试餐厅", normalizedMerchant = "测试餐厅",
            rawText = "本地合成证据", userRemark = "午饭", l1Category = l1, l2Category = l2,
            region = Region.CN, timestamp = 1_700_000_000_000L, source = SourceType.IMAGE,
            confidence = 0.9, eventType = type, includedInSpending = type.includedInSpending,
            dedupGroupId = "category-edit-ui-test")
        original = seed.copy(id = runBlocking { database.expenseDao().insert(seed) })
        editorDraft.value = original.toEditorDraft().let {
            if (newEntry) it.copy(expenseId = null, merchant = "", source = SourceType.MANUAL) else it
        }
        if (useFallbackCatalog) groups.value = emptyList()
        val content: @Composable () -> Unit = {
            ExpenseCaptureTheme {
                key(editorGeneration.value) {
                    ExpenseEditScreen(draft = requireNotNull(editorDraft.value), onBack = {},
                        onSave = { submitted = it; mutations.saveEditorDraft(it) },
                        onSaved = { savedCount.incrementAndGet() }, categoryGroups = groups.value)
                }
            }
        }
        if (restoration == null) compose.setContent(content) else restoration.setContent(content)
    }

    private fun chooseSecondary(summary: String, option: String) {
        compose.onNodeWithText(summary).performClick()
        compose.onNodeWithText(option).performClick()
        // Wait for the real close animation before interacting with the editor again.
        compose.mainClock.advanceTimeBy(350)
        compose.waitForIdle()
    }

    private fun saveAndAssert(l1: L1Category, l2: String) {
        compose.onNodeWithText("保存").performScrollTo().performClick()
        awaitSaved()
        assertEquals(l1, submitted?.l1Category)
        assertEquals(l2, submitted?.l2Category)
        assertStored(l1, l2)
    }

    private fun awaitSaved() = compose.waitUntil(5_000) { savedCount.get() == 1 }

    private fun assertStored(l1: L1Category, l2: String) {
        val row = runBlocking { requireNotNull(database.expenseDao().findById(original.id)) }
        assertEquals(l1, row.l1Category)
        assertEquals(l2, row.l2Category)
        assertEquals(original.amount, row.amount, 0.0)
        assertEquals(original.timestamp, row.timestamp)
        assertEquals(original.currencyCode, row.currencyCode)
        assertEquals(original.userRemark, row.userRemark)
        assertEquals(original.rawText, row.rawText)
        assertEquals(original.source, row.source)
        assertEquals(original.eventType, row.eventType)
        assertEquals(1, runBlocking { database.expenseDao().listAll() }.size)
    }

    private fun reopen() {
        compose.runOnIdle {
            editorDraft.value = runBlocking { requireNotNull(database.expenseDao().findById(original.id)) }.toEditorDraft()
            editorGeneration.value += 1
        }
    }
}
