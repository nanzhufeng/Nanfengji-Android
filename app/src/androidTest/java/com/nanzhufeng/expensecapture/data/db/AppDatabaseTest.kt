package com.nanzhufeng.expensecapture.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
}
