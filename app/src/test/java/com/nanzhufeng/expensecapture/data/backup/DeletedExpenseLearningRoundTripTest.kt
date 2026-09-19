package com.nanzhufeng.expensecapture.data.backup

import androidx.room.Room
import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.cloud.NanfengCloudSnapshotCodec
import com.nanzhufeng.expensecapture.data.evidence.EvidenceGenerationStore
import com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileStore
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraft
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraftStore
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(application = android.app.Application::class, sdk = [35])
class DeletedExpenseLearningRoundTripTest {
    @Test
    fun deletedExpenseHistorySurvivesRoomCloudReplaceAndRepeatedMerge() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        val root = createTempDirectory("nfj-history-roundtrip").toFile()
        try {
            val dao = db.correctionLearningDao()
            val eventId = dao.insertEvent(CorrectionLearningEventEntity(
                id = 92, expenseId = 777, revision = 1, sourceType = SourceType.MANUAL,
                originalL1 = L1Category.FOOD, originalL2 = "", correctedL1 = L1Category.SHOPPING,
                correctedL2 = "日用品", decisionSource = "MANUAL", normalizedMerchant = "shop",
                safeProductSemantic = "纸巾", evidenceId = 404, evidenceState = "PRESENT", consentAtCreation = true,
                localApplied = true, status = "QUEUED", createdAt = 1, updatedAt = 2))
            dao.insertMemory(PersonalCategoryMemoryEntity(eventId = eventId, expenseId = 777,
                normalizedMerchant = "shop", productFingerprint = "纸巾", l1Category = L1Category.SHOPPING,
                l2Category = "日用品", specificity = "MERCHANT_PRODUCT", createdAt = 1, updatedAt = 2))
            db.ledgerLearningDao().insertCorrection(LedgerLearningCorrectionEntity(
                expenseId = 777, evidenceId = 404, originalL1 = L1Category.FOOD, originalL2 = "",
                correctedL1 = L1Category.SHOPPING, correctedL2 = "日用品", normalizedMerchant = "shop",
                merchantSemantic = "shop", productSemantic = "纸巾", changedFields = "CATEGORY", createdAt = 1))
            val settings = object : AppSettingsSnapshotStore {
                override fun read() = AppSettingsSnapshot(false, emptySet())
                override fun replace(snapshot: AppSettingsSnapshot) = true
            }
            val repository = FullBackupRepository(RoomFullBackupDataSource.from(db), settings,
                BackupDraftStore { emptyMap() }, EvidenceFileResolver { error("no assets") }, { "test" })
            val captured = repository.captureSnapshot() as FullBackupCaptureResult.Ready
            val output = java.io.ByteArrayOutputStream()
            assertTrue(repository.export(output, null) is FullBackupWriteResult.Success)
            FullBackupArchive.readFromBytes(output.toByteArray())
            val decoded = NanfengCloudSnapshotCodec.decode(NanfengCloudSnapshotCodec.encode(captured.snapshot).payload)
            val store = RoomFullBackupRestoreStore(
                AppDatabaseRoomRestoreDaoBundle(db), repository, settings,
                object : SubscriptionEditorDraftStore {
                    override fun load(planId: Long) = null
                    override fun save(planId: Long, draft: SubscriptionEditorDraft) = Unit
                    override fun clear(planId: Long) = Unit
                    override fun replaceAll(drafts: Map<String, SubscriptionEditorDraft>) = true
                }, EvidenceGenerationStore(root.resolve("evidence")), root.resolve("rollback"),
                AppBackupTemporaryOperations(AppTemporaryFileStore(root.resolve("temporary"))), pause = {}, resume = {})
            val generation = RestoreEvidenceGeneration("history")
            store.replace(decoded, generation)
            val event = dao.listAllEvents().single()
            assertTrue(event.expenseId < 0)
            assertEquals(event.expenseId, dao.listAllMemories().single().expenseId)
            assertEquals("纸巾", event.safeProductSemantic)
            assertTrue(db.expenseDao().listAll().isEmpty())
            repeat(2) { store.merge(decoded, generation) }
            assertEquals(1, dao.listAllEvents().size)
            assertEquals(1, dao.listAllMemories().size)
            assertEquals(1, db.ledgerLearningDao().listAllCorrections().size)
            assertEquals(event.expenseId, db.ledgerLearningDao().listAllCorrections().single().expenseId)
            assertNull(dao.listAllEvents().single().evidenceId)
            val recaptured = repository.captureSnapshot() as FullBackupCaptureResult.Ready
            assertTrue(recaptured.snapshot.correctionLearningEvents.single().expenseDeleted)
        } finally { db.close(); root.deleteRecursively() }
    }
}
