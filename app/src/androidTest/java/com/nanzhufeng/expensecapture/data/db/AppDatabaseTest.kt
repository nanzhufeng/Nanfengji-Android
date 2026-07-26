package com.nanzhufeng.expensecapture.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertsExpenseAndReadsTodayIncludedExpenses() = runBlocking {
        db.expenseDao().insert(
            ExpenseEntity(
                amount = 42.80,
                merchant = "美团",
                normalizedMerchant = "美团",
                rawText = "美团月付支付成功42.80元",
                l1Category = L1Category.FOOD,
                region = Region.CN,
                timestamp = 1_000L,
                source = SourceType.MEITUAN_MONTHLY_PAY,
                confidence = 0.9,
                eventType = EventType.EXPENSE,
                includedInSpending = true,
                dedupGroupId = "group-1"
            )
        )
        db.expenseDao().insert(
            ExpenseEntity(
                amount = 42.80,
                merchant = "美团月付还款",
                normalizedMerchant = "美团",
                rawText = "美团月付还款成功42.80元",
                l1Category = L1Category.FOOD,
                region = Region.CN,
                timestamp = 1_500L,
                source = SourceType.MEITUAN_MONTHLY_PAY,
                confidence = 0.9,
                eventType = EventType.REPAYMENT,
                includedInSpending = false,
                dedupGroupId = "group-2"
            )
        )

        val rows = db.expenseDao().listIncludedExpenses(0L, 2_000L)
        assertEquals(1, rows.size)
        assertEquals("美团", rows.first().merchant)
    }

    @Test
    fun screenshotDedupHistoryOnlyContainsEvidenceLinkedToAnExistingExpense() = runBlocking {
        val expense = ExpenseEntity(
            amount = 38.90,
            merchant = "演示商家",
            normalizedMerchant = "演示商家",
            rawText = "合成订单",
            l1Category = L1Category.FOOD,
            region = Region.CN,
            timestamp = 1_000L,
            source = SourceType.TAOBAO,
            confidence = 0.9,
            eventType = EventType.EXPENSE,
            includedInSpending = true,
            dedupGroupId = "taobao-order-1"
        )
        val expenseId = db.expenseDao().insert(expense)
        val evidenceId = db.screenshotEvidenceDao().insert(
            ScreenshotEvidenceEntity(
                mediaStoreId = 101L,
                contentUri = "content://synthetic/101",
                capturedAt = 1_000L,
                observedAt = 1_001L,
                rawText = "合成订单",
                linkedExpenseId = expenseId,
                decision = ScreenshotCaptureDecision.IMPORTED,
                decisionReason = "已取得金额和商户"
            )
        )
        db.screenshotEvidenceDao().insert(
            ScreenshotEvidenceEntity(
                mediaStoreId = 102L,
                contentUri = "content://synthetic/102",
                capturedAt = 1_100L,
                observedAt = 1_101L,
                rawText = "孤立重复证据",
                linkedExpenseId = 0L,
                decision = ScreenshotCaptureDecision.DUPLICATE,
                decisionReason = "历史错误重复"
            )
        )

        assertEquals(listOf(evidenceId), db.screenshotEvidenceDao().listDedupHistory().map { it.id })

        val linkedEvidence = requireNotNull(db.screenshotEvidenceDao().findById(evidenceId))
        db.screenshotEvidenceDao().update(
            linkedEvidence.copy(
                linkedExpenseId = null,
                decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
                decisionReason = "关联流水已删除，需重新核对"
            )
        )
        db.expenseDao().delete(requireNotNull(db.expenseDao().findById(expenseId)))

        assertEquals(emptyList<ScreenshotEvidenceEntity>(), db.screenshotEvidenceDao().listDedupHistory())
    }
}
