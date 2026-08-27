package com.nanzhufeng.expensecapture.data.evidence

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatus
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import java.util.concurrent.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.work.ExistingWorkPolicy

class HistoricalEvidenceBackfillWorkerTest {
    @Test
    fun `backfill links readable and missing originals without changing business evidence`() = runTest {
        val readable = evidence(id = 1, uri = "content://legacy/readable", rawText = "原 OCR")
        val missing = evidence(id = 2, uri = "", rawText = "缺图 OCR")
        val source = FakeHistoricalEvidenceSource(readable, missing)
        val importer = FakeHistoricalEvidenceImporter()

        val summary = HistoricalEvidenceBackfillCoordinator(source, importer).backfillBatch(limit = 20)

        assertEquals(EvidenceBackfillSummary(1, 0, 1, 2, false), summary)
        assertEquals("a".repeat(64), source.row(1).assetId)
        assertEquals("missing-2", source.row(2).assetId)
        assertEquals(readable.copy(assetId = "a".repeat(64)), source.row(1))
        assertEquals(missing.copy(assetId = "missing-2"), source.row(2))
        assertNull(importer.missingAssets.single().sha256)
        assertEquals(EvidenceAssetStatus.ORIGINAL_MISSING, importer.missingAssets.single().status)
        assertTrue(importer.missingAssets.single().statusReason.contains("为空"))
    }

    @Test
    fun `duplicate hashes reuse one private asset`() = runTest {
        val source = FakeHistoricalEvidenceSource(
            evidence(1, "content://legacy/one"),
            evidence(2, "content://legacy/two")
        )
        val importer = FakeHistoricalEvidenceImporter(reuseAfterFirst = true)

        val summary = HistoricalEvidenceBackfillCoordinator(source, importer).backfillBatch(20)

        assertEquals(1, summary.stored)
        assertEquals(1, summary.reused)
        assertEquals(source.row(1).assetId, source.row(2).assetId)
    }

    @Test
    fun `fixed batches continue without retrying already linked rows`() = runTest {
        val source = FakeHistoricalEvidenceSource(
            evidence(1, "content://legacy/1"),
            evidence(2, "content://legacy/2"),
            evidence(3, "content://legacy/3")
        )
        val importer = FakeHistoricalEvidenceImporter()
        val coordinator = HistoricalEvidenceBackfillCoordinator(source, importer)

        val first = coordinator.backfillBatch(limit = 2)
        val second = coordinator.backfillBatch(limit = 2)

        assertEquals(2, first.processed)
        assertTrue(first.hasMore)
        assertEquals(1, second.processed)
        assertFalse(second.hasMore)
        assertEquals(listOf(1L, 2L, 3L), importer.importedIds)
    }

    @Test
    fun `one failed original is recorded missing and batch continues`() = runTest {
        val source = FakeHistoricalEvidenceSource(
            evidence(1, "content://legacy/fails"),
            evidence(2, "content://legacy/works")
        )
        val importer = FakeHistoricalEvidenceImporter(failingId = 1)

        val summary = HistoricalEvidenceBackfillCoordinator(source, importer).backfillBatch(20)

        assertEquals(1, summary.missing)
        assertEquals(1, summary.stored)
        assertTrue(source.row(1).assetId!!.startsWith("missing-"))
        assertEquals("a".repeat(64), source.row(2).assetId)
    }

    @Test(expected = CancellationException::class)
    fun `cancellation propagates instead of becoming a missing asset`() = runTest {
        val source = FakeHistoricalEvidenceSource(evidence(1, "content://legacy/cancel"))
        val importer = FakeHistoricalEvidenceImporter(cancelId = 1)

        HistoricalEvidenceBackfillCoordinator(source, importer).backfillBatch(20)
    }

    @Test
    fun `scheduler uses stable unique work name and keep policy`() {
        var recordedName = ""
        var recordedPolicy: ExistingWorkPolicy? = null

        HistoricalEvidenceBackfillScheduler.schedule { name, policy ->
            recordedName = name
            recordedPolicy = policy
        }

        assertEquals("evidence-original-backfill-v1", recordedName)
        assertEquals(ExistingWorkPolicy.KEEP, recordedPolicy)
        assertEquals(
            HistoricalEvidenceBackfillWorker::class.java,
            HistoricalEvidenceBackfillWorkConfig.spec.workerClass
        )
        assertEquals("evidence-original-backfill-v1", HistoricalEvidenceBackfillWorkConfig.spec.tag)
        assertEquals(
            "历史回补不得与首屏渲染争抢冷启动主线程",
            30L,
            HistoricalEvidenceBackfillWorkConfig.spec.initialDelaySeconds
        )
    }

    @Test
    fun `worker decision continues remaining batches and succeeds when drained`() {
        assertEquals(
            EvidenceBackfillWorkDecision.CONTINUE,
            HistoricalEvidenceBackfillWorkConfig.decision(hasMore = true)
        )
        assertEquals(
            EvidenceBackfillWorkDecision.SUCCESS,
            HistoricalEvidenceBackfillWorkConfig.decision(hasMore = false)
        )
    }

    @Test
    fun `worker runner drains normal batches in one run and bounds persistent work`() = runTest {
        var normalCalls = 0
        val normal = HistoricalEvidenceBackfillBatchRunner(maxBatchesPerRun = 3).run {
            normalCalls++
            EvidenceBackfillSummary(0, 0, 0, 1, hasMore = normalCalls < 2)
        }
        var boundedCalls = 0
        val bounded = HistoricalEvidenceBackfillBatchRunner(maxBatchesPerRun = 3).run {
            boundedCalls++
            EvidenceBackfillSummary(0, 0, 0, 1, hasMore = true)
        }

        assertEquals(EvidenceBackfillWorkDecision.SUCCESS, normal)
        assertEquals(2, normalCalls)
        assertEquals(EvidenceBackfillWorkDecision.CONTINUE, bounded)
        assertEquals(3, boundedCalls)
    }

    @Test
    fun `coordinator dependency boundary exposes no OCR or ledger persistence`() {
        val dependencyNames = HistoricalEvidenceBackfillCoordinator::class.java
            .declaredConstructors
            .single()
            .parameterTypes
            .map { it.simpleName }

        assertEquals(listOf("HistoricalEvidenceSource", "HistoricalEvidenceImporter"), dependencyNames)
        assertFalse(dependencyNames.any { it.contains("Ocr", ignoreCase = true) })
        assertFalse(dependencyNames.any { it.contains("Expense", ignoreCase = true) })
        assertFalse(dependencyNames.any { it.contains("Ledger", ignoreCase = true) })
    }
}

private class FakeHistoricalEvidenceSource(
    vararg initial: ScreenshotEvidenceEntity
) : HistoricalEvidenceSource {
    private val rows = initial.associateBy { it.id }.toMutableMap()

    override suspend fun listWithoutAsset(limit: Int): List<ScreenshotEvidenceEntity> =
        rows.values.filter { it.assetId == null }.sortedBy { it.id }.take(limit)

    override suspend fun linkAsset(evidenceId: Long, assetId: String): Int {
        val row = rows[evidenceId] ?: return 0
        rows[evidenceId] = row.copy(assetId = assetId)
        return 1
    }

    override suspend fun countWithoutAsset(): Int = rows.values.count { it.assetId == null }

    fun row(id: Long): ScreenshotEvidenceEntity = requireNotNull(rows[id])
}

private class FakeHistoricalEvidenceImporter(
    private val failingId: Long? = null,
    private val cancelId: Long? = null,
    private val reuseAfterFirst: Boolean = false
) : HistoricalEvidenceImporter {
    val importedIds = mutableListOf<Long>()
    val missingAssets = mutableListOf<EvidenceAssetEntity>()

    override suspend fun importOriginal(row: ScreenshotEvidenceEntity): EvidenceImportResult {
        if (row.id == cancelId) throw CancellationException("cancel")
        importedIds += row.id
        if (row.id == failingId) return EvidenceImportResult.Failed("旧 URI 已失效")
        return EvidenceImportResult.Stored(availableAsset(), reuseAfterFirst && importedIds.size > 1)
    }

    override suspend fun recordMissing(row: ScreenshotEvidenceEntity, reason: String): EvidenceAssetEntity =
        EvidenceAssetEntity(
            assetId = "missing-${row.id}",
            sha256 = null,
            relativePath = "",
            mimeType = "",
            extension = "",
            byteSize = 0,
            width = 0,
            height = 0,
            source = row.sourceKind,
            status = EvidenceAssetStatus.ORIGINAL_MISSING,
            statusReason = reason,
            createdAt = row.capturedAt,
            updatedAt = row.observedAt
        ).also(missingAssets::add)

    private fun availableAsset() = EvidenceAssetEntity(
        assetId = "a".repeat(64),
        sha256 = "a".repeat(64),
        relativePath = "originals/${"a".repeat(64)}.png",
        mimeType = "image/png",
        extension = "png",
        byteSize = 1,
        width = 1,
        height = 1,
        source = EvidenceAssetSource.AUTO_SCREENSHOT,
        status = EvidenceAssetStatus.AVAILABLE,
        createdAt = 1,
        updatedAt = 1
    )
}

private fun evidence(id: Long, uri: String, rawText: String = "OCR-$id") = ScreenshotEvidenceEntity(
    id = id,
    mediaStoreId = id,
    contentUri = uri,
    capturedAt = 100 + id,
    observedAt = 200 + id,
    rawText = rawText,
    parsedAmount = 12.34,
    parsedMerchant = "商户",
    linkedExpenseId = 99,
    decision = ScreenshotCaptureDecision.IMPORTED,
    decisionReason = "原裁决",
    sourceKind = EvidenceAssetSource.AUTO_SCREENSHOT
)
