package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NanfengCloudAutoSyncContractTest {
    private val worker = File(
        "src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncWorker.kt"
    ).readText()
    private val observer = File(
        "src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudStructuredDataObserver.kt"
    ).readText()
    private val application = File(
        "src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt"
    ).readText()

    @Test
    fun localChangesUseOneNetworkConstrainedCoalescedTask() {
        assertTrue(worker.contains("OneTimeWorkRequestBuilder<NanfengCloudSyncWorker>()"))
        assertTrue(worker.contains("setInitialDelay(ChangeDelaySeconds, TimeUnit.SECONDS)"))
        assertTrue(worker.contains("ChangeDelaySeconds = 30L"))
        assertTrue(worker.contains("ExistingWorkPolicy.KEEP"))
        assertTrue(worker.contains("NetworkType.CONNECTED"))
        assertTrue(worker.contains("PeriodicWorkRequestBuilder<NanfengCloudSyncWorker>(12, TimeUnit.HOURS"))
    }

    @Test
    fun observerOnlyTracksTablesThatEnterTheEncryptedStructuredSnapshot() {
        listOf(
            "expenses",
            "notification_evidence",
            "screenshot_evidence",
            "capture_review_cases",
            "subscription_plans",
            "subscription_occurrences",
            "merchant_profiles",
            "merchant_category_weights",
            "managed_categories"
        ).forEach { table -> assertTrue("缺少云快照表：$table", observer.contains("\"$table\"")) }

        listOf("evidence_assets", "daily_exchange_rates", "ai_usage_records", "ai_analysis_records")
            .forEach { table -> assertFalse("非云数据不得触发上传：$table", observer.contains("\"$table\"")) }
    }

    @Test
    fun applicationRegistersRoomAndPortableStoreSignalsAndReconcilesStartup() {
        assertTrue(application.contains("database.invalidationTracker::addObserver"))
        assertTrue(application.contains("SharedPreferencesSubscriptionEditorDraftStore("))
        assertTrue(application.contains("SharedPreferencesScreenshotCapturePreferences("))
        assertTrue(application.contains("SharedPreferencesNotificationSourceSetupStore("))
        assertTrue(application.contains("nanfengCloudSyncCoordinator.state.value is CloudSyncState.Ready"))
        assertTrue(application.contains("NanfengCloudSyncScheduler.enqueueAfterLocalChange(applicationContext)"))
    }
}
