package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatus
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.evidence.EvidenceImportResult
import com.nanzhufeng.expensecapture.data.evidence.EvidenceInput
import com.nanzhufeng.expensecapture.data.evidence.ImageEvidenceIngestion
import com.nanzhufeng.expensecapture.data.evidence.ImageEvidenceStore
import com.nanzhufeng.expensecapture.data.evidence.ManualImagePreparationResult
import com.nanzhufeng.expensecapture.data.evidence.ManualImageBatchCommitter
import com.nanzhufeng.expensecapture.data.evidence.ManualImageEventCommitOutcome
import com.nanzhufeng.expensecapture.data.evidence.PendingManualImageEvidence
import com.nanzhufeng.expensecapture.data.notification.NotificationLedgerWriteResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImageImportMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.imageImportMutationEventKey
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCapturePersistence
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinator
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualImagePrivateEvidenceTest {
    @Test
    fun `manual heavy preparation runs on injected worker dispatcher`() = runTest {
        val worker = Executors.newSingleThreadExecutor { task -> Thread(task, "manual-image-worker") }
            .asCoroutineDispatcher()
        try {
            val threads = mutableListOf<String>()
            val store = object : ImageEvidenceStore {
                override suspend fun importOriginal(input: EvidenceInput): EvidenceImportResult {
                    threads += "copy:${Thread.currentThread().name}"
                    return EvidenceImportResult.Stored(manualAsset(), false)
                }

                override fun open(asset: EvidenceAssetEntity): InputStream = ByteArrayInputStream(byteArrayOf(1))
                override suspend fun discardIfUnreferenced(assetId: String): Boolean = false
            }
            val ingestion = ImageEvidenceIngestion(store, workDispatcher = worker) { open, _ ->
                threads += "ocr:${Thread.currentThread().name}"
                open().close()
                listOf(OcrTextCandidate("支付成功", "支付成功", emptyList()))
            }

            ingestion.prepareManual(
                input = input(),
                beginEvidence = { threads += "evidence:${Thread.currentThread().name}"; 1L },
                buildPreview = { _, _, _ -> threads += "parse:${Thread.currentThread().name}" }
            )

            assertTrue(threads.isNotEmpty())
            assertTrue(threads.all { it.substringAfter(':').contains("manual-image-worker") })
        } finally {
            worker.close()
        }
    }

    @Test
    fun `batch confirmation attributes duplicate and inserted rows to their own image evidence`() = runTest {
        val duplicate = parsedEvent(amount = 10.0, merchant = "重复商户")
        val firstNew = parsedEvent(amount = 20.0, merchant = "新商户一")
        val secondNew = parsedEvent(amount = 30.0, merchant = "新商户二")
        val pending = listOf(
            PendingManualImageEvidence(1, evidence(1, "asset-a"), listOf(duplicate)),
            PendingManualImageEvidence(2, evidence(2, "asset-b"), listOf(firstNew, secondNew))
        )
        val committer = ManualImageBatchCommitter { event ->
            if (event.merchant == "重复商户") ManualImageEventCommitOutcome.Duplicate
            else ManualImageEventCommitOutcome.Imported
        }

        val results = committer.commit(pending, listOf(duplicate, firstNew, secondNew))

        assertEquals(0, results.single { it.imageIndex == 1 }.writtenCount)
        assertEquals(1, results.single { it.imageIndex == 1 }.duplicateCount)
        assertEquals(2, results.single { it.imageIndex == 2 }.writtenCount)
        assertEquals(0, results.single { it.imageIndex == 2 }.duplicateCount)
    }

    @Test
    fun `one rejected row does not roll back other rows and is returned for review`() = runTest {
        val firstNew = parsedEvent(amount = 20.0, merchant = "可信商户")
        val rejected = parsedEvent(amount = 30.0, merchant = "字段异常")
        val pending = listOf(
            PendingManualImageEvidence(1, evidence(1, "asset-a"), listOf(firstNew, rejected))
        )
        val committer = ManualImageBatchCommitter { event ->
            if (event == rejected) ManualImageEventCommitOutcome.Rejected("字段校验失败")
            else ManualImageEventCommitOutcome.Imported
        }

        val result = committer.commit(pending, listOf(firstNew, rejected)).single()

        assertEquals(1, result.writtenCount)
        assertEquals(0, result.duplicateCount)
        assertEquals(listOf(rejected), result.rejectedEvents)
        assertEquals(listOf("字段校验失败"), result.rejectionReasons)
    }

    @Test
    fun `multi image replacement runs once and assigns inserted keys only once`() = runTest {
        val shared = parsedEvent(amount = 10.0, merchant = "跨图重复")
        val protected = parsedEvent(amount = 20.0, merchant = "人工保护")
        val pending = listOf(
            PendingManualImageEvidence(1, evidence(1, "asset-a"), listOf(shared)),
            PendingManualImageEvidence(2, evidence(2, "asset-b"), listOf(shared, protected))
        )
        var replacementCalls = 0
        val committer = ManualImageBatchCommitter { error("validated replacement must not use per-event save") }

        val result = committer.commitReplacement(pending, listOf(shared, protected)) { events ->
            replacementCalls++
            assertEquals(listOf(shared, protected), events)
            ImageImportMutationResult(
                insertedCount = 1,
                removedCount = 3,
                preservedCorrectedCount = 1,
                insertedEventKeys = listOf(imageImportMutationEventKey(shared))
            )
        }

        assertEquals(1, replacementCalls)
        assertEquals(1, result.imageResults.single { it.imageIndex == 1 }.writtenCount)
        assertEquals(0, result.imageResults.single { it.imageIndex == 1 }.duplicateCount)
        assertEquals(0, result.imageResults.single { it.imageIndex == 2 }.writtenCount)
        assertEquals(2, result.imageResults.single { it.imageIndex == 2 }.duplicateCount)
        assertEquals(
            result.replacementResult.insertedCount,
            result.imageResults.sumOf { it.writtenCount }
        )
    }

    @Test
    fun `manual preparation records evidence before ocr and builds preview from private copy`() = runTest {
        val events = mutableListOf<String>()
        val store = ManualStore(events)
        val ingestion = ImageEvidenceIngestion(store) { open, _ ->
            events += "ocr"
            open().close()
            listOf(OcrTextCandidate("支付成功", "支付成功", emptyList()))
        }

        val result = ingestion.prepareManual(
            input = input(),
            beginEvidence = { asset -> events += "evidence:${asset.assetId}"; 7L },
            buildPreview = { evidenceId, _, candidates ->
                events += "preview:$evidenceId"
                candidates.single().text
            }
        )

        assertTrue(result is ManualImagePreparationResult.Ready<*>)
        assertEquals("支付成功", (result as ManualImagePreparationResult.Ready).preview)
        assertEquals(listOf("copy", "evidence:manual-asset", "ocr", "open", "preview:7"), events)
    }

    @Test
    fun `manual ocr failure keeps evidence and reports stored failure`() = runTest {
        val events = mutableListOf<String>()
        val ingestion = ImageEvidenceIngestion(ManualStore(events)) { _, _ ->
            events += "ocr"
            error("decoder failed")
        }

        val result = ingestion.prepareManual(
            input = input(),
            beginEvidence = { events += "evidence"; 9L },
            buildPreview = { _, _, _ -> events += "preview" }
        )

        assertTrue(result is ManualImagePreparationResult.RecognitionFailed)
        assertEquals(9L, (result as ManualImagePreparationResult.RecognitionFailed).evidenceId)
        assertEquals(listOf("copy", "evidence", "ocr"), events)
    }

    @Test
    fun `manual evidence has no fake media or expense association and multi row commit stays unlinked`() = runTest {
        val persistence = ManualPersistence()
        val coordinator = ScreenshotEvidenceCoordinator(persistence, nowMillis = { 20L })

        val initial = coordinator.beginManualEvidence(assetId = "manual-asset", capturedAt = 10L)
        val committed = coordinator.finalizeManualEvidence(initial, writtenCount = 2)

        assertNull(committed.mediaStoreId)
        assertEquals("", committed.contentUri)
        assertEquals(EvidenceAssetSource.MANUAL_IMPORT, committed.sourceKind)
        assertEquals("manual-asset", committed.assetId)
        assertNull(committed.linkedExpenseId)
        assertEquals(ScreenshotCaptureDecision.IMPORTED, committed.decision)
        assertTrue(committed.decisionReason.contains("2"))
    }

    @Test
    fun `manual cancel remains reviewable and retains private asset association`() = runTest {
        val persistence = ManualPersistence()
        val coordinator = ScreenshotEvidenceCoordinator(persistence, nowMillis = { 20L })

        val initial = coordinator.beginManualEvidence(assetId = "manual-asset", capturedAt = 10L)
        val cancelled = coordinator.cancelManualEvidence(initial)

        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, cancelled.decision)
        assertEquals("manual-asset", cancelled.assetId)
        assertNull(cancelled.linkedExpenseId)
        assertTrue(cancelled.decisionReason.contains("取消"))
    }

    private fun input() = EvidenceInput(
        open = { ByteArrayInputStream(byteArrayOf(1, 2, 3)) },
        mimeType = "image/png",
        source = EvidenceAssetSource.MANUAL_IMPORT,
        capturedAt = 10L
    )

    private fun parsedEvent(amount: Double, merchant: String) = ParsedExpenseEvent(
        amount = amount,
        merchant = merchant,
        normalizedMerchant = merchant,
        rawText = "$merchant $amount",
        l1Category = L1Category.OTHER_ABNORMAL,
        region = Region.CN,
        timestamp = 1_700_000_000_000L + amount.toLong(),
        sourceType = SourceType.IMAGE,
        eventType = EventType.EXPENSE,
        confidence = 0.9
    )

    private fun evidence(id: Long, assetId: String) = ScreenshotEvidenceEntity(
        id = id,
        mediaStoreId = null,
        contentUri = "",
        capturedAt = 10L,
        observedAt = 20L,
        rawText = "",
        decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
        decisionReason = "待确认",
        assetId = assetId,
        sourceKind = EvidenceAssetSource.MANUAL_IMPORT
    )
}

private fun manualAsset() = EvidenceAssetEntity(
    assetId = "manual-asset",
    sha256 = "a".repeat(64),
    relativePath = "originals/hash.png",
    mimeType = "image/png",
    extension = "png",
    byteSize = 3,
    width = 1,
    height = 1,
    source = EvidenceAssetSource.MANUAL_IMPORT,
    status = EvidenceAssetStatus.AVAILABLE,
    createdAt = 10L,
    updatedAt = 10L
)

private class ManualStore(private val events: MutableList<String>) : ImageEvidenceStore {
    private val asset = EvidenceAssetEntity(
        assetId = "manual-asset",
        sha256 = "a".repeat(64),
        relativePath = "originals/hash.png",
        mimeType = "image/png",
        extension = "png",
        byteSize = 3,
        width = 1,
        height = 1,
        source = EvidenceAssetSource.MANUAL_IMPORT,
        status = EvidenceAssetStatus.AVAILABLE,
        createdAt = 10L,
        updatedAt = 10L
    )

    override suspend fun importOriginal(input: EvidenceInput): EvidenceImportResult {
        events += "copy"
        return EvidenceImportResult.Stored(asset, reused = false)
    }

    override fun open(asset: EvidenceAssetEntity): InputStream {
        events += "open"
        return ByteArrayInputStream(byteArrayOf(1, 2, 3))
    }

    override suspend fun discardIfUnreferenced(assetId: String): Boolean = false
}

private class ManualPersistence : ScreenshotCapturePersistence {
    private var nextId = 1L
    val records = linkedMapOf<Long, ScreenshotEvidenceEntity>()

    override suspend fun insertEvidence(evidence: ScreenshotEvidenceEntity): Long {
        val id = nextId++
        records[id] = evidence.copy(id = id)
        return id
    }

    override suspend fun updateEvidence(evidence: ScreenshotEvidenceEntity) {
        records[evidence.id] = evidence
    }

    override suspend fun saveParsedEvent(
        event: ParsedExpenseEvent,
        provenDistinctOrder: Boolean,
        hasExplicitOrderTime: Boolean
    ): NotificationLedgerWriteResult = error("not used")
}
