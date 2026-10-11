package com.nanzhufeng.expensecapture.data.evidence

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetDao
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatus
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatusCount
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceDao
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.ui.settings.EvidenceStorageManagementUiState
import com.nanzhufeng.expensecapture.ui.settings.evidenceStorageClearConfirmationText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class EvidenceStorageRepositoryTest {

    @Test
    fun `only imported or confirmed duplicate originals are clearable`() = runTest {
        val assets = listOf(
            asset("imported"), asset("duplicate"), asset("review"), asset("rejected"),
            asset("ignored"), asset("no-evidence"), asset("manual-imported")
        )
        val evidence = listOf(
            screenshot("imported", ScreenshotCaptureDecision.IMPORTED, linkedExpenseId = 1L),
            screenshot("duplicate", ScreenshotCaptureDecision.DUPLICATE, linkedExpenseId = 1L),
            screenshot("review", ScreenshotCaptureDecision.REQUIRES_REVIEW, linkedExpenseId = 1L),
            screenshot("rejected", ScreenshotCaptureDecision.REJECTED_FAILURE, linkedExpenseId = 1L),
            screenshot("ignored", ScreenshotCaptureDecision.IGNORED, linkedExpenseId = 1L),
            screenshot("manual-imported", ScreenshotCaptureDecision.IMPORTED, linkedExpenseId = null)
        )
        val repository = repository(assets, evidence)

        val candidates = repository.listClearableAssets()

        assertEquals(setOf("imported", "duplicate", "manual-imported"), candidates.map { it.assetId }.toSet())
        assertFalse(candidates.any { it.assetId in setOf("review", "rejected", "ignored", "no-evidence") })
    }

    @Test
    fun `a shared asset is protected when any evidence is unresolved`() = runTest {
        val shared = asset("shared")
        val repository = repository(
            assets = listOf(shared),
            evidence = listOf(
                screenshot("shared", ScreenshotCaptureDecision.IMPORTED, linkedExpenseId = 1L),
                screenshot("shared", ScreenshotCaptureDecision.REQUIRES_REVIEW, linkedExpenseId = 2L)
            )
        )

        assertTrue(repository.listClearableAssets().isEmpty())
    }

    @Test
    fun `summary uses status metadata and active file bytes only`() = runTest {
        val assets = listOf(
            asset("available", status = EvidenceAssetStatus.AVAILABLE, bytes = 100L),
            asset("missing", status = EvidenceAssetStatus.ORIGINAL_MISSING, bytes = 0L),
            asset("cleared", status = EvidenceAssetStatus.USER_CLEARED, bytes = 1000L),
            asset("failed", status = EvidenceAssetStatus.WRITE_FAILED, bytes = 30L)
        )
        val repository = repository(assets, emptyList(), activeBytes = mapOf("available" to 91L))

        val summary = repository.loadSummary()

        assertEquals(1L, summary.availableCount)
        assertEquals(1L, summary.originalMissingCount)
        assertEquals(1L, summary.userClearedCount)
        assertEquals(1L, summary.writeFailedCount)
        assertEquals(91L, summary.bytesOnDisk)
    }

    @Test
    fun `clearable bytes use the current active copies instead of indexed byte sizes`() = runTest {
        val imported = asset("imported", bytes = 100L)
        val duplicate = asset("duplicate", bytes = 200L)
        val repository = repository(
            assets = listOf(imported, duplicate),
            evidence = listOf(
                screenshot("imported", ScreenshotCaptureDecision.IMPORTED, 1L),
                screenshot("duplicate", ScreenshotCaptureDecision.DUPLICATE, 2L)
            ),
            activeBytes = mapOf("imported" to 81L, "duplicate" to 19L)
        )

        assertEquals(100L, repository.activeBytesFor(repository.listClearableAssets()))
    }

    @Test
    fun `summary exposes residual cleanup bytes after safe retry remains pending`() = runTest {
        var retryCalls = 0
        val residual = EvidenceResidualCleanupSummary(count = 1L, bytes = 17L)
        val repository = EvidenceStorageRepository(
            assetDao = StorageFakeEvidenceAssetDao(emptyList()),
            screenshotEvidenceDao = FakeScreenshotEvidenceDao(mutableListOf()),
            clearOriginal = { error("not used") },
            activeFileBytes = { 0L },
            residualCleanupSummary = { residual },
            retryResidualCleanup = { retryCalls += 1; residual }
        )

        val summary = repository.loadSummary()

        assertEquals(1, retryCalls)
        assertEquals(1L, summary.residualCleanupPendingCount)
        assertEquals(17L, summary.residualCleanupPendingBytes)
    }

    @Test
    fun `clear rechecks eligibility and continues after individual failure`() = runTest {
        val clearable = asset("clearable")
        val changed = asset("changed")
        val failing = asset("failing")
        val dao = StorageFakeEvidenceAssetDao(listOf(clearable, changed, failing))
        val screenshots = FakeScreenshotEvidenceDao(
            mutableListOf(
                screenshot("clearable", ScreenshotCaptureDecision.IMPORTED, 1L),
                screenshot("changed", ScreenshotCaptureDecision.IMPORTED, 2L),
                screenshot("failing", ScreenshotCaptureDecision.IMPORTED, 3L)
            )
        )
        dao.clearablePredicate = { asset ->
            val linked = screenshots.evidence.filter { it.assetId == asset.assetId }
            linked.isNotEmpty() && linked.all { it.decision in setOf(ScreenshotCaptureDecision.IMPORTED, ScreenshotCaptureDecision.DUPLICATE) }
        }
        val attemptedIds = mutableListOf<String>()
        val repository = EvidenceStorageRepository(
            assetDao = dao,
            screenshotEvidenceDao = screenshots,
            clearOriginal = { id ->
                attemptedIds += id
                if (id == "clearable") {
                    screenshots.evidence += screenshot("changed", ScreenshotCaptureDecision.REJECTED_PENDING, 4L)
                }
                if (id == "failing") throw IOException("C:/private/evidence/originals/failing.png")
                EvidenceClearCompleted(dao.markCleared(id))
            },
            activeFileBytes = { it.byteSize }
        )

        val result = repository.clearConfirmedAssets(listOf("clearable", "changed", "failing"))

        assertEquals(listOf("clearable", "failing"), attemptedIds)
        assertEquals(EvidenceStorageClearOutcome.CLEARED, result.items.single { it.assetId == "clearable" }.outcome)
        assertEquals(EvidenceStorageClearOutcome.SKIPPED_NOT_ELIGIBLE, result.items.single { it.assetId == "changed" }.outcome)
        val failed = result.items.single { it.assetId == "failing" }
        assertEquals(EvidenceStorageClearOutcome.FAILED, failed.outcome)
        assertFalse(failed.message.contains("C:/private"))
        assertEquals(2L, result.summary.availableCount)
        assertEquals(1L, result.summary.userClearedCount)
    }

    @Test
    fun `storage confirmation keeps records and OCR while disabling busy clear`() {
        val idle = EvidenceStorageManagementUiState(clearableCount = 2, clearableBytes = 1024L)
        val busy = idle.copy(isClearing = true)

        assertTrue(idle.canRequestClear)
        assertFalse(busy.canRequestClear)
        assertTrue(evidenceStorageClearConfirmationText.contains("流水和 OCR 保留"))
        assertTrue(evidenceStorageClearConfirmationText.contains("完整备份不再包含这些原图"))
    }

    private fun repository(
        assets: List<EvidenceAssetEntity>,
        evidence: List<ScreenshotEvidenceEntity>,
        activeBytes: Map<String, Long> = emptyMap()
    ) = EvidenceStorageRepository(
        assetDao = StorageFakeEvidenceAssetDao(assets).also { dao ->
            dao.clearablePredicate = { asset ->
                val linked = evidence.filter { it.assetId == asset.assetId }
                linked.isNotEmpty() && linked.all { it.decision in setOf(ScreenshotCaptureDecision.IMPORTED, ScreenshotCaptureDecision.DUPLICATE) }
            }
        },
        screenshotEvidenceDao = FakeScreenshotEvidenceDao(evidence.toMutableList()),
        clearOriginal = { error("not used") },
        activeFileBytes = { activeBytes[it.assetId] ?: 0L }
    )

    private fun asset(
        id: String,
        status: EvidenceAssetStatus = EvidenceAssetStatus.AVAILABLE,
        bytes: Long = 100L
    ) = EvidenceAssetEntity(
        assetId = id,
        sha256 = if (status == EvidenceAssetStatus.ORIGINAL_MISSING) null else "a".repeat(64),
        relativePath = "originals/${"a".repeat(64)}.png",
        mimeType = "image/png",
        extension = "png",
        byteSize = bytes,
        width = 1,
        height = 1,
        source = EvidenceAssetSource.MANUAL_IMPORT,
        status = status,
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun screenshot(assetId: String, decision: ScreenshotCaptureDecision, linkedExpenseId: Long?) =
        ScreenshotEvidenceEntity(
            mediaStoreId = null,
            contentUri = "content://test/$assetId/${decision.name}",
            capturedAt = 1L,
            observedAt = 1L,
            rawText = "",
            linkedExpenseId = linkedExpenseId,
            decision = decision,
            decisionReason = "test",
            assetId = assetId
        )
}

private class StorageFakeEvidenceAssetDao(seed: List<EvidenceAssetEntity>) : EvidenceAssetDao {
    private val assets = seed.associateByTo(linkedMapOf()) { it.assetId }
    var clearablePredicate: (EvidenceAssetEntity) -> Boolean = { false }

    override suspend fun findByHash(sha256: String): EvidenceAssetEntity? = assets.values.firstOrNull { it.sha256 == sha256 }
    override suspend fun findById(assetId: String): EvidenceAssetEntity? = assets[assetId]
    override suspend fun listAll(): List<EvidenceAssetEntity> = assets.values.toList()
    override suspend fun statusCounts(): List<EvidenceAssetStatusCount> = EvidenceAssetStatus.entries.map { status ->
        EvidenceAssetStatusCount(status, assets.values.count { it.status == status }.toLong())
    }
    override suspend fun listClearableAvailableAssets(): List<EvidenceAssetEntity> =
        assets.values.filter { it.status == EvidenceAssetStatus.AVAILABLE && clearablePredicate(it) }
    override suspend fun listClearableAvailableAssetsByIds(assetIds: List<String>): List<EvidenceAssetEntity> =
        assets.values.filter { it.assetId in assetIds && it.status == EvidenceAssetStatus.AVAILABLE && clearablePredicate(it) }
    override suspend fun insertIgnore(asset: EvidenceAssetEntity): Long = if (assets.putIfAbsent(asset.assetId, asset) == null) 1L else -1L
    override suspend fun update(asset: EvidenceAssetEntity) { assets[asset.assetId] = asset }
    override suspend fun deleteIfUnreferenced(assetId: String): Int = if (assets.remove(assetId) != null) 1 else 0
    override suspend fun deleteAll(): Int = assets.size.also { assets.clear() }

    fun markCleared(assetId: String): EvidenceAssetEntity = requireNotNull(assets[assetId]).copy(
        status = EvidenceAssetStatus.USER_CLEARED,
        statusReason = "用户主动清理"
    ).also { assets[assetId] = it }
}

private class FakeScreenshotEvidenceDao(
    val evidence: MutableList<ScreenshotEvidenceEntity>
) : ScreenshotEvidenceDao {
    override fun observeAll(): Flow<List<ScreenshotEvidenceEntity>> = emptyFlow()
    override suspend fun findById(evidenceId: Long): ScreenshotEvidenceEntity? = listAll().firstOrNull { it.id == evidenceId }
    override suspend fun pendingWindowCaptures(): List<ScreenshotEvidenceEntity> = listAll().filter {
        it.sourceKind == com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource.ONE_SHOT_WINDOW &&
        it.decision == com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.REQUIRES_REVIEW && it.decisionReason == "采集中"
    }
    override suspend fun detachExpense(expenseId: Long, reason: String): Int = 0
    override suspend fun listAll(): List<ScreenshotEvidenceEntity> = evidence.toList()
    override fun observeLatest(): Flow<ScreenshotEvidenceEntity?> = emptyFlow()
    override suspend fun findByMediaStoreId(mediaStoreId: Long): ScreenshotEvidenceEntity? = evidence.firstOrNull { it.mediaStoreId == mediaStoreId }
    override suspend fun importedForExpense(expenseId: Long): ScreenshotEvidenceEntity? =
        evidence.lastOrNull { it.linkedExpenseId == expenseId && it.decision == ScreenshotCaptureDecision.IMPORTED }
    override suspend fun listAutomaticLedgerCandidates(limit: Int): List<ScreenshotEvidenceEntity> = emptyList()
    override suspend fun listRecentResolvedEvidence(start: Long, end: Long): List<ScreenshotEvidenceEntity> = emptyList()
    override suspend fun listDedupHistory(): List<ScreenshotEvidenceEntity> = emptyList()
    override suspend fun listWithoutAsset(limit: Int): List<ScreenshotEvidenceEntity> = evidence.filter { it.assetId == null }.take(limit)
    override suspend fun linkAsset(evidenceId: Long, assetId: String): Int = 0
    override suspend fun countWithoutAsset(): Int = evidence.count { it.assetId == null }
    override suspend fun deleteAll(): Int = evidence.size.also { evidence.clear() }
    override suspend fun insert(evidence: ScreenshotEvidenceEntity): Long = 1L
    override suspend fun update(evidence: ScreenshotEvidenceEntity) = Unit
}
