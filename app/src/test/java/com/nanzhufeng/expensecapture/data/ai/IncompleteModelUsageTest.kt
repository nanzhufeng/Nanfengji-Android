package com.nanzhufeng.expensecapture.data.ai

import android.app.Application
import androidx.room.Room
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.domain.ai.*
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class IncompleteModelUsageTest {
    @Test fun incompleteResponseRetainsBillableUsageInRoom() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val candidate = ScreenshotAiFieldCandidate(merchant = "测试商店", amount = 12.5,
                categoryHint = "餐饮消费/零食水果", eventType = "EXPENSE")
            val catalog = CategoryRuntimeCatalog.defaults()
            for (remark in listOf(null, "", "   ")) {
                assertFalse(ScreenshotAiCandidateUsefulness.isComplete(candidate.copy(ledgerRemark = remark), catalog))
            }
            assertTrue(ScreenshotAiCandidateUsefulness.isComplete(candidate.copy(ledgerRemark = "测试商店"), catalog))
            assertTrue(ScreenshotAiCandidateUsefulness.isComplete(ScreenshotAiFieldCandidate(eventType = "NOT_TRANSACTION"), catalog))
            val store = RoomScreenshotAiAuditStore(db.aiUsageDao(), db.aiAnalysisDao())
            store.recordUsage("incomplete", ScreenshotAiProviderId.QWEN, "fixture", "v13",
                ScreenshotAiProviderResult.Success(candidate, "", ScreenshotAiUsage(123, 45, 0.002, "CNY")),
                1_000, 2_000)
            val saved = db.aiUsageDao().listForCapture("incomplete").single()
            assertEquals(123L, saved.inputTokens)
            assertEquals(45L, saved.outputTokens)
            assertEquals(0.002, saved.costAmount)
            assertEquals("CNY", saved.providerCurrency)
            assertNull(store.reusableCandidate("incomplete", "v13"))
        } finally { db.close() }
    }
}
