package com.nanzhufeng.expensecapture.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubscriptionDaoInstrumentedTest {
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun occurrenceUniqueIndexAllowsOnlyOneRowForPlanAndPeriod() = runBlocking {
        val planId = database.subscriptionDao().insertPlan(
            SubscriptionPlanEntity(
                planKey = "plan-chatgpt",
                displayName = "ChatGPT Plus",
                merchant = "OpenAI",
                normalizedMerchant = "openai",
                amount = 20.0,
                region = Region.CN,
                currencyCode = "CNY",
                accountName = "",
                l2Category = "AI",
                note = "ChatGPT Plus",
                cadence = SubscriptionCadence.MONTHLY,
                billingMonth = null,
                billingDay = 11,
                effectiveStartEpochDay = 20_280L
            )
        )
        val first = SubscriptionOccurrenceEntity(
            planId = planId,
            periodKey = "2026-07",
            scheduledAt = 1_783_776_000_000L,
            expenseId = 1L
        )

        assertTrue(database.subscriptionDao().insertOccurrenceIgnore(first) > 0)
        assertEquals(-1L, database.subscriptionDao().insertOccurrenceIgnore(first.copy(id = 0)))
        assertEquals(1, database.subscriptionDao().occurrencesForPlan(planId).size)
    }
}
