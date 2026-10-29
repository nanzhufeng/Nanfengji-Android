package com.nanzhufeng.expensecapture.data.repository

import android.app.Application
import androidx.room.Room
import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.recovery.CaptureSourceReconciliationReceipt
import org.json.JSONObject
import java.nio.file.Files
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.domain.model.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class OneShotCaptureSourceReconciliationTest {
    @Test fun onlyProvenOriginalUncorrectedCaptureRowsChangeAndReconciliationIsIdempotent() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        val receiptDirectory = Files.createTempDirectory("capture-source-receipt-test").toFile()
        val receiptFile = receiptDirectory.resolve("receipt.json")
        val receipt = CaptureSourceReconciliationReceipt(receiptFile)
        try {
            val mutations = RoomLedgerMutationService(db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
                transactionRunner = object : LedgerTransactionRunner {
                    override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() }
                }, rateSnapshots = object : ExpenseRateSnapshotPreparer {
                    override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?) = error("来源修正不得重算汇率")
                }, nowMillis = { 123_456L }, detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
                onOneShotSourcesReconciled = receipt::record, auditOneShotSourcesWhenEmpty = { true })
            suspend fun row(source: SourceType = SourceType.IMAGE, corrected: Boolean = false,
                hidden: Boolean = false, pending: Boolean = false): ExpenseEntity {
                val data = ExpenseEntity(amount = 52.87, refundAmount = 2.0, refundNote = "保留退款",
                    merchant = "测试商户", normalizedMerchant = "测试商户", rawText = "原文保留", userRemark = "人工备注",
                    l1Category = L1Category.FOOD, l2Category = "其他餐饮", region = Region.CN,
                    timestamp = 1_792_808_000_000L, source = source, confidence = 0.9, userCorrected = corrected,
                    eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "legacy-identity",
                    hiddenFromDefaultViews = hidden, createdAt = 11L, updatedAt = 22L, correctionLearningPending = pending)
                return data.copy(id = db.expenseDao().insert(data))
            }
            suspend fun evidence(row: ExpenseEntity, kind: EvidenceAssetSource,
                decision: ScreenshotCaptureDecision = ScreenshotCaptureDecision.IMPORTED) {
                db.screenshotEvidenceDao().insert(ScreenshotEvidenceEntity(mediaStoreId = null, contentUri = "",
                    capturedAt = row.timestamp, observedAt = row.timestamp, rawText = "证据保留",
                    linkedExpenseId = row.id, decision = decision, decisionReason = "历史夹具", sourceKind = kind))
            }
            val captured = row().also { evidence(it, EvidenceAssetSource.ONE_SHOT_WINDOW) }
            val hiddenCapture = row(hidden = true).also { evidence(it, EvidenceAssetSource.ONE_SHOT_WINDOW) }
            val manual = row().also { evidence(it, EvidenceAssetSource.MANUAL_IMPORT) }
            val corrected = row(corrected = true).also { evidence(it, EvidenceAssetSource.ONE_SHOT_WINDOW) }
            val knownPlatform = row(SourceType.WECHAT_PAY).also { evidence(it, EvidenceAssetSource.ONE_SHOT_WINDOW) }
            val onlyDuplicate = row().also { evidence(it, EvidenceAssetSource.ONE_SHOT_WINDOW, ScreenshotCaptureDecision.DUPLICATE) }
            val ambiguous = row().also { evidence(it, EvidenceAssetSource.ONE_SHOT_WINDOW); evidence(it, EvidenceAssetSource.MANUAL_IMPORT) }
            val oldAlbum = row().also { evidence(it, EvidenceAssetSource.AUTO_SCREENSHOT) }
            val missingEvidence = row()
            val pendingCorrection = row(pending = true).also { evidence(it, EvidenceAssetSource.ONE_SHOT_WINDOW) }
            val beforeEvidence = db.screenshotEvidenceDao().listAll()
            assertEquals(2, mutations.reconcileOneShotCaptureSources())
            listOf(captured, hiddenCapture).forEach { before ->
                val after = requireNotNull(db.expenseDao().findById(before.id))
                assertEquals("ONE_SHOT_CAPTURE", after.source.name)
                assertEquals(before, after.copy(source = before.source, updatedAt = before.updatedAt))
                assertEquals(123_456L, after.updatedAt)
            }
            listOf(manual, corrected, knownPlatform, onlyDuplicate, ambiguous, oldAlbum, missingEvidence, pendingCorrection)
                .forEach { assertEquals(it, db.expenseDao().findById(it.id)) }
            assertEquals(beforeEvidence, db.screenshotEvidenceDao().listAll())
            assertEquals(10, db.expenseDao().countAll())
            receipt.confirmCommitted { db.expenseDao().listAll() }
            val audit = JSONObject(receiptFile.readText())
            assertEquals("COMMITTED", audit.getString("status"))
            assertEquals(2, audit.getInt("changedCount"))
            assertEquals(audit.getString("beforeFactsSha256"), audit.getString("afterFactsSha256"))
            assertFalse(receiptFile.readText().contains("测试商户"))
            assertFalse(receiptFile.readText().contains("人工备注"))
            val frozenReceipt = receiptFile.readText()
            assertEquals(0, mutations.reconcileOneShotCaptureSources())
            assertEquals(frozenReceipt, receiptFile.readText())
        } finally { db.close(); receiptDirectory.deleteRecursively() }
    }
    @Test fun failedAuditWriteRollsBackTheSourceCorrection() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val original = ExpenseEntity(id = 12, amount = 3.0, merchant = "测试", normalizedMerchant = "测试",
                rawText = "保留", l1Category = L1Category.FOOD, region = Region.CN, timestamp = 1000,
                source = SourceType.IMAGE, confidence = .9, eventType = EventType.EXPENSE,
                includedInSpending = true, dedupGroupId = "fixture", createdAt = 11, updatedAt = 22)
            db.expenseDao().insert(original)
            db.screenshotEvidenceDao().insert(ScreenshotEvidenceEntity(mediaStoreId = null, contentUri = "",
                capturedAt = 1000, observedAt = 1000, rawText = "证据", linkedExpenseId = 12,
                decision = ScreenshotCaptureDecision.IMPORTED, decisionReason = "夹具",
                sourceKind = EvidenceAssetSource.ONE_SHOT_WINDOW))
            val mutations = RoomLedgerMutationService(db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
                transactionRunner = object : LedgerTransactionRunner {
                    override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() }
                }, rateSnapshots = object : ExpenseRateSnapshotPreparer {
                    override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?) = error("不得重算汇率")
                }, detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
                onOneShotSourcesReconciled = { _, _, _ -> error("模拟存储失败") })
            assertTrue(runCatching { mutations.reconcileOneShotCaptureSources() }.isFailure)
            assertEquals(original, db.expenseDao().findById(12))
        } finally { db.close() }
    }

}
