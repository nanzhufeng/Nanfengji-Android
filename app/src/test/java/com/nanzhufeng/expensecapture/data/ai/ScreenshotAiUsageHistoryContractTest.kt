package com.nanzhufeng.expensecapture.data.ai

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAiUsageHistoryContractTest {
    @Test
    fun `AI usage history reads all persisted records without a recent limit`() {
        val daoSource = File("src/main/java/com/nanzhufeng/expensecapture/data/db/AiUsageDao.kt").readText()
        val controllerSource = File("src/main/java/com/nanzhufeng/expensecapture/data/ai/ScreenshotAiUsageController.kt").readText()

        assertTrue(daoSource.contains("fun observeAll(): Flow<List<AiUsageEntity>>"))
        assertFalse(daoSource.contains("LIMIT :limit"))
        assertTrue(controllerSource.contains("val usageHistory: Flow<List<AiUsageEntity>> = usageDao.observeAll()"))
    }
}
