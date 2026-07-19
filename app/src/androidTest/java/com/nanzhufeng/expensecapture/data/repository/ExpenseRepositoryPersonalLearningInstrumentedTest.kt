package com.nanzhufeng.expensecapture.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImportedExpenseDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseRepositoryPersonalLearningInstrumentedTest {
    private lateinit var database: AppDatabase
    private lateinit var mutations: RoomLedgerMutationService

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        mutations = database.createInstrumentedLedgerMutations()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun twoConsistentCorrectionsOverrideLaterAutomaticFoodCategory() = runBlocking {
        val merchant = "个人固定商户"
        correctCategory(correctionExpense(1, merchant), L1Category.LEARNING)
        correctCategory(correctionExpense(2, merchant), L1Category.LEARNING)

        saveParsedEventIfNew(
            parsedEvent(merchant, L1Category.FOOD, "正餐", SourceType.ALIPAY)
        )

        val saved = savedAutomaticEvent(SourceType.ALIPAY)
        assertEquals(L1Category.LEARNING, saved.l1Category)
        assertEquals(CategoryCatalog.defaultL2(L1Category.LEARNING), saved.l2Category)
        val profile = profileForMerchant(merchant)
        assertEquals(2, profile.consistentCorrections)
        assertEquals(2, profile.totalCorrections)
    }

    @Test
    fun oneCorrectionDoesNotOverrideLaterAutomaticCategory() = runBlocking {
        val merchant = "单次修正商户"
        correctCategory(correctionExpense(1, merchant), L1Category.LEARNING)

        saveParsedEventIfNew(
            parsedEvent(merchant, L1Category.FOOD, "正餐", SourceType.WECHAT_PAY)
        )

        val saved = savedAutomaticEvent(SourceType.WECHAT_PAY)
        assertEquals(L1Category.FOOD, saved.l1Category)
        assertEquals("正餐", saved.l2Category)
    }

    @Test
    fun twoDifferentCorrectionsDoNotOverrideLaterAutomaticCategory() = runBlocking {
        val merchant = "不一致修正商户"
        correctCategory(correctionExpense(1, merchant), L1Category.LEARNING)
        correctCategory(correctionExpense(2, merchant), L1Category.SHOPPING)

        saveParsedEventIfNew(
            parsedEvent(merchant, L1Category.FOOD, "正餐", SourceType.BANK_CARD)
        )

        val saved = savedAutomaticEvent(SourceType.BANK_CARD)
        assertEquals(L1Category.FOOD, saved.l1Category)
        assertEquals(1, profileForMerchant(merchant).consistentCorrections)
    }

    @Test
    fun correctionSequenceAToBToBCreatesRuleOnlyAfterSecondB() = runBlocking {
        val merchant = "先改后稳定商户"
        correctCategory(correctionExpense(1, merchant), L1Category.LEARNING)
        correctCategory(correctionExpense(2, merchant), L1Category.SHOPPING)

        saveParsedEventIfNew(
            parsedEvent(merchant, L1Category.FOOD, "正餐", SourceType.TAOBAO)
        )

        assertEquals(L1Category.FOOD, savedAutomaticEvent(SourceType.TAOBAO).l1Category)
        assertEquals(1, profileForMerchant(merchant).consistentCorrections)

        correctCategory(correctionExpense(3, merchant), L1Category.SHOPPING)
        saveParsedEventIfNew(
            parsedEvent(
                merchant = merchant,
                category = L1Category.FOOD,
                l2 = "正餐",
                source = SourceType.PINDUODUO,
                timestamp = 1_800_000_900_000L
            )
        )

        val saved = savedAutomaticEvent(SourceType.PINDUODUO)
        assertEquals(L1Category.SHOPPING, saved.l1Category)
        assertEquals(CategoryCatalog.defaultL2(L1Category.SHOPPING), saved.l2Category)
        assertEquals(2, profileForMerchant(merchant).consistentCorrections)
    }

    @Test
    fun thirdDifferentCorrectionResetsConsistentCountAndDisablesPreviousRule() = runBlocking {
        val merchant = "第三次改类商户"
        correctCategory(correctionExpense(1, merchant), L1Category.LEARNING)
        correctCategory(correctionExpense(2, merchant), L1Category.LEARNING)
        correctCategory(correctionExpense(3, merchant), L1Category.FOOD)

        saveParsedEventIfNew(
            parsedEvent(merchant, L1Category.SHOPPING, "日用百货", SourceType.CREDIT_CARD)
        )

        val saved = savedAutomaticEvent(SourceType.CREDIT_CARD)
        assertEquals(L1Category.SHOPPING, saved.l1Category)
        val profile = profileForMerchant(merchant)
        assertEquals(L1Category.FOOD, profile.preferredCategory)
        assertEquals(1, profile.consistentCorrections)
        assertEquals(3, profile.totalCorrections)
    }

    @Test
    fun imageMonthReplacementAppliesPersonalRuleBeforeInsert() = runBlocking {
        val merchant = "图片固定商户"
        correctCategory(correctionExpense(1, merchant), L1Category.LEARNING)
        correctCategory(correctionExpense(2, merchant), L1Category.LEARNING)
        val imageTimestamp = LocalDateTime.of(2026, 7, 8, 12, 30)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        replaceParsedImageEventsForMonths(
            events = listOf(
                parsedEvent(
                    merchant = merchant,
                    category = L1Category.FOOD,
                    l2 = "正餐",
                    source = SourceType.IMAGE,
                    timestamp = imageTimestamp
                )
            ),
            validatedMonthKeys = setOf("2026-07")
        )

        val saved = savedAutomaticEvent(SourceType.IMAGE)
        assertEquals(L1Category.LEARNING, saved.l1Category)
        assertEquals(CategoryCatalog.defaultL2(L1Category.LEARNING), saved.l2Category)
    }

    @Test
    fun portableCsvAndXlsxRowsKeepImportedCategories() = runBlocking {
        val merchant = "可回导商户"
        correctCategory(correctionExpense(1, merchant), L1Category.LEARNING)
        correctCategory(correctionExpense(2, merchant), L1Category.LEARNING)

        saveExpenseIfNew(
            correctionExpense(0, merchant).copy(
                id = 0,
                l1Category = L1Category.FOOD,
                l2Category = "正餐",
                source = SourceType.CSV,
                dedupGroupId = "portable-csv"
            )
        )
        saveExpenseIfNew(
            correctionExpense(0, merchant).copy(
                id = 0,
                l1Category = L1Category.SHOPPING,
                l2Category = "日用百货",
                source = SourceType.XLSX,
                dedupGroupId = "portable-xlsx"
            )
        )

        assertEquals(L1Category.FOOD, database.expenseDao().findByDedupGroupId("portable-csv")?.l1Category)
        assertEquals(L1Category.SHOPPING, database.expenseDao().findByDedupGroupId("portable-xlsx")?.l1Category)
    }

    @Test
    fun categoryCorrectionTransactionRollsBackProfileAndWeightsWhenExpenseUpdateFails() = runBlocking {
        val merchant = "事务回滚商户"
        val expense = correctionExpense(99, merchant)
        database.expenseDao().insert(expense)
        val transactionalMutations = database.createInstrumentedLedgerMutations(
            expenseDao = RejectCorrectedExpenseDao(database.expenseDao())
        )

        try {
            transactionalMutations.correctCategory(expense.id, L1Category.LEARNING)
            fail("最终流水更新失败时应抛出异常")
        } catch (expected: IllegalStateException) {
            assertEquals("模拟最终流水写入失败", expected.message)
        }

        assertNull(database.merchantLearningDao().profileForMerchant(merchant))
        assertTrue(database.merchantLearningDao().weightsForMerchant(merchant).isEmpty())
        assertNull(database.expenseDao().findByDedupGroupId("correction-$merchant-99"))
    }

    private suspend fun correctCategory(expense: ExpenseEntity, category: L1Category) {
        database.expenseDao().insert(expense)
        assertEquals(
            LedgerMutationResult.Updated(expense.id),
            mutations.correctCategory(expense.id, category)
        )
    }

    private suspend fun saveParsedEventIfNew(event: ParsedExpenseEvent) {
        assertTrue(
            mutations.recordAutomaticEvent(event, AutomaticEventPolicy.STANDARD_WINDOW) is
                LedgerMutationResult.Created
        )
    }

    private suspend fun replaceParsedImageEventsForMonths(
        events: List<ParsedExpenseEvent>,
        validatedMonthKeys: Set<String>
    ) {
        mutations.replaceReviewedImageMonths(events, validatedMonthKeys)
    }

    private suspend fun saveExpenseIfNew(expense: ExpenseEntity) {
        val result = mutations.importReviewedRows(
            listOf(
                ImportedExpenseDraft(
                    amount = expense.amount,
                    refundAmount = expense.refundAmount,
                    refundNote = expense.refundNote,
                    refundUpdatedAt = expense.refundUpdatedAt,
                    merchant = expense.merchant,
                    normalizedMerchant = expense.normalizedMerchant,
                    rawText = expense.rawText,
                    userRemark = expense.userRemark,
                    l1Category = expense.l1Category,
                    l2Category = expense.l2Category,
                    region = expense.region,
                    currencyCode = expense.currencyCode,
                    accountName = expense.accountName,
                    importEvidence = expense.importEvidence,
                    timestamp = expense.timestamp,
                    source = expense.source,
                    confidence = expense.confidence,
                    userCorrected = expense.userCorrected,
                    eventType = expense.eventType,
                    includedInSpending = expense.includedInSpending,
                    dedupGroupId = expense.dedupGroupId,
                    createdAt = expense.createdAt,
                    updatedAt = expense.updatedAt
                )
            )
        ).single()
        assertTrue(result is LedgerMutationResult.Created)
    }

    private suspend fun savedAutomaticEvent(source: SourceType): ExpenseEntity =
        database.expenseDao().listIncludedExpenses(0, Long.MAX_VALUE).single { it.source == source }

    private fun profileForMerchant(normalizedMerchant: String): ProfileSnapshot =
        database.openHelper.writableDatabase.query(
            "SELECT preferredCategory, totalCorrections, consistentCorrections " +
                "FROM merchant_profiles WHERE normalizedMerchant = ?",
            arrayOf(normalizedMerchant)
        ).use { cursor ->
            check(cursor.moveToFirst()) { "商户学习档案不存在：$normalizedMerchant" }
            ProfileSnapshot(
                preferredCategory = L1Category.valueOf(cursor.getString(0)),
                totalCorrections = cursor.getInt(1),
                consistentCorrections = cursor.getInt(2)
            )
        }

    private fun correctionExpense(id: Long, merchant: String): ExpenseEntity = ExpenseEntity(
        id = id,
        amount = 10.0 + id,
        merchant = merchant,
        normalizedMerchant = merchant,
        rawText = "人工修正",
        l1Category = L1Category.OTHER_ABNORMAL,
        l2Category = "其他消费",
        region = Region.CN,
        timestamp = 1_700_000_000_000L + id,
        source = SourceType.MANUAL,
        confidence = 1.0,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "correction-$merchant-$id"
    )

    private fun parsedEvent(
        merchant: String,
        category: L1Category,
        l2: String,
        source: SourceType,
        timestamp: Long = 1_800_000_000_000L
    ): ParsedExpenseEvent = ParsedExpenseEvent(
        amount = 88.0,
        merchant = merchant,
        normalizedMerchant = merchant,
        rawText = "$merchant 自动分类 $l2",
        l1Category = category,
        l2Category = l2,
        region = Region.CN,
        timestamp = timestamp,
        sourceType = source,
        eventType = EventType.EXPENSE,
        confidence = 0.95
    )

    private data class ProfileSnapshot(
        val preferredCategory: L1Category,
        val totalCorrections: Int,
        val consistentCorrections: Int
    )

    private class RejectCorrectedExpenseDao(
        private val delegate: ExpenseDao
    ) : ExpenseDao by delegate {
        override suspend fun insert(expense: ExpenseEntity): Long {
            check(!expense.userCorrected) { "模拟最终流水写入失败" }
            return delegate.insert(expense)
        }
    }
}
